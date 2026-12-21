package com.zpic.launcher.ui

import android.Manifest
import android.content.Intent
import android.os.BatteryManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.zpic.launcher.data.Settings
import com.zpic.launcher.icons.IconColors
import com.zpic.launcher.system.SystemActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/** A panel the dock can open above itself. */
enum class DockPanel(val title: String) { Calendar("Calendar"), Battery("Battery") }

val Settings.dockPanelList: List<DockPanel> get() = dockPanels.mapNotNull { n -> DockPanel.entries.firstOrNull { it.name == n } }

private val DockPanel.icon get() = when (this) { DockPanel.Calendar -> Icons.Outlined.CalendarMonth; DockPanel.Battery -> Icons.Outlined.BatteryStd }

/** A panel's button at the end of the dock: an icon's size, shape and tonal colours, lit while its panel is open. */
@Composable
internal fun DockPanelButton(panel: DockPanel, open: Boolean, size: Int, colors: IconColors, editing: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape(size.dp * .3f)).background(if (open) scheme.primary else Color(colors.tonalBg))
            .then(if (editing) Modifier else Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = onClick))
            .semantics { contentDescription = panel.title },
        Alignment.Center,
    ) { Icon(panel.icon, null, Modifier.size((size * .46f).dp), tint = if (open) scheme.onPrimary else Color(colors.tonalFg)) }
}

/** The open panel, growing out of the dock. */
@Composable
internal fun DockPanelArea(panel: DockPanel?, s: Settings, onClose: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotion.current
    AnimatedVisibility(panel != null, enter = expandVertically(motion.layout()) + fadeIn(motion.effects()), exit = shrinkVertically(motion.layout()) + fadeOut(motion.effects())) {
        // Kept while it closes, so the content doesn't vanish before the panel does.
        val shown = remember { arrayOfNulls<DockPanel>(1) }
        if (panel != null) shown[0] = panel
        Box(
            Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(28.dp))
                .background(scheme.surfaceContainerHigh.copy(alpha = .94f * s.surfaceAlpha.coerceAtLeast(.8f)))
                .clickable(remember { MutableInteractionSource() }, null, onClick = onClose).padding(16.dp),
        ) {
            // Home sets its own text colour for the wallpaper; the panel is on the theme's surface, so it takes the theme's.
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides scheme.onSurface) {
            when (shown[0]) {
                DockPanel.Calendar -> CalendarPanel()
                DockPanel.Battery -> BatteryPanel()
                null -> Unit
            }
            }
        }
    }
}

@Composable
private fun PanelTitle(text: String, action: String, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        // A filled pill, so it reads as a button and not a label.
        Text(action, Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer).clickable(onClick = onAction).padding(horizontal = 14.dp, vertical = 8.dp),
            color = MaterialTheme.colorScheme.onSecondaryContainer, style = MaterialTheme.typography.labelLarge)
    }
}

/** The next few events, today and tomorrow. */
@Composable
private fun CalendarPanel() {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == android.content.pm.PackageManager.PERMISSION_GRANTED
    val events by produceState(emptyList<Event>(), allowed) { value = if (allowed) withContext(Dispatchers.IO) { upcomingEvents(context, 2, 5) } else emptyList() }
    Column {
        PanelTitle("Coming up", "Open calendar") { SystemActions.openCalendar(context) }
        when {
            !allowed -> Column {
                Text("Allow calendar access to see your events here.", color = scheme.onSurfaceVariant, fontSize = 14.sp)
                // Straight to the page that asks, rather than directions to find it.
                androidx.compose.material3.FilledTonalButton({
                    SystemActions.start(context, android.content.Intent(context, com.zpic.launcher.ui.settings.SettingsActivity::class.java)
                        .putExtra(com.zpic.launcher.ui.settings.SettingsActivity.ROUTE, "Permissions").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                }, Modifier.padding(top = 8.dp)) { Text("Allow") }
            }
            events.isEmpty() -> Text("Nothing today or tomorrow.", color = scheme.onSurfaceVariant, fontSize = 14.sp)
            else -> {
                val time = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
                val day = remember { java.text.SimpleDateFormat("EEE", java.util.Locale.getDefault()) }
                val today = remember { java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR) }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    events.forEach { e ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(4.dp, 30.dp).clip(CircleShape).background(Color(e.color).takeIf { e.color != 0 } ?: scheme.primary))
                            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                                Text(e.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val isToday = java.util.Calendar.getInstance().apply { timeInMillis = e.begin }.get(java.util.Calendar.DAY_OF_YEAR) == today
                                Text((if (isToday) "" else day.format(Date(e.begin)) + " ") + if (e.allDay) "All day" else "${time.format(Date(e.begin))} – ${time.format(Date(e.end))}",
                                    color = scheme.onSurfaceVariant, fontSize = 13.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The battery: its level, whether it's charging, and how long until full where the phone can tell. */
@Composable
private fun BatteryPanel() {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val (level, charging) = rememberBattery()
    val untilFull = remember(level, charging) {
        if (!charging) -1L else runCatching { context.getSystemService(BatteryManager::class.java).computeChargeTimeRemaining() }.getOrDefault(-1L)
    }
    Column {
        PanelTitle("Battery", "Battery settings") { SystemActions.start(context, Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (charging) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryStd, null, Modifier.size(28.dp), tint = if (level in 0..15 && !charging) scheme.error else scheme.primary)
            Text(if (level >= 0) "$level%" else "–", Modifier.padding(start = 8.dp), fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
            Text(
                when {
                    level >= 100 && charging -> "Full"
                    charging && untilFull > 0 -> "Charging · full in ${durationText(untilFull)}"
                    charging -> "Charging"
                    else -> "On battery"
                },
                Modifier.padding(start = 12.dp), color = scheme.onSurfaceVariant, fontSize = 14.sp,
            )
        }
        Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(8.dp).clip(CircleShape).background(scheme.surfaceContainerHighest)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth((level.coerceIn(0, 100) / 100f)).clip(CircleShape).background(if (level in 0..15 && !charging) scheme.error else scheme.primary))
        }
    }
}

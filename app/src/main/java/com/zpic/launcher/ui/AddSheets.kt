package com.zpic.launcher.ui

import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.ViewWeek
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.automirrored.outlined.Subject
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zpic.launcher.ZpicApp
import com.zpic.launcher.data.AppEntry
import com.zpic.launcher.data.AppVisibility
import com.zpic.launcher.data.Surface
import com.zpic.launcher.data.shownOn
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.appSpanX
import com.zpic.launcher.data.appSpanY
import com.zpic.launcher.data.label
import com.zpic.launcher.data.rank

@Composable
internal fun AppChecklist(apps: List<AppEntry>, s: Settings, picked: MutableList<String>, modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    val colors = rememberIconColors(MaterialTheme.colorScheme.onSurface, s.glyphInk, bg = s.iconBgColor, fg = s.iconFgColor)
    val visibility = remember(s.modes, s.manualMode, s.hidden) { AppVisibility.now(s) }
    val shown = remember(apps, query, visibility) {
        apps.shownOn(visibility, Surface.Pickers) { it.key }.filter { query.isBlank() || rank(query, it.label(s)) > 0 }.sortedBy { it.label(s).lowercase() }
    }
    Column(modifier) {
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 24.dp), singleLine = true, placeholder = { Text("Search apps") })
        LazyColumn(Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp)) {
            items(shown, key = { it.key }) { a ->
                val on = a.key in picked
                Row(
                    Modifier.fillMaxWidth().clickable { if (on) picked.remove(a.key) else picked.add(a.key) }.padding(horizontal = 24.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(a, s, 40, colors)
                    Text(a.label(s), Modifier.weight(1f).padding(start = 16.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Checkbox(on, null)
                }
            }
        }
    }
}

@Composable
private fun ElementRow(icon: ImageVector, title: String, hint: String, added: Boolean, onEdit: (() -> Unit)? = null, onAdd: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (added && onEdit != null) FilledTonalButton(onEdit) { Text("Edit") }
        // There's one of each of these; say it's already there rather than show an unexplained tick.
        else if (added) Text("On home", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        else FilledTonalButton(onAdd) { Text("Add") }
    }
}

/** Everything that can go on a home page, including whatever was removed earlier. [onAdded] gets the new items' ids. */
@Composable
fun AddToHomeSheet(apps: List<AppEntry>, s: Settings, items: List<HomeCell>, page: Int, onDismiss: () -> Unit, onDock: () -> Unit, onAdded: (List<String>) -> Unit) {
    val home = (LocalContext.current.applicationContext as ZpicApp).home
    var tab by remember { mutableIntStateOf(0) }
    val picked = remember { mutableStateListOf<String>() }
    // On the page being looked at if at all possible; Home arrangement picks the size that fits there.
    fun element(kind: HomeKind, spanX: Int, spanY: Int, style: String? = null) = onAdded(listOfNotNull(
        home.addElement(kind, spanX, spanY, page, builtInMinimum(HomeCell("?", kind, col = 0, row = 0, style = style.orEmpty()), s.homeColumns, s.homeRows), style),
    ))
    // Zpic's widgets start compact, in app spaces: a widget shouldn't take a whole slab of the page before you ask.
    val ax = appSpanX(s.homeColumns); val ay = appSpanY(s.homeRows)
    // Apps already on home, on their own or in a folder, aren't offered again: adding them did nothing.
    val offered = remember(apps, items) { apps.filter { a -> items.none { it.app == a.key || a.key in it.apps } } }
    ModalBottomSheet(onDismiss, sheetState = rememberFullSheetState()) {
        Column(Modifier.fillMaxHeight(.92f).navigationBarsPadding()) {
            Text("Add to home", Modifier.padding(start = 24.dp, bottom = 8.dp), style = MaterialTheme.typography.headlineSmall)
            SecondaryTabRow(tab, containerColor = Color.Transparent) {
                Tab(tab == 0, { tab = 0 }, text = { Text("Apps") })
                Tab(tab == 1, { tab = 1 }, text = { Text("Zpic widgets") })
            }
            if (tab == 0) {
                if (offered.size < apps.size) Text(
                    "Apps already on your home screen aren't listed.", Modifier.padding(horizontal = 24.dp).padding(top = 8.dp),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AppChecklist(offered, s, picked, Modifier.weight(1f).padding(top = 12.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ onAdded(home.addApps(picked.toList(), page)) }, Modifier.weight(1f), enabled = picked.isNotEmpty()) {
                        Text(if (picked.size > 1) "Add ${picked.size} apps" else "Add app", maxLines = 1)
                    }
                    FilledTonalButton({ onAdded(listOfNotNull(home.addFolder(picked.toList(), "Folder", page))) }, Modifier.weight(1f), enabled = picked.size > 1) {
                        Text("Group in folder", maxLines = 1)
                    }
                }
            } else Column(Modifier.padding(top = 8.dp)) {
                ElementRow(Icons.Outlined.Schedule, "Clock", "Time and date, in your chosen style", items.any { it.kind == HomeKind.Clock }) { element(HomeKind.Clock, (s.homeColumns * 3 / 5).coerceAtLeast(2), s.homeRows / 3) }
                ElementRow(Icons.AutoMirrored.Outlined.ViewList, "Pinned list", "Your pinned apps as a tidy list", items.any { it.kind == HomeKind.Pins }) { element(HomeKind.Pins, (s.homeColumns * 3 / 5).coerceAtLeast(2), s.homeRows / 3) }
                ElementRow(Icons.AutoMirrored.Outlined.Subject, "Today's intention", "The line you set in Settings", items.any { it.kind == HomeKind.Intention }) { element(HomeKind.Intention, s.homeColumns, appSpanY(s.homeRows)) }
                ElementRow(Icons.Outlined.Notifications, "Notification shelf", "Apps with something waiting", items.any { it.kind == HomeKind.Shelf }) { element(HomeKind.Shelf, appSpanX(s.homeColumns), appSpanY(s.homeRows) * 2) }
                // A slim bar by default: the record and album-art cards are a tap away under Style, and grow to fit.
                ElementRow(Icons.Outlined.MusicNote, "Music bar", "A slim row: what's playing and play or pause. Restyle it as a disc, album art or minimal", false) {
                    element(HomeKind.Media, (ax * 4).coerceAtMost(s.homeColumns), ay, style = MusicStyle.Bar.name)
                }
                ElementRow(Icons.Outlined.Album, "Music disc", "A square record that turns while music plays", false) {
                    element(HomeKind.Media, (ax * 2).coerceAtMost(s.homeColumns), (ay * 2).coerceAtMost(s.homeRows), style = MusicStyle.Disc.name)
                }
                ElementRow(Icons.Outlined.BatteryStd, "Battery", "Ring, bar or a big number", false) { element(HomeKind.Battery, ax, ay, style = BatteryStyle.Ring.name) }
                ElementRow(Icons.Outlined.CalendarMonth, "Date", "Big date, your next event or the month", false) { element(HomeKind.Calendar, (ax * 2).coerceAtMost(s.homeColumns), (ay * 2).coerceAtMost(s.homeRows)) }
                ElementRow(Icons.Outlined.ViewWeek, "Dock", "A row of apps on every page", s.showDock && s.dock.isNotEmpty(), onDock, onDock)
            }
        }
    }
}

@Composable
fun DockSheet(apps: List<AppEntry>, s: Settings, onDismiss: () -> Unit, onDone: (List<String>) -> Unit) {
    val picked = remember { mutableStateListOf<String>().apply { addAll(s.dock) } }
    ModalBottomSheet(onDismiss, sheetState = rememberFullSheetState()) {
        Column(Modifier.fillMaxHeight(.92f).navigationBarsPadding()) {
            Text("Dock apps", Modifier.padding(start = 24.dp, bottom = 12.dp), style = MaterialTheme.typography.headlineSmall)
            AppChecklist(apps, s, picked, Modifier.weight(1f))
            val over = picked.size > DOCK_MAX
            Box(Modifier.padding(24.dp, 12.dp)) {
                Button({ onDone(picked.toList().take(DOCK_MAX)) }, Modifier.fillMaxWidth(), enabled = !over) {
                    Text(when { over -> "Pick up to $DOCK_MAX"; picked.isEmpty() -> "Save (empty removes the dock)"; else -> "Save ${picked.size} of $DOCK_MAX" })
                }
            }
        }
    }
}

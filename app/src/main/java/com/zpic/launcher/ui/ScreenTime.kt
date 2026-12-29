package com.zpic.launcher.ui

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.system.SystemActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Calendar

/** One app coming to the front or leaving it, as Android's usage events report it. */
internal data class UseEvent(val pkg: String, val type: Int, val at: Long)

internal const val USE_RESUMED = 1
internal const val USE_PAUSED = 2
internal const val USE_STOPPED = 23
internal const val USE_SCREEN_OFF = 16
internal const val USE_SHUTDOWN = 26

/**
 * How long each app was in front between [from] and [now], in ms, from its usage events in time order. One app is in
 * front at a time: another coming forward, the screen going off or the phone shutting down ends it. An app already in
 * front at [from] counts from then; one still in front counts until [now]. Apps in [skip] (the launcher) aren't counted.
 */
internal fun foregroundTimes(events: List<UseEvent>, from: Long, now: Long, skip: Set<String> = emptySet()): Map<String, Long> {
    val total = HashMap<String, Long>()
    var current: String? = null
    var since = from
    var first = true
    fun close(at: Long) {
        current?.let { p -> if (p !in skip) total[p] = (total[p] ?: 0L) + (at - since).coerceAtLeast(0L) }
        current = null
    }
    for (e in events) {
        when (e.type) {
            USE_RESUMED -> if (current != e.pkg) { close(e.at); current = e.pkg; since = e.at }
            USE_PAUSED, USE_STOPPED -> when {
                current == e.pkg -> close(e.at)
                // In front since before the day began: its first event is the one that ends it.
                first && current == null -> { current = e.pkg; since = from; close(e.at) }
            }
            USE_SCREEN_OFF, USE_SHUTDOWN -> close(e.at)
        }
        first = false
    }
    close(now)
    return total
}

/** A duration as people say it: 2 h 14 m, 48 m, under a minute. */
internal fun durationText(ms: Long): String {
    val m = ms / 60_000
    return when {
        m < 1 -> "< 1 m"
        m < 60 -> "$m m"
        m % 60 == 0L -> "${m / 60} h"
        else -> "${m / 60} h ${m % 60} m"
    }
}

/** Today's screen time: the total, and each app's, most used first. */
internal data class ScreenDay(val total: Long, val apps: List<Pair<String, Long>>)

private fun startOfToday(): Long = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** Reads today's usage events and names the apps. Null without usage access. */
internal fun readScreenDay(context: Context): ScreenDay? {
    if (!hasUsageAccess(context)) return null
    val from = startOfToday(); val now = System.currentTimeMillis()
    val usage = context.getSystemService(UsageStatsManager::class.java) ?: return null
    val events = ArrayList<UseEvent>()
    val raw = runCatching { usage.queryEvents(from, now) }.getOrNull() ?: return ScreenDay(0, emptyList())
    val e = UsageEvents.Event()
    while (raw.hasNextEvent()) {
        raw.getNextEvent(e)
        if (e.eventType == USE_RESUMED || e.eventType == USE_PAUSED || e.eventType == USE_STOPPED || e.eventType == USE_SCREEN_OFF || e.eventType == USE_SHUTDOWN) events += UseEvent(e.packageName ?: "", e.eventType, e.timeStamp)
    }
    val times = foregroundTimes(events, from, now, skip = setOf(context.packageName))
    val pm = context.packageManager
    val named = times.entries.filter { it.value >= 30_000 }.sortedByDescending { it.value }.map { (p, t) ->
        val label = runCatching { pm.getApplicationLabel(@Suppress("DEPRECATION") pm.getApplicationInfo(p, 0)).toString() }.getOrDefault(p.substringAfterLast('.'))
        label to t
    }
    return ScreenDay(times.values.sum(), named)
}

/**
 * Today's screen time: the total, and the apps used most, each with a bar against the busiest. It reads usage access,
 * which it asks for with a tap while it's missing; it reads again each minute while home shows, never while hidden.
 * A tap opens Digital Wellbeing where the phone has it.
 */
@Composable
fun ScreenTimeWidget(cell: HomeCell, ink: Color) {
    val colors = rememberWidgetColors(cell, ink)
    val context = LocalContext.current
    val onScreen = rememberOnScreen()
    val intro = LocalWidgetIntro.current
    var day by remember { mutableStateOf<ScreenDay?>(null) }
    var allowed by remember { mutableStateOf(true) }
    LaunchedEffect(onScreen) {
        while (onScreen) {
            val d = withContext(Dispatchers.IO) { readScreenDay(context) }
            allowed = d != null; day = d
            delay(60_000)
        }
    }
    val open = {
        if (!allowed) SystemActions.start(context, Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS))
        else if (!SystemActions.start(context, Intent().setClassName("com.google.android.apps.wellbeing", "com.google.android.apps.wellbeing.settings.TopLevelSettingsActivity")))
            SystemActions.start(context, Intent(android.provider.Settings.ACTION_SETTINGS))
        Unit
    }
    WidgetFrame(cell, colors, onClick = open) { ws ->
        if (!allowed) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Outlined.HourglassBottom, null, Modifier.size(ws.min * .3f), tint = colors.accent)
                if (!ws.tiny) Text("Tap to allow usage access", color = colors.muted, fontSize = ws.text(.08f, 10f, 15f), textAlign = TextAlign.Center, maxLines = 2)
            }
            return@WidgetFrame
        }
        val d = day ?: return@WidgetFrame
        val shown = FastOutSlowInEasing.transform(intro().coerceIn(0f, 1f))
        @Composable
        fun Total(big: Boolean) = Column {
            Text(durationText(d.total), color = colors.content, fontSize = if (big) ws.text(.2f, 14f, 44f) else ws.textByHeight(.3f, 12f, 26f), fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text("Screen time today", color = colors.muted, fontSize = if (big) ws.text(.07f, 9f, 14f) else ws.textByHeight(.16f, 9f, 13f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val top = d.apps.firstOrNull()?.second?.coerceAtLeast(1L) ?: 1L
        @Composable
        fun AppRow(name: String, t: Long, i: Int) = Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f), color = colors.content, fontSize = ws.text(.065f, 10f, 15f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(durationText(t), color = colors.muted, fontSize = ws.text(.06f, 9f, 14f), maxLines = 1)
            }
            Box(Modifier.padding(top = 3.dp).fillMaxWidth().height(5.dp).clip(CircleShape).background(colors.track)) {
                // Bars grow in on the entrance, the busiest first.
                Box(Modifier.fillMaxHeight().fillMaxWidth((t.toFloat() / top).coerceIn(.03f, 1f)).graphicsLayer {
                    scaleX = (shown * 1.2f - i * .08f).coerceIn(0f, 1f); transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, .5f)
                }.clip(CircleShape).background(colors.accent))
            }
        }
        when {
            ws.tiny -> Box(Modifier.fillMaxSize(), Alignment.Center) { Total(big = true) }
            ws.slim || (ws.wide && ws.height < 120.dp) -> Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Total(big = false)
                d.apps.take(2).takeIf { it.isNotEmpty() && ws.width > 200.dp }?.let { apps ->
                    Text(apps.joinToString("  ·  ") { (n, t) -> "$n ${durationText(t)}" }, Modifier.weight(1f).padding(start = 14.dp), color = colors.muted,
                        fontSize = ws.textByHeight(.15f, 9f, 13f), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End)
                }
            }
            else -> BoxWithConstraints(Modifier.fillMaxSize()) {
                // As many apps as fit under the total.
                val rows = ((maxHeight.value - 64f) / 30f).toInt().coerceIn(0, 6)
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Total(big = true)
                    if (d.apps.isEmpty()) Text("Nothing yet today", color = colors.muted, fontSize = ws.text(.065f, 10f, 14f))
                    d.apps.take(rows).forEachIndexed { i, (n, t) -> AppRow(n, t, i) }
                }
            }
        }
    }
}

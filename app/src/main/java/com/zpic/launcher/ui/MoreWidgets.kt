package com.zpic.launcher.ui

import android.Manifest
import android.app.SearchManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.speech.RecognizerIntent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.Settings
import com.zpic.launcher.system.SystemActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/*
 * The rest of Zpic's widgets: search, agenda, timer and stopwatch, notes, world clock, countdown and quick actions.
 * Each keeps what it needs in its own item's options, so it travels with the item and needs no setting of its own.
 */

enum class SearchStyle(val label: String) { Pill("Pill"), Bar("With voice"), Minimal("Minimal") }
enum class TimerStyle(val label: String) { Timer("Timer"), Stopwatch("Stopwatch") }
enum class NoteStyle(val label: String) { Plain("Note"), Paper("Lined"), Checklist("Checklist"), Voice("Voice") }
enum class WorldStyle(val label: String) { Digital("Digital"), Analog("Analog") }

fun HomeCell.searchStyle() = SearchStyle.entries.firstOrNull { it.name == style } ?: SearchStyle.Pill
fun HomeCell.timerStyle() = TimerStyle.entries.firstOrNull { it.name == style } ?: TimerStyle.Timer
fun HomeCell.noteStyle() = NoteStyle.entries.firstOrNull { it.name == style } ?: NoteStyle.Plain
fun HomeCell.worldStyle() = WorldStyle.entries.firstOrNull { it.name == style } ?: WorldStyle.Digital

private fun Context.has(permission: String) = ContextCompat.checkSelfPermission(this, permission) == android.content.pm.PackageManager.PERMISSION_GRANTED

// ---------------------------------------------------------------- Search

/** Where the search widget searches: Zpic's own search, the Google app, or the browser. */
enum class SearchEngine(val label: String) { Zpic("Zpic search"), Google("Google app"), Web("Browser") }
fun HomeCell.searchEngine() = SearchEngine.entries.firstOrNull { it.name == opts["engine"] } ?: SearchEngine.Zpic

private const val GOOGLE = "com.google.android.googlequicksearchbox"

internal fun runSearch(context: Context, engine: SearchEngine, openZpic: () -> Unit) {
    when (engine) {
        SearchEngine.Zpic -> openZpic()
        SearchEngine.Google -> if (!SystemActions.start(context, Intent("android.search.action.GLOBAL_SEARCH").setPackage(GOOGLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))) runSearch(context, SearchEngine.Web, openZpic)
        SearchEngine.Web -> if (!SystemActions.start(context, Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, "").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))) openZpic()
    }
}

/** Whether Google Lens can be opened here: the Google app, which carries it, is installed. */
internal fun hasLens(context: Context): Boolean = context.packageManager.getLaunchIntentForPackage(GOOGLE) != null ||
    context.packageManager.getLaunchIntentForPackage("com.google.ar.lens") != null

/**
 * Opens Google Lens. Google publishes no stable way in, so each known entry is tried in turn: the Google app's
 * exported Lens screen (what other launchers' Google search bars use), the standalone Lens app, then its deep links.
 */
internal fun openLens(context: Context) {
    val tries = listOf(
        Intent().setComponent(android.content.ComponentName(GOOGLE, "com.google.android.apps.search.lens.LensExportedActivity")).putExtra("LensHomescreenShortcut", true),
        Intent.makeMainActivity(android.content.ComponentName("com.google.ar.lens", "com.google.vr.apps.ornament.app.lens.LensLauncherActivity")),
        Intent(Intent.ACTION_VIEW, android.net.Uri.parse("google://lens")).setPackage(GOOGLE),
        Intent(Intent.ACTION_VIEW, android.net.Uri.parse("googleapp://lens")).setPackage(GOOGLE),
    )
    if (tries.none { SystemActions.start(context, it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }) SystemActions.toast(context, "Google Lens isn't available on this phone")
}

internal fun voiceSearch(context: Context) {
    if (!SystemActions.start(context, Intent(RecognizerIntent.ACTION_WEB_SEARCH).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)))
        SystemActions.start(context, Intent(Intent.ACTION_VOICE_COMMAND).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
fun SearchWidget(cell: HomeCell, ink: Color) {
    val context = LocalContext.current
    val colors = rememberWidgetColors(cell, ink)
    val openZpic = LocalOpenSearch.current
    val engine = cell.searchEngine()
    val go = { runSearch(context, engine, openZpic) }
    val lens = remember { hasLens(context) } && cell.opts["lens"] != "0"
    // The hint flows through what search can do, while widgets may move; otherwise it stays on the first.
    val hints = remember(engine) {
        if (engine == SearchEngine.Zpic) listOf("Search apps", "Search the web", "Try 12 × 8", "Find a setting") else listOf("Search the web", "Ask anything", "Find a place")
    }
    val ambient = LocalWidgetAmbient.current
    // Shown in turn for a while after home comes into view, then back on the first, at rest: a hint turning over for as
    // long as home was on screen kept it drawing frames.
    val onScreen = rememberOnScreen()
    val hint by produceState(0, ambient, hints, onScreen) { value = 0; if (ambient && onScreen) repeat(hints.size) { delay(3600); value = (value + 1) % hints.size } }
    // A narrow bar can't fit the longer hints, which were cut to "Try …": it rotates short ones.
    val short = remember(engine) { if (engine == SearchEngine.Zpic) listOf("Search", "Apps", "Web", "Settings") else listOf("Search", "Ask", "Places") }
    WidgetFrame(cell, colors, onClick = go, padding = .14f, maxPadding = 14.dp) { ws ->
        val voice = cell.searchStyle() == SearchStyle.Bar
        if (ws.tiny || ws.width < 72.dp) {
            Box(Modifier.fillMaxSize(), Alignment.Center) { Icon(Icons.Outlined.Search, "Search", Modifier.size(ws.min * .5f), tint = colors.accent) }
            return@WidgetFrame
        }
        val tall = ws.height > 110.dp && !ws.wide
        val big = if (tall) ws.text(.13f, 16f, 30f) else ws.textByHeight(.34f, 14f, 22f)
        val row: @Composable (Modifier) -> Unit = { m ->
            Row(m, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(big.value.dp * 1.9f).clip(CircleShape).background(colors.accent), Alignment.Center) {
                    Icon(Icons.Outlined.Search, null, Modifier.fillMaxSize(.55f), tint = colors.onAccent)
                }
                Spacer(Modifier.width(12.dp))
                AnimatedContent(
                    if (ws.width < 210.dp) short[hint % short.size] else hints[hint % hints.size], Modifier.weight(1f),
                    transitionSpec = { (slideInVertically(tween(420, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(420))) togetherWith (slideOutVertically(tween(300)) { -it } + fadeOut(tween(260))) },
                    label = "hint",
                ) { t -> Text(t, color = colors.muted, fontSize = big, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                if (cell.searchStyle() != SearchStyle.Minimal && (voice || ws.width > 200.dp)) Icon(
                    Icons.Outlined.Mic, "Voice search", Modifier.size(big.value.dp * 2f).clip(CircleShape).background(colors.soft).widgetTap { voiceSearch(context) }.padding(big.value.dp * .45f),
                    tint = colors.content,
                )
                // Google Lens beside the microphone, where the Google app can open it.
                if (lens && cell.searchStyle() != SearchStyle.Minimal && ws.width > 150.dp) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Outlined.CenterFocusStrong, "Search with Google Lens", Modifier.size(big.value.dp * 2f).clip(CircleShape).background(colors.soft).widgetTap { openLens(context) }.padding(big.value.dp * .45f),
                        tint = colors.content,
                    )
                }
            }
        }
        if (tall) Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Text(greeting(), color = colors.content, fontSize = ws.text(.14f, 18f, 34f), fontWeight = FontWeight.SemiBold, letterSpacing = (-.4).sp, maxLines = 2)
            row(Modifier.fillMaxWidth().clip(CircleShape).background(colors.soft).padding(6.dp))
        } else row(Modifier.fillMaxSize())
    }
}

/** "Good morning" and so on, for whatever time it is. */
internal fun greeting(at: Calendar = Calendar.getInstance()): String = when (at.get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Good night"
}

// ---------------------------------------------------------------- Agenda

internal data class Event(val id: Long, val title: String, val begin: Long, val end: Long, val allDay: Boolean, val color: Int)

/** The next [max] events in the coming [days] days, earliest first, from every visible calendar. */
internal fun upcomingEvents(context: Context, days: Int, max: Int = 24): List<Event> {
    if (!context.has(Manifest.permission.READ_CALENDAR)) return emptyList()
    val start = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }.timeInMillis
    val now = System.currentTimeMillis()
    val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also { ContentUris.appendId(it, start); ContentUris.appendId(it, start + days * 86_400_000L) }.build()
    return runCatching {
        context.contentResolver.query(
            uri, arrayOf(CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.DISPLAY_COLOR),
            "${CalendarContract.Instances.VISIBLE}=1", null, "${CalendarContract.Instances.BEGIN} ASC",
        )?.use { c ->
            buildList {
                while (c.moveToNext() && size < max) {
                    val e = Event(c.getLong(0), c.getString(1).orEmpty().ifBlank { "Untitled" }, c.getLong(2), c.getLong(3), c.getInt(4) == 1, c.getInt(5))
                    // Done already: gone. All-day events are kept for their whole day.
                    if (e.end > now) add(e)
                }
            }
        }.orEmpty()
    }.getOrDefault(emptyList())
}

/** "Today", "Tomorrow" or "Wed 12", for a day header. */
private fun dayName(at: Long, locale: java.util.Locale): String {
    // Both days at noon to the minute, and rounded: dividing what was left truncated an evening tomorrow into today.
    fun noon(c: Calendar) = c.apply { set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
    val diff = Math.round((noon(Calendar.getInstance().apply { timeInMillis = at }) - noon(Calendar.getInstance())) / 86_400_000.0).toInt()
    return when (diff) { 0 -> "Today"; 1 -> "Tomorrow"; else -> SimpleDateFormat("EEE d", locale).format(Date(at)) }
}

@Composable
fun AgendaWidget(cell: HomeCell, ink: Color) {
    val context = LocalContext.current
    val colors = rememberWidgetColors(cell, ink)
    val today = rememberToday()
    val days = cell.opts["days"]?.toIntOrNull()?.coerceIn(1, 14) ?: 3
    var asked by remember { mutableIntStateOf(0) }
    val granted = context.has(Manifest.permission.READ_CALENDAR)
    val ask = rememberPermissionAsk(Manifest.permission.READ_CALENDAR) { asked++ }
    val events by produceState(emptyList<Event>(), today.get(Calendar.MINUTE), asked, days, granted) { value = withContext(Dispatchers.IO) { upcomingEvents(context, days) } }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val time = remember { android.text.format.DateFormat.getTimeFormat(context) }
    val intro = LocalWidgetIntro.current
    WidgetFrame(cell, colors, onClick = { if (!granted) ask() else openCalendar(context) }) { ws ->
        if (!granted) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Outlined.Event, null, Modifier.size(ws.min * .26f), tint = colors.accent)
                if (!ws.tiny) Text("Tap to show your events", color = colors.muted, fontSize = ws.text(.08f, 11f, 15f), textAlign = TextAlign.Center, maxLines = 2)
            }
            return@WidgetFrame
        }
        val todays = events.count { dayName(it.begin, locale) == "Today" || it.begin < System.currentTimeMillis() }
        if (ws.tiny) {
            // Just how many are left today.
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$todays", color = colors.content, fontSize = ws.text(.42f, 16f), fontWeight = FontWeight.Light, maxLines = 1)
                Text(if (todays == 1) "event" else "events", color = colors.muted, fontSize = ws.text(.13f, 9f, 13f), maxLines = 1)
            }
            return@WidgetFrame
        }
        val line = ws.text(.085f, 12f, 16f)
        val rowH = (line.value * 3.1f).dp
        if (ws.slim) {
            val e = events.firstOrNull()
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(4.dp).fillMaxHeight(.7f).clip(CircleShape).background(e?.let { Color(it.color) } ?: colors.accent))
                Column(Modifier.padding(start = 12.dp)) {
                    Text(e?.title ?: "Nothing coming up", color = colors.content, fontSize = ws.textByHeight(.26f, 13f, 18f), fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (e != null) Text("${dayName(e.begin, locale)} · ${if (e.allDay) "All day" else time.format(Date(e.begin))}", color = colors.muted, fontSize = ws.textByHeight(.2f, 11f, 14f), maxLines = 1)
                }
            }
            return@WidgetFrame
        }
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(SimpleDateFormat("EEEE", locale).format(today.time), Modifier.weight(1f), color = colors.content, fontSize = ws.text(.12f, 15f, 26f), fontWeight = FontWeight.SemiBold, letterSpacing = (-.3).sp, maxLines = 1)
                Text(SimpleDateFormat("MMM d", locale).format(today.time), color = colors.accent, fontSize = line, fontWeight = FontWeight.Medium, maxLines = 1)
            }
            Spacer(Modifier.height(8.dp))
            if (events.isEmpty()) {
                Text("Nothing in the next ${if (days == 1) "day" else "$days days"}. Enjoy it.", color = colors.muted, fontSize = line, maxLines = 3)
                return@Column
            }
            // As many as fit, then how many more: a list inside a widget can't scroll without fighting home's swipes.
            val room = ((ws.height - line.value.dp * 3f) / rowH).toInt().coerceAtLeast(1)
            var lastDay = ""
            var used = 0
            val shown = mutableListOf<Pair<String?, Event>>()
            for (e in events) {
                val d = dayName(e.begin, locale)
                val header = d.takeIf { it != lastDay && lastDay.isNotEmpty() }
                val cost = if (header != null) 2 else 1
                if (used + cost > room) break
                shown += header to e; used += cost; lastDay = d
            }
            if (shown.isEmpty()) lastDay = ""
            shown.forEachIndexed { i, (header, e) ->
                // Rows flow in one after another on the entrance.
                val rowMod = Modifier.graphicsLayer {
                    val t = FastOutSlowInEasing.transform(((intro() * 1.6f - i * .12f) / .6f).coerceIn(0f, 1f))
                    alpha = t; translationY = (1f - t) * 12.dp.toPx()
                }
                Column(rowMod) {
                    if (header != null) Text(header, Modifier.padding(top = 4.dp, bottom = 2.dp), color = colors.accent, fontSize = line * .85f, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Row(Modifier.fillMaxWidth().height(rowH).clip(RoundedCornerShape(12.dp)).widgetTap {
                        SystemActions.start(context, Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, e.id)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(4.dp).fillMaxHeight(.72f).clip(CircleShape).background(Color(e.color).copy(alpha = 1f)))
                        Column(Modifier.padding(start = 10.dp).weight(1f)) {
                            Text(e.title, color = colors.content, fontSize = line, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (e.allDay) "All day" else "${time.format(Date(e.begin))} – ${time.format(Date(e.end))}", color = colors.muted, fontSize = line * .85f, maxLines = 1)
                        }
                    }
                }
            }
            val more = events.size - shown.size
            if (more > 0) Text("+$more more", color = colors.muted, fontSize = line * .85f, maxLines = 1)
        }
    }
}

// ---------------------------------------------------------------- Timer and stopwatch

private fun clockText(ms: Long, tenths: Boolean = false): String {
    val total = (ms.coerceAtLeast(0) / 1000)
    val h = total / 3600; val m = total / 60 % 60; val s = total % 60
    val base = if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    return if (tenths && h == 0L) base + ".${ms.coerceAtLeast(0) / 100 % 10}" else base
}

/** The time now, ticking every frame while something runs and home is on screen; read in draw blocks for smoothness. */
@Composable
private fun rememberTicking(running: Boolean, until: Long = Long.MAX_VALUE): androidx.compose.runtime.MutableLongState {
    val now = remember { mutableLongStateOf(System.currentTimeMillis()) }
    val onScreen = rememberOnScreen()
    LaunchedEffect(running, onScreen, until) {
        now.longValue = System.currentTimeMillis()
        // Stops at [until]: a timer that's done needs no more frames.
        if (running && onScreen) while (now.longValue < until) withFrameMillis { now.longValue = System.currentTimeMillis() }
    }
    return now
}

/** Hands a timer to the phone's clock app, which rings it even when Zpic isn't on screen. */
private fun ringWithClock(context: Context, seconds: Int): Boolean = SystemActions.start(
    context,
    Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceIn(1, 86_399))
        .putExtra(AlarmClock.EXTRA_MESSAGE, "Zpic timer").putExtra(AlarmClock.EXTRA_SKIP_UI, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
)

@Composable
fun TimerWidget(cell: HomeCell, ink: Color) {
    if (cell.timerStyle() == TimerStyle.Stopwatch) { StopwatchWidget(cell, ink); return }
    val context = LocalContext.current
    val colors = rememberWidgetColors(cell, ink)
    val update = LocalWidgetUpdate.current
    val haptics = LocalHaptics.current
    val dur = cell.opts["dur"]?.toLongOrNull()?.coerceIn(5_000L, 86_399_000L) ?: 300_000L
    val end = cell.opts["end"]?.toLongOrNull()
    val rem = cell.opts["rem"]?.toLongOrNull()
    val rings = cell.opts["ring"] != "0"
    val running = end != null
    val now = rememberTicking(running, until = end ?: Long.MAX_VALUE)
    // Read here only through derived states that change once a second at most: the ring reads the time itself, in draw.
    val done by remember(end) { derivedStateOf { end != null && end - now.longValue <= 0 } }
    val left = { when { end != null -> end - now.longValue; rem != null -> rem; else -> dur } }
    val shownSecs by remember(end, rem, dur) { derivedStateOf { (left().coerceAtLeast(0) + 999) / 1000 } }
    LaunchedEffect(done) { if (done) haptics?.confirm() }
    fun set(f: (HomeCell) -> HomeCell) = update(cell.id, f)
    val start = {
        val ms = rem?.takeIf { it > 0 } ?: dur
        set { it.withOpt("end", "${System.currentTimeMillis() + ms}").withOpt("rem", null) }
        if (rings && !ringWithClock(context, (ms / 1000).toInt())) SystemActions.toast(context, "No clock app to ring it, so it'll only show here")
    }
    val pause = {
        if (rings) SystemActions.toast(context, "Your Clock app is running it too: pause it there")
        set { it.withOpt("rem", "${(end ?: 0L) - System.currentTimeMillis()}").withOpt("end", null) }
    }
    val reset = { set { it.withOpt("end", null).withOpt("rem", null) } }
    val ringColor by animateColorAsState(if (done) colors.alert else colors.accent, tween(400), label = "done")
    // A finished timer pulses for half a minute to be noticed, then rests red until tapped.
    val pulse = rememberLoop(1200, running = rememberBriefly(done && rememberOnScreen(), 30_000))
    WidgetFrame(cell, colors, onClick = { if (done) reset() else if (running) pause() else start() }) { ws ->
        val text = if (done) "Done" else clockText(shownSecs * 1000)
        val ring: @Composable (Modifier) -> Unit = { m ->
            androidx.compose.foundation.layout.BoxWithConstraints(m, Alignment.Center) {
                // Material 3 Expressive's wavy ring: it waves while the timer runs and lies smooth while it waits. The
                // time is read in its draw, so it drains smoothly while the digits change once a second.
                WavyRing({ val l = when { end != null -> end - now.longValue; rem != null -> rem; else -> dur }; (l.toFloat() / dur).coerceIn(0f, 1f) },
                    ringColor, colors.track, active = running && !done, side = min(maxWidth, maxHeight))
                pulse?.let { p -> Canvas(Modifier.fillMaxSize()) { drawCircle(ringColor.copy(alpha = (1f - p.value) * .4f), size.minDimension / 2f * (.7f + .3f * p.value), style = Stroke(size.minDimension * .05f)) } }
                AnimatedContent(text, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) }, label = "t") { t ->
                    Text(t, color = colors.content, fontSize = (ws.min.value * .2f / (if (t.length > 5) 1.3f else 1f)).coerceIn(11f, 54f).sp, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Default, letterSpacing = (-.5).sp, maxLines = 1)
                }
            }
        }
        if (ws.tiny || (!ws.wide && ws.height < 150.dp)) { ring(Modifier.size(ws.min)); return@WidgetFrame }
        if (ws.wide || ws.slim) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            ring(Modifier.size(ws.height))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!ws.slim) Presets(cell, colors, running) { ms -> set { it.withOpt("dur", "$ms").withOpt("rem", null).withOpt("end", null) } }
                TimerButtons(colors, running && !done, done || rem != null, ws.textByHeight(.22f, 30f, 48f).value.dp, if (done) reset else start, pause, reset)
            }
        } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
            ring(Modifier.weight(1f).fillMaxWidth())
            TimerButtons(colors, running && !done, done || rem != null, min(44.dp, ws.width * .22f), if (done) reset else start, pause, reset)
        }
    }
}

@Composable
private fun TimerButtons(colors: WidgetColors, running: Boolean, resettable: Boolean, size: androidx.compose.ui.unit.Dp, start: () -> Unit, pause: () -> Unit, reset: () -> Unit) {
    val motion = LocalMotion.current
    val corner = animateFloatAsState(if (running) .3f else .5f, motion.settle(), label = "shape")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(size).graphicsLayer { shape = RoundedCornerShape(percent = (corner.value * 100).toInt()); clip = true }.background(colors.accent).widgetTap { if (running) pause() else start() }, Alignment.Center) {
            Icon(if (running) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, if (running) "Pause" else "Start", Modifier.size(size * .52f), tint = colors.onAccent)
        }
        if (resettable || running) Box(Modifier.size(size).clip(CircleShape).background(colors.soft).widgetTap(reset), Alignment.Center) {
            Icon(Icons.Outlined.Refresh, "Reset", Modifier.size(size * .48f), tint = colors.content)
        }
    }
}

@Composable
private fun Presets(cell: HomeCell, colors: WidgetColors, running: Boolean, onPick: (Long) -> Unit) {
    if (running) return
    val dur = cell.opts["dur"]?.toLongOrNull() ?: 300_000L
    // Only as many chips as fit whole: squeezed into too little width, the last ones were crushed into slivers.
    androidx.compose.foundation.layout.BoxWithConstraints {
    val fit = ((maxWidth.value + 6f) / 52f).toInt().coerceIn(0, 4)
    if (fit < 2) return@BoxWithConstraints
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(1, 5, 10, 25).take(fit).forEach { m ->
            val on = dur == m * 60_000L
            Text(
                "${m}m", Modifier.clip(CircleShape).background(if (on) colors.accent else colors.soft).widgetTap { onPick(m * 60_000L) }.padding(horizontal = 10.dp, vertical = 5.dp),
                color = if (on) colors.onAccent else colors.content, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false,
            )
        }
    }
    }
}

@Composable
private fun StopwatchWidget(cell: HomeCell, ink: Color) {
    val colors = rememberWidgetColors(cell, ink)
    val update = LocalWidgetUpdate.current
    val startAt = cell.opts["start"]?.toLongOrNull()
    val acc = cell.opts["acc"]?.toLongOrNull() ?: 0L
    val running = startAt != null
    val now = rememberTicking(running)
    val elapsed by remember(startAt, acc) { derivedStateOf { acc + (startAt?.let { now.longValue - it } ?: 0L) } }
    val tenths by remember(startAt, acc) { derivedStateOf { elapsed / 100 } }
    fun set(f: (HomeCell) -> HomeCell) = update(cell.id, f)
    val toggle = {
        if (running) set { it.withOpt("acc", "${acc + System.currentTimeMillis() - startAt!!}").withOpt("start", null) }
        else set { it.withOpt("start", "${System.currentTimeMillis()}") }
    }
    val reset = { set { it.withOpt("start", null).withOpt("acc", null) } }
    WidgetFrame(cell, colors, onClick = toggle) { ws ->
        val text = clockText(tenths * 100, tenths = true)
        val sweep: @Composable (Modifier) -> Unit = { m ->
            androidx.compose.foundation.layout.BoxWithConstraints(m, Alignment.Center) {
                // One lap of the wavy ring a minute, waving while it runs.
                WavyRing({ ((acc + (startAt?.let { now.longValue - it } ?: 0L)) % 60_000L) / 60_000f }, colors.accent, colors.track, active = running, side = min(maxWidth, maxHeight))
                Text(text, color = colors.content, fontSize = (ws.min.value * .17f).coerceIn(10f, 46f).sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
        if (ws.tiny || (!ws.wide && ws.height < 150.dp)) { sweep(Modifier.size(ws.min)); return@WidgetFrame }
        if (ws.wide) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            sweep(Modifier.size(ws.height))
            Spacer(Modifier.width(14.dp))
            TimerButtons(colors, running, acc > 0 || running, min(48.dp, ws.height * .34f), toggle, toggle, reset)
        } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            sweep(Modifier.weight(1f).fillMaxWidth())
            TimerButtons(colors, running, acc > 0 || running, min(44.dp, ws.width * .22f), toggle, toggle, reset)
        }
    }
}

// ---------------------------------------------------------------- Note

/** The editor for a note, opened by tapping it; shared with the style sheet. */
internal val LocalNoteEditor = androidx.compose.runtime.staticCompositionLocalOf<(HomeCell) -> Unit> { {} }

private const val DONE = "✓ "

@Composable
fun NoteWidget(cell: HomeCell, ink: Color) {
    if (cell.noteStyle() == NoteStyle.Voice) { VoiceNoteWidget(cell, ink); return }
    val colors = rememberWidgetColors(cell, ink)
    val edit = LocalNoteEditor.current
    val update = LocalWidgetUpdate.current
    val text = cell.opts["text"].orEmpty()
    val style = cell.noteStyle()
    WidgetFrame(cell, colors, onClick = { edit(cell) }, padding = .1f) { ws ->
        val font = ws.text(.095f, 12f, 22f)
        if (text.isBlank()) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(if (style == NoteStyle.Checklist) Icons.Outlined.CheckCircle else Icons.Outlined.StickyNote2, null, Modifier.size(ws.min * .24f), tint = colors.accent)
                if (!ws.tiny) Text(if (style == NoteStyle.Checklist) "Tap to add a list" else "Tap to write a note", Modifier.padding(top = 6.dp), color = colors.muted, fontSize = font * .9f, textAlign = TextAlign.Center, maxLines = 2)
            }
            return@WidgetFrame
        }
        when (style) {
            NoteStyle.Checklist -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val lines = text.lines().filter { it.isNotBlank() }
                val room = (ws.height.value / (font.value * 2.1f)).toInt().coerceAtLeast(1)
                lines.take(room).forEachIndexed { i, l ->
                    val checked = l.startsWith(DONE)
                    val strike = animateFloatAsState(if (checked) 1f else 0f, LocalMotion.current.settle(), label = "strike")
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).widgetTap {
                        // Ticks the item off, or back on, right on home.
                        update(cell.id) { c ->
                            val all = c.opts["text"].orEmpty().lines().toMutableList()
                            val at = all.indexOfFirst { it == l }.takeIf { it >= 0 } ?: return@update c
                            all[at] = if (checked) l.removePrefix(DONE) else DONE + l
                            c.withOpt("text", all.joinToString("\n"))
                        }
                    }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (checked) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked, null, Modifier.size(font.value.dp * 1.3f), tint = if (checked) colors.accent else colors.muted)
                        Box(Modifier.padding(start = 8.dp)) {
                            Text(l.removePrefix(DONE), color = if (checked) colors.muted else colors.content, fontSize = font, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                textDecoration = if (checked && strike.value > .99f) TextDecoration.LineThrough else null)
                            // The line is drawn across as it's ticked, then becomes the text's own strike.
                            if (strike.value in .01f..0.99f) Canvas(Modifier.matchParentSize()) {
                                drawLine(colors.muted, Offset(0f, size.height / 2), Offset(size.width * strike.value, size.height / 2), 1.5.dp.toPx())
                            }
                        }
                    }
                }
                if (lines.size > room) Text("+${lines.size - room} more", color = colors.muted, fontSize = font * .8f)
            }
            else -> Box(Modifier.fillMaxSize()) {
                if (style == NoteStyle.Paper) Canvas(Modifier.fillMaxSize()) {
                    val step = font.toPx() * 1.45f
                    var y = step * 1.05f
                    while (y < size.height) { drawLine(colors.track, Offset(0f, y), Offset(size.width, y), 1.dp.toPx()); y += step }
                }
                AnimatedContent(text, transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) }, label = "note") { t ->
                    Text(t, color = colors.content, fontSize = font, lineHeight = font * 1.45f, overflow = TextOverflow.Ellipsis, maxLines = (ws.height.value / (font.value * 1.45f)).toInt().coerceAtLeast(1))
                }
            }
        }
    }
}

// ---------------------------------------------------------------- World clock

/** A city's name from its zone: "America/New_York" is New York. */
internal fun cityOf(zone: String) = zone.substringAfterLast('/').replace('_', ' ')

internal fun HomeCell.zones(): List<String> = opts["zones"]?.split(',')?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }
    ?: listOf(if (TimeZone.getDefault().id == "Europe/London") "America/New_York" else "Europe/London")

/** "+5:30" against this phone's own time, or "Same time". */
private fun offsetLabel(zone: TimeZone, now: Long): String {
    val diff = zone.getOffset(now) - TimeZone.getDefault().getOffset(now)
    if (diff == 0) return "Same time"
    val m = abs(diff) / 60_000; val sign = if (diff > 0) "+" else "−"
    return if (m % 60 == 0) "$sign${m / 60}h" else "$sign${m / 60}:%02d".format(m % 60)
}

@Composable
fun WorldClockWidget(cell: HomeCell, ink: Color, s: Settings) {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val context = LocalContext.current
    val colors = rememberWidgetColors(cell, ink)
    val minute by produceState(System.currentTimeMillis() / 60_000) {
        while (true) { delay(60_000 - System.currentTimeMillis() % 60_000 + 50); value = System.currentTimeMillis() / 60_000 }
    }
    val now = minute * 60_000
    val zones = cell.zones()
    val h24 = when (s.hourFormat) { com.zpic.launcher.data.HourFormat.H24 -> true; com.zpic.launcher.data.HourFormat.H12 -> false; else -> android.text.format.DateFormat.is24HourFormat(context) }
    WidgetFrame(cell, colors, onClick = { SystemActions.start(context, Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }) { ws ->
        val rows = when { ws.tiny -> 1; ws.slim -> minOf(zones.size, 2); else -> zones.size.coerceAtMost(((ws.height.value) / 54f).toInt().coerceAtLeast(1)) }
        val shown = zones.take(rows)
        val analog = cell.worldStyle() == WorldStyle.Analog
        if (shown.size == 1 || ws.slim && !ws.wide) {
            val z = TimeZone.getTimeZone(shown.first())
            val f = SimpleDateFormat(if (h24) "HH:mm" else "h:mm", locale).apply { timeZone = z }
            if (analog && !ws.wide) Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Dial(z, now, colors, Modifier.weight(1f).fillMaxWidth())
                if (!ws.tiny) Text(cityOf(z.id), color = colors.content, fontSize = ws.text(.09f, 11f, 16f), fontWeight = FontWeight.Medium, maxLines = 1)
            } else Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                if (analog) { Dial(z, now, colors, Modifier.size(ws.height)); Spacer(Modifier.width(12.dp)) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    Text(cityOf(z.id), color = colors.accent, fontSize = ws.text(.1f, 10f, 18f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(f.format(Date(now)), color = colors.content, fontSize = if (ws.wide) ws.textByHeight(.42f, 16f, 64f) else ws.text(.3f, 14f), fontWeight = FontWeight.Light, letterSpacing = (-1).sp, maxLines = 1)
                    if (!ws.tiny && !ws.slim) Text(offsetLabel(z, now), color = colors.muted, fontSize = ws.text(.07f, 10f, 14f), maxLines = 1)
                }
            }
            return@WidgetFrame
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
            shown.forEach { id ->
                val z = TimeZone.getTimeZone(id)
                val f = SimpleDateFormat(if (h24) "HH:mm" else "h:mm", locale).apply { timeZone = z }
                // The dial tells the time in the analog design, so its row keeps the room for the city's name; the
                // digital one gives the time the end of the row, sized to the width.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (analog) { Dial(z, now, colors, Modifier.size(min(48.dp, ws.height / rows * .82f))); Spacer(Modifier.width(12.dp)) }
                    Column(Modifier.weight(1f)) {
                        Text(cityOf(id), color = colors.content, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (analog) "${f.format(Date(now))} · ${offsetLabel(z, now)}" else offsetLabel(z, now), color = colors.muted, fontSize = 12.sp, maxLines = 1)
                    }
                    if (!analog) Text(f.format(Date(now)), Modifier.padding(start = 8.dp), color = colors.content, fontSize = (ws.width.value * .1f).coerceIn(16f, 30f).sp, fontWeight = FontWeight.Light, letterSpacing = (-.6).sp, maxLines = 1)
                }
            }
        }
    }
}

/** A small clock face for one zone; its hands glide to each new minute. */
@Composable
private fun Dial(zone: TimeZone, now: Long, colors: WidgetColors, modifier: Modifier) {
    val c = Calendar.getInstance(zone).apply { timeInMillis = now }
    val minutes = c.get(Calendar.HOUR) * 60 + c.get(Calendar.MINUTE)
    // Glides forward to each new minute; at twelve, where the count starts again, it jumps instead of spinning back.
    val handAnim = remember { androidx.compose.animation.core.Animatable(minutes.toFloat()) }
    val spec = LocalMotion.current.settle<Float>()
    LaunchedEffect(minutes) { if (minutes < handAnim.value) handAnim.snapTo(minutes.toFloat()) else handAnim.animateTo(minutes.toFloat(), spec) }
    val hand = handAnim.value
    val night = c.get(Calendar.HOUR_OF_DAY) !in 7..19
    Canvas(modifier) {
        val r = size.minDimension / 2f
        drawCircle(if (night) lerp(colors.soft, Color.Black, .25f) else colors.soft, r)
        for (i in 0 until 12) {
            val a = i / 12f * 2f * PI.toFloat()
            drawCircle(colors.muted.copy(alpha = .5f), r * .035f, center + Offset(sin(a), -cos(a)) * r * .82f)
        }
        val ha = hand / 720f * 2f * PI.toFloat(); val ma = (hand % 60f) / 60f * 2f * PI.toFloat()
        drawLine(colors.content, center, center + Offset(sin(ha), -cos(ha)) * r * .5f, r * .1f, StrokeCap.Round)
        drawLine(colors.accent, center, center + Offset(sin(ma), -cos(ma)) * r * .74f, r * .07f, StrokeCap.Round)
        drawCircle(colors.accent, r * .08f)
    }
}

// ---------------------------------------------------------------- Countdown

/** The countdown's editor, opened by tapping it. */
internal val LocalCountdownEditor = androidx.compose.runtime.staticCompositionLocalOf<(HomeCell) -> Unit> { {} }

@Composable
fun CountdownWidget(cell: HomeCell, ink: Color) {
    val colors = rememberWidgetColors(cell, ink)
    val edit = LocalCountdownEditor.current
    val today = rememberToday()
    val target = cell.opts["date"]?.toLongOrNull()
    val from = cell.opts["from"]?.toLongOrNull()
    val title = cell.opts["title"]?.ifBlank { null } ?: "Countdown"
    val day = today.timeInMillis / 86_400_000L
    val intro = LocalWidgetIntro.current
    WidgetFrame(cell, colors, onClick = { edit(cell) }) { ws ->
        if (target == null) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Outlined.Event, null, Modifier.size(ws.min * .26f), tint = colors.accent)
                if (!ws.tiny) Text("Tap to count down to a day", color = colors.muted, fontSize = ws.text(.08f, 11f, 15f), textAlign = TextAlign.Center, maxLines = 2)
            }
            return@WidgetFrame
        }
        // Days in the phone's own time zone, so midnight is midnight here.
        val zoneDay = { ms: Long -> (ms + TimeZone.getDefault().getOffset(ms)) / 86_400_000L }
        val left = (target - zoneDay(today.timeInMillis)).toInt()
        val number = abs(left)
        val unit = when { left == 0 -> "Today"; number == 1 -> if (left > 0) "day to go" else "day ago"; else -> if (left > 0) "days to go" else "days ago" }
        val total = ((target - (from ?: target - 30)).coerceAtLeast(1)).toFloat()
        val progress = (1f - left / total).coerceIn(0f, 1f)
        val shownN = (number * FastOutSlowInEasing.transform(intro().coerceIn(0f, 1f))).toInt()
        val ring: @Composable (Modifier) -> Unit = { m ->
            androidx.compose.foundation.layout.BoxWithConstraints(m, Alignment.Center) {
                // A still wave: the days ahead, drawn the Expressive way, filling as the day comes closer.
                WavyRing({ progress * FastOutSlowInEasing.transform(intro().coerceIn(0f, 1f)) }, colors.accent, colors.track, active = true, still = true, side = min(maxWidth, maxHeight))
                Text(if (left == 0) "🎉" else "$shownN", color = colors.content, fontSize = (ws.min.value * .26f).coerceIn(12f, 60f).sp, fontWeight = FontWeight.Light, letterSpacing = (-1).sp, maxLines = 1)
            }
        }
        @Suppress("UNUSED_VARIABLE") val d = day
        if (ws.tiny) { ring(Modifier.size(ws.min)); return@WidgetFrame }
        if (ws.wide || ws.slim) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            ring(Modifier.size(ws.height))
            Column(Modifier.padding(start = 14.dp)) {
                Text(title, color = colors.content, fontSize = ws.textByHeight(.2f, 13f, 22f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(unit, color = colors.muted, fontSize = ws.textByHeight(.15f, 11f, 16f), maxLines = 1)
            }
        } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ring(Modifier.weight(1f).fillMaxWidth())
            Text(title, color = colors.content, fontSize = ws.text(.09f, 12f, 20f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(unit, color = colors.muted, fontSize = ws.text(.07f, 10f, 15f), maxLines = 1)
        }
    }
}

// ---------------------------------------------------------------- Quick actions

/** One thing the actions widget can do. */
enum class QuickAction(val label: String, val icon: ImageVector) {
    Torch("Torch", Icons.Outlined.FlashlightOn), Camera("Camera", Icons.Outlined.CameraAlt), Alarm("Alarms", Icons.Outlined.Alarm),
    Timer("Timers", Icons.Outlined.Timer), Calculator("Calculator", Icons.Outlined.Calculate), Wifi("Internet", Icons.Outlined.Wifi),
    Bluetooth("Bluetooth", Icons.Outlined.Bluetooth), Volume("Volume", Icons.Outlined.VolumeUp), Web("Browser", Icons.Outlined.Language),
    Settings("Settings", Icons.Outlined.Settings),
}

internal fun HomeCell.actions(): List<QuickAction> = opts["items"]?.split(',')?.mapNotNull { n -> QuickAction.entries.firstOrNull { it.name == n } }?.takeIf { it.isNotEmpty() }
    ?: listOf(QuickAction.Torch, QuickAction.Camera, QuickAction.Alarm, QuickAction.Calculator)

private fun run(context: Context, a: QuickAction, torch: () -> Unit) {
    fun go(i: Intent) = SystemActions.start(context, i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    val ok = when (a) {
        QuickAction.Torch -> { torch(); true }
        QuickAction.Camera -> go(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        QuickAction.Alarm -> go(Intent(AlarmClock.ACTION_SHOW_ALARMS))
        QuickAction.Timer -> go(Intent(AlarmClock.ACTION_SHOW_TIMERS))
        QuickAction.Calculator -> go(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR))
        QuickAction.Wifi -> go(Intent(android.provider.Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
        QuickAction.Bluetooth -> go(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))
        QuickAction.Volume -> go(Intent(android.provider.Settings.Panel.ACTION_VOLUME))
        QuickAction.Web -> go(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER))
        QuickAction.Settings -> go(Intent(android.provider.Settings.ACTION_SETTINGS))
    }
    if (!ok) SystemActions.toast(context, "Nothing on this phone opens ${a.label.lowercase()}")
}

/** Whether the torch is on, and a way to switch it, through the camera's flash: no permission needed. */
@Composable
private fun rememberTorch(): Pair<Boolean, () -> Unit> {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(CameraManager::class.java) }
    val id = remember { runCatching { manager.cameraIdList.firstOrNull { manager.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true } }.getOrNull() }
    var on by remember { mutableStateOf(false) }
    DisposableEffect(id) {
        val cb = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) { if (cameraId == id) on = enabled }
        }
        runCatching { manager.registerTorchCallback(cb, null) }
        onDispose { runCatching { manager.unregisterTorchCallback(cb) } }
    }
    return on to { if (id == null) SystemActions.toast(context, "This phone has no torch") else runCatching { manager.setTorchMode(id, !on) } }
}

@Composable
fun ActionsWidget(cell: HomeCell, ink: Color) {
    val context = LocalContext.current
    val colors = rememberWidgetColors(cell, ink)
    val (torchOn, toggleTorch) = rememberTorch()
    val items = cell.actions()
    val motion = LocalMotion.current
    WidgetFrame(cell, colors, padding = .08f, maxPadding = 12.dp) { ws ->
        // As many columns as fit at a comfortable button size, in as many rows as the height allows.
        val cellSize = 56.dp
        val cols = (ws.width / cellSize).toInt().coerceIn(1, items.size)
        val rows = ((items.size + cols - 1) / cols).coerceAtMost((ws.height / cellSize).toInt().coerceAtLeast(1))
        val shown = items.take(cols * rows)
        val button = min(ws.width / cols, ws.height / rows) * .82f
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
            shown.chunked(cols).forEach { line ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    line.forEach { a ->
                        val lit = a == QuickAction.Torch && torchOn
                        val fill by animateColorAsState(if (lit) colors.accent else colors.soft, motion.effects(), label = "fill")
                        // Switched on, a button morphs from a circle into a cookie, as Material 3 Expressive's toggles do.
                        Box(
                            Modifier.size(button).morphingShape(if (lit) androidx.compose.material3.MaterialShapes.Cookie9Sided else androidx.compose.material3.MaterialShapes.Circle, spin = 60f)
                                .background(fill).widgetTap { run(context, a, toggleTorch) },
                            Alignment.Center,
                        ) {
                            Icon(if (a == QuickAction.Torch && !torchOn) Icons.Outlined.FlashlightOff else a.icon, a.label, Modifier.size(button * .44f), tint = if (lit) colors.onAccent else colors.content)
                        }
                    }
                }
            }
        }
    }
}


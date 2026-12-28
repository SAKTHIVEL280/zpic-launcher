package com.zpic.launcher.ui

import android.Manifest
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.browse.MediaBrowser
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import android.provider.Settings as AndroidSettings
import android.service.media.MediaBrowserService
import android.view.KeyEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.scale
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zpic.launcher.ZpicApp
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.data.Settings
import com.zpic.launcher.system.DotsService
import com.zpic.launcher.system.SystemActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Zpic's own widgets. Each has a few designs (style), a background (look) in the theme's colours, an accent, a
 * background strength and a text size, all mixed freely. Every design fills whatever space it's given and lays
 * itself out for it, from an icon-sized square to the whole page: nothing is scaled to fit, and nothing has a size
 * it refuses.
 */

enum class MusicStyle(val label: String) { Disc("Record"), Card("Album art"), Bar("Bar"), Minimal("Minimal") }
enum class BatteryStyle(val label: String) { Ring("Ring"), Liquid("Capsule"), Bar("Bar"), Number("Number") }
enum class DateStyle(val label: String) { Big("Big date"), Agenda("Next event"), Month("Month") }

fun HomeCell.musicStyle() = MusicStyle.entries.firstOrNull { it.name == style } ?: MusicStyle.Disc
fun HomeCell.batteryStyle() = BatteryStyle.entries.firstOrNull { it.name == style } ?: BatteryStyle.Ring
fun HomeCell.dateStyle() = DateStyle.entries.firstOrNull { it.name == style } ?: DateStyle.Big

/** "72%" with a smaller percent sign, as a premium dial sets it: the number is what matters. */
internal fun percent(text: String, sign: Color = Color.Unspecified): AnnotatedString = buildAnnotatedString {
    if (text.endsWith('%')) { append(text.dropLast(1)); withStyle(SpanStyle(fontSize = .55.em, fontWeight = FontWeight.Medium, color = sign)) { append("%") } }
    else append(text)
}

/** How far a widget's entrance has got, 0 to 1; read it only in draw and layer blocks. */
internal val LocalWidgetIntro = staticCompositionLocalOf<() -> Float> { { 1f } }

/**
 * Any of Zpic's widgets, by kind. [preview] makes it inert, for pickers. Each time home comes back ([resumeTick]
 * changes) it settles in, and its own parts animate in with it: rings sweep, counts climb, days ripple.
 */
@Composable
fun BuiltInWidget(cell: HomeCell, box: DpSize, ink: Color, s: Settings, preview: Boolean = false, resumeTick: Int = 0) {
    val motion = LocalMotion.current
    val plays = motion.widgets && motion.entrances && !motion.reduced
    val intro = remember { Animatable(1f) }
    LaunchedEffect(resumeTick) {
        if (resumeTick > 0 && !preview && plays) { intro.snapTo(0f); intro.animateTo(1f, tween(760, easing = FastOutSlowInEasing)) }
    }
    val at = remember { { intro.value } }
    // A widget's own corners win; then the corners picked for all widgets; then each size's own.
    val paint = remember(cell.tint, cell.bg, cell.radius, s.widgetCorner) { WidgetPaint(cell.tint?.let { Color(it) }, cell.bg?.let { Color(it) }, (cell.radius ?: s.widgetCorner)?.dp) }
    val onScreen = rememberOnScreen()
    CompositionLocalProvider(
        LocalWidgetIntro provides at, LocalWidgetPaint provides paint,
        LocalWidgetEnabled provides (!preview && !LocalHomeEditing.current),
        LocalWidgetAmbient provides (motion.ambient && (preview || onScreen)),
    ) {
        Box(Modifier.graphicsLayer {
            val t = intro.value
            alpha = (t * 1.6f).coerceAtMost(1f)
            val k = .93f + .07f * t; scaleX = k; scaleY = k
            translationY = (1f - t) * 10.dp.toPx()
        }) {
            when (cell.kind) {
                HomeKind.Media -> MusicWidget(cell, ink, s, preview)
                HomeKind.Battery -> BatteryWidget(cell, ink)
                HomeKind.Calendar -> DateWidget(cell, ink)
                HomeKind.Search -> SearchWidget(cell, ink)
                HomeKind.Agenda -> AgendaWidget(cell, ink)
                HomeKind.Timer -> TimerWidget(cell, ink)
                HomeKind.Note -> NoteWidget(cell, ink)
                HomeKind.WorldClock -> WorldClockWidget(cell, ink, s)
                HomeKind.Countdown -> CountdownWidget(cell, ink)
                HomeKind.Actions -> ActionsWidget(cell, ink)
                HomeKind.Glance -> GlanceWidget(cell, ink, s)
                HomeKind.Storage -> StorageWidget(cell, ink)
                HomeKind.Photo -> PhotoWidget(cell, ink)
                HomeKind.ScreenTime -> ScreenTimeWidget(cell, ink)
                HomeKind.Games -> GamesWidget(cell, ink)
                else -> Unit
            }
        }
    }
}

/** The colours of [cell] in the current theme and its own paint. */
@Composable
internal fun rememberWidgetColors(cell: HomeCell, ink: Color): WidgetColors {
    val scheme = MaterialTheme.colorScheme
    val paint = LocalWidgetPaint.current
    val base = LocalWidgetBaseLook.current
    val glow = LocalGlowStrength.current
    return remember(cell.look, cell.opts["accent"], cell.opts["alpha"], cell.style, cell.kind, ink, scheme, paint, base, glow) {
        widgetColors(cell, ink, scheme, paint, base).let { c -> c.glow?.let { g -> c.copy(glow = g.copy(alpha = g.alpha * glow)) } ?: c }
    }
}

/** A value that loops 0 to 1 every [ms] while widgets may animate, as State read only in draw blocks; null when still. */
@Composable
internal fun rememberLoop(ms: Int, running: Boolean = true): State<Float>? {
    // Not on a page off to the side, behind the app pages or with the screen off: nobody sees it move there.
    if (!LocalWidgetAmbient.current || !running || !rememberOnScreen()) return null
    return rememberInfiniteTransition(label = "loop").animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = LinearEasing), RepeatMode.Restart), label = "t")
}

// ---------------------------------------------------------------- Music

/**
 * What's playing. Each poll brings a new controller for the same session, so it's left out of equality: otherwise every
 * poll counted as a change and recomposed the widget every second or two for as long as music was on.
 */
private class NowPlaying(
    val controller: MediaController, val pkg: String, val title: String, val artist: String, val playing: Boolean, val art: ImageBitmap?,
    /** Where the track was, ms, at [at] (elapsed realtime), moving at [speed]; [duration] 0 when unknown. */
    val position: Long = 0, val at: Long = 0, val speed: Float = 1f, val duration: Long = 0,
) {
    /** How far through the track it is now, 0 to 1. */
    fun progress(): Float = if (duration <= 0) 0f else ((position + if (playing) ((android.os.SystemClock.elapsedRealtime() - at) * speed).toLong() else 0L).toFloat() / duration).coerceIn(0f, 1f)
    // The position counts only when the app reports a new one (a seek, play or pause), not every poll.
    override fun equals(other: Any?) = other is NowPlaying && pkg == other.pkg && title == other.title && artist == other.artist && playing == other.playing && art === other.art && at == other.at && duration == other.duration
    override fun hashCode() = listOf(pkg, title, artist, playing).hashCode()
}
private data class MusicState(val access: Boolean, val now: NowPlaying?)

private fun hasAccess(context: Context) = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

/**
 * What's playing, refreshed every second or two while the home screen is visible, and straight away when
 * [refresh] changes. The session lookups are binder calls, so they run off the main thread, and polling
 * waits while the home screen is in the background instead of running all day behind other apps.
 */
@Composable
private fun rememberMusic(refresh: Int): MusicState {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val initial = remember { MusicState(hasAccess(context), null) }
    val state by produceState(initial, refresh, lifecycle) {
        if (refresh > 0) delay(350)
        var lastKey: String? = null
        var lastArt: ImageBitmap? = null
        while (true) {
            lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.STARTED) }
            val access = hasAccess(context)
            val now = if (!access) null else withContext(Dispatchers.Default) { runCatching {
                val sessions = context.getSystemService(MediaSessionManager::class.java).getActiveSessions(ComponentName(context, DotsService::class.java))
                val active = setOf(PlaybackState.STATE_PLAYING, PlaybackState.STATE_BUFFERING, PlaybackState.STATE_CONNECTING)
                // Only real media counts: something playing, or a paused session that still knows its track.
                // Apps that hold an empty session (assistants, readers) would otherwise show up as music.
                fun titled(c: MediaController) = !c.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank()
                val c = sessions.firstOrNull { it.playbackState?.state in active && titled(it) }
                    ?: sessions.firstOrNull { it.playbackState?.state in active }
                    ?: sessions.firstOrNull { titled(it) && it.playbackState?.state == PlaybackState.STATE_PAUSED }
                c?.let {
                    val md = it.metadata
                    val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: ""
                    val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                        ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
                    val key = it.packageName + title + artist
                    if (key != lastKey) {
                        lastKey = key
                        lastArt = (md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON))?.let { b -> fitted(b).asImageBitmap() }
                    }
                    val ps = it.playbackState
                    NowPlaying(
                        it, it.packageName, title, artist, ps?.state in active, lastArt,
                        position = ps?.position ?: 0, at = ps?.lastPositionUpdateTime ?: 0, speed = ps?.playbackSpeed?.takeIf { s -> s > 0f } ?: 1f,
                        duration = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0,
                    )
                }
            }.getOrNull() }
            value = MusicState(access, now)
            delay(if (now?.playing == true) 1000 else 2000)
        }
    }
    return state
}

private fun fitted(b: Bitmap): Bitmap {
    val side = maxOf(b.width, b.height)
    if (side <= 512) return b.copy(Bitmap.Config.ARGB_8888, false) ?: b
    val f = 512f / side
    return b.copy(Bitmap.Config.ARGB_8888, false).scale((b.width * f).toInt().coerceAtLeast(1), (b.height * f).toInt().coerceAtLeast(1))
}

/** Starting music when nothing is playing yet. */
object MusicControl {
    private const val BROWSER = "android.media.browse.MediaBrowserService"

    /** Apps that can be asked to play: they publish a media browser or accept media buttons. */
    fun musicApps(context: Context): List<String> {
        val pm = context.packageManager
        val found = pm.queryIntentServices(Intent(BROWSER), 0).map { it.serviceInfo.packageName } +
            pm.queryBroadcastReceivers(Intent(Intent.ACTION_MEDIA_BUTTON), 0).map { it.activityInfo.packageName }
        return found.distinct().filter { it != context.packageName && pm.getLaunchIntentForPackage(it) != null }
            .sortedBy { label(context, it).lowercase() }
    }

    fun label(context: Context, pkg: String): String =
        runCatching { context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)

    fun open(context: Context, pkg: String) {
        context.packageManager.getLaunchIntentForPackage(pkg)?.let { SystemActions.start(context, it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /**
     * Resumes the app's most recent music, the way the system's media controls do after a restart: connect
     * to its media browser asking for recent media and press play. Apps without one get a play button press.
     */
    fun resume(context: Context, pkg: String) {
        val pm = context.packageManager
        val service = pm.queryIntentServices(Intent(BROWSER).setPackage(pkg), 0).firstOrNull()?.serviceInfo
        if (service == null) { mediaButton(context, pkg); return }
        val main = Handler(Looper.getMainLooper())
        var settled = false
        var browser: MediaBrowser? = null
        browser = MediaBrowser(
            context, ComponentName(pkg, service.name),
            object : MediaBrowser.ConnectionCallback() {
                override fun onConnected() {
                    if (settled) return
                    settled = true
                    val b = browser ?: return
                    runCatching { MediaController(context, b.sessionToken).transportControls.play() }.onFailure { mediaButton(context, pkg) }
                    main.postDelayed({ runCatching { b.disconnect() } }, 5000)
                }
                override fun onConnectionFailed() { if (!settled) { settled = true; mediaButton(context, pkg) } }
            },
            Bundle().apply { putBoolean(MediaBrowserService.BrowserRoot.EXTRA_RECENT, true) },
        )
        runCatching { browser.connect() }.onFailure { settled = true; mediaButton(context, pkg) }
        main.postDelayed({ if (!settled) { settled = true; runCatching { browser.disconnect() }; mediaButton(context, pkg) } }, 2500)
    }

    private fun mediaButton(context: Context, pkg: String) {
        val receiver = context.packageManager.queryBroadcastReceivers(Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(pkg), 0).firstOrNull()?.activityInfo
        if (receiver == null) { open(context, pkg); return }
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            runCatching {
                context.sendBroadcast(
                    Intent(Intent.ACTION_MEDIA_BUTTON).setComponent(ComponentName(pkg, receiver.name))
                        .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(action, KeyEvent.KEYCODE_MEDIA_PLAY)),
                )
            }
        }
    }
}

private fun openAccess(context: Context) {
    SystemActions.start(
        context,
        Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            .putExtra("android.provider.extra.NOTIFICATION_LISTENER_COMPONENT_NAME", ComponentName(context, DotsService::class.java).flattenToString())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

private class MusicUi(val title: String, val subtitle: String, val playing: Boolean, val art: ImageBitmap?, val hasTrack: Boolean, val progress: (() -> Float)? = null)
private class MusicActions(val playPause: () -> Unit, val next: () -> Unit, val previous: () -> Unit, val open: () -> Unit)

@Composable
fun MusicWidget(cell: HomeCell, ink: Color, s: Settings, preview: Boolean = false, dock: Boolean = false) {
    val context = LocalContext.current
    val app = context.applicationContext as ZpicApp
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    val music = rememberMusic(refresh)
    val latest by rememberUpdatedState(music)
    var picking by remember { mutableStateOf(false) }
    val liveShown = androidx.compose.runtime.rememberUpdatedState(rememberOnScreen())
    val fixed = s.musicApp
    val now = music.now
    val fixedLabel = remember(fixed) { fixed?.let { MusicControl.label(context, it) } }

    fun start(pkg: String) {
        MusicControl.resume(context, pkg)
        refresh++
        // Some apps won't start from the background. If nothing is playing a moment later, open the app instead.
        // Not if home has been left meanwhile: the music app jumped in front of whatever was opened.
        scope.launch { delay(4000); if (latest.now?.playing != true && liveShown.value) MusicControl.open(context, pkg) }
    }

    // Looked up once per playing app, not on every refresh: it's a package manager call.
    val playerLabel = remember(now?.pkg) { now?.pkg?.let { MusicControl.label(context, it) } }
    val ui = MusicUi(
        title = now?.title?.ifBlank { null } ?: when { now != null -> playerLabel.orEmpty(); !music.access -> "Music"; else -> "Nothing playing" },
        subtitle = when {
            now != null -> now.artist.ifBlank { playerLabel.orEmpty() }
            !music.access -> "Tap to allow access"
            fixedLabel != null -> "Play $fixedLabel"
            else -> "Tap play to choose an app"
        },
        playing = now?.playing == true, art = now?.art, hasTrack = now != null,
        progress = now?.takeIf { it.duration > 0 }?.let { n -> { n.progress() } },
    )
    val actions = MusicActions(
        playPause = {
            when {
                !music.access -> openAccess(context)
                now != null -> { now.controller.transportControls.run { if (now.playing) pause() else play() }; refresh++ }
                fixed != null -> start(fixed)
                else -> picking = true
            }
        },
        next = { now?.controller?.transportControls?.skipToNext(); refresh++ },
        previous = { now?.controller?.transportControls?.skipToPrevious(); refresh++ },
        open = {
            val pkg = now?.pkg ?: fixed
            when { !music.access -> openAccess(context); pkg != null -> MusicControl.open(context, pkg); else -> picking = true }
        },
    )
    val colors = rememberWidgetColors(cell, ink)
    // In the dock it's there only while there's music, as a slim bar.
    if (dock) { if (now != null) Box(Modifier.fillMaxWidth().height(60.dp)) { BarPlayer(cell, ui, actions, colors) }; return }
    when (cell.musicStyle()) {
        MusicStyle.Disc -> DiscPlayer(cell, ui, actions, colors)
        MusicStyle.Card -> CardPlayer(cell, ui, actions, colors)
        MusicStyle.Bar -> BarPlayer(cell, ui, actions, colors)
        MusicStyle.Minimal -> MinimalPlayer(cell, ui, actions, colors)
    }
    if (picking && !preview) MusicAppPicker(fixed, s, { picking = false }) { pkg ->
        picking = false
        app.settings.update { it.copy(musicApp = pkg) }
        start(pkg)
    }
}

/**
 * The play button. It's the obvious thing to press, so it's solid in the accent; playing, it morphs from a circle to a
 * rounded square, the way Material 3 Expressive's buttons change shape with their state.
 */
@Composable
private fun PlayButton(ui: MusicUi, actions: MusicActions, colors: WidgetColors, size: Dp, fill: Color = colors.accent, ink: Color = colors.onAccent) {
    val motion = LocalMotion.current
    val corner = animateFloatAsState(if (ui.playing) .3f else .5f, motion.settle(), label = "shape")
    Box(
        Modifier.size(size).graphicsLayer {
            shape = RoundedCornerShape(percent = (corner.value * 100).roundToInt())
            clip = true
        }.background(fill).widgetTap(actions.playPause),
        Alignment.Center,
    ) {
        AnimatedContent(
            ui.playing,
            transitionSpec = { (fadeIn(tween(200)) + scaleIn(motion.settle(), .5f)) togetherWith (fadeOut(tween(120)) + scaleOut(tween(120), .5f)) },
            label = "play",
        ) { playing ->
            Icon(if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, if (playing) "Pause" else "Play", Modifier.size(size * .54f), tint = ink)
        }
    }
}

/**
 * Whether previous and next fit beside play in [width], with [besides] taken by what shares the row (the titles
 * need about 90 dp to read): all three are about three play buttons wide. Fixed widths of 240 dp and more left a
 * medium widget with play alone.
 */
private fun skipsFit(width: Dp, size: Dp, besides: Dp = 0.dp) = width - besides >= size * 2.9f

/** Previous, play or pause, next. Skips only where there's room and a track to skip. */
@Composable
private fun Controls(ui: MusicUi, actions: MusicActions, colors: WidgetColors, size: Dp, skips: Boolean, modifier: Modifier = Modifier, content: Color = colors.content, fill: Color = colors.accent, ink: Color = colors.onAccent) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(size * .14f)) {
        if (ui.hasTrack && skips) Icon(Icons.Outlined.SkipPrevious, "Previous", Modifier.size(size * .78f).clip(CircleShape).widgetTap(actions.previous).padding(size * .12f), tint = content)
        PlayButton(ui, actions, colors, size, fill, ink)
        if (ui.hasTrack && skips) Icon(Icons.Outlined.SkipNext, "Next", Modifier.size(size * .78f).clip(CircleShape).widgetTap(actions.next).padding(size * .12f), tint = content)
    }
}

@Composable
private fun Titles(ui: MusicUi, title: Color, sub: Color, ws: WidgetSize, modifier: Modifier = Modifier, center: Boolean = false, k: Float = 1f, bars: Boolean = false, accent: Color = title) {
    // A new track slides up into place; a title too long for its space scrolls gently instead of being cut off.
    AnimatedContent(
        ui.title to ui.subtitle, modifier,
        transitionSpec = { (slideInVertically(tween(380, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(380))) togetherWith (slideOutVertically(tween(220)) { -it / 2 } + fadeOut(tween(200))) },
        contentAlignment = if (center) Alignment.TopCenter else Alignment.TopStart,
        label = "track",
    ) { (t, sub2) ->
        val big = ws.text(.105f * k, 13f, 22f)
        Column(horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (bars && ui.playing) { Equalizer(accent, Modifier.size(big.value.dp * .8f, big.value.dp * .7f)); Spacer(Modifier.width(6.dp)) }
                Text(t, Modifier.basicMarquee(iterations = 3, repeatDelayMillis = 2400), color = title, fontSize = big, lineHeight = big * 1.2f, fontWeight = FontWeight.SemiBold, letterSpacing = (-.15).sp, maxLines = 1, textAlign = if (center) TextAlign.Center else TextAlign.Start)
            }
            Text(sub2, color = sub, fontSize = big * .8f, lineHeight = big, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = if (center) TextAlign.Center else TextAlign.Start)
        }
    }
}

/**
 * Where the track is, as Material 3 Expressive's wavy line: wavy while the music plays and flat when it pauses. The
 * wave is a still shape: it never travels, since nothing in Zpic moves like water.
 */
@Composable
private fun Track(ui: MusicUi, colors: WidgetColors, modifier: Modifier = Modifier, color: Color = colors.accent, track: Color = colors.track) {
    val source = ui.progress ?: return
    val waving = ui.playing && LocalWidgetAmbient.current
    val amplitude by animateFloatAsState(if (waving) 1f else 0f, LocalMotion.current.effects(), label = "wave")
    val density = LocalDensity.current
    // A playing track moves on its own: read in draw, this ticks the line along twice a second even when it isn't waving.
    // Only while home is on screen: covered by the app pages or behind an app, nobody sees the bar move.
    val seen = rememberOnScreen()
    val tick = produceState(0, ui.playing, seen) { if (ui.playing && seen) while (true) { delay(500); value++ } }
    androidx.compose.material3.LinearWavyProgressIndicator(
        progress = { tick.value; source() }, modifier = modifier.fillMaxWidth().height(14.dp), color = color, trackColor = track,
        stroke = with(density) { Stroke(3.dp.toPx(), cap = StrokeCap.Round) }, trackStroke = with(density) { Stroke(3.dp.toPx(), cap = StrokeCap.Round) },
        amplitude = { amplitude }, waveSpeed = 0.dp,
    )
}

/** Four bars that rise and fall while music plays: drawn, so they cost a redraw and nothing else. Still when motion is off. */
@Composable
private fun Equalizer(color: Color, modifier: Modifier) {
    val t = rememberLoop(1400)
    Canvas(modifier) {
        val n = 4; val gap = size.width * .12f
        val w = (size.width - gap * (n - 1)) / n
        for (i in 0 until n) {
            val phase = (t?.value ?: .25f) * 2f * PI.toFloat() + i * 1.7f
            val h = size.height * (.3f + .7f * ((sin(phase) + 1f) / 2f) * (if (i % 2 == 0) 1f else .8f))
            drawRoundRect(color, Offset(i * (w + gap), size.height - h), Size(w, h), CornerRadius(w / 2))
        }
    }
}

/** The album art in a shape, or a note in the accent when there's none. */
@Composable
private fun Art(ui: MusicUi, colors: WidgetColors, modifier: Modifier, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(28)) {
    Box(modifier.clip(shape).background(colors.soft), Alignment.Center) {
        if (ui.art != null) Image(ui.art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Outlined.MusicNote, null, Modifier.fillMaxSize(.46f), tint = colors.accent)
    }
}

/** A record that spins up as music starts and coasts to a stop when it pauses, its light fixed while it turns. */
@Composable
private fun Disc(ui: MusicUi, colors: WidgetColors, onClick: () -> Unit, modifier: Modifier) {
    val turn = remember { mutableFloatStateOf(0f) }
    val speed = remember { Animatable(0f) }
    // Turning only where it can be seen: not on a page off to the side, under the app pages or behind an app.
    val ambient = LocalWidgetAmbient.current && rememberOnScreen()
    LaunchedEffect(ui.playing, ambient) {
        val playing = ui.playing && ambient
        launch { speed.animateTo(if (playing) 1f else 0f, tween(if (playing) 700 else 1600, easing = FastOutSlowInEasing)) }
        // Frames only while the record is actually turning: playing, or still coasting after a pause.
        var last = 0L
        while (playing || speed.value > 0f) withFrameMillis { t ->
            if (last != 0L) turn.floatValue = (turn.floatValue + (t - last) * speed.value * 360f / 9000f) % 360f
            last = t
        }
    }
    val vinyl = lerp(colors.content, Color.Black, .82f)
    val groove = colors.accent
    Box(modifier.aspectRatio(1f).clip(CircleShape).widgetTap(onClick), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            drawCircle(Brush.radialGradient(listOf(lerp(vinyl, groove, .12f), vinyl), center, r), r)
            var g = .5f
            while (g < .97f) { drawCircle(groove.copy(alpha = .07f), r * g, style = Stroke(.8.dp.toPx())); g += .05f }
            // The light: two soft wedges across from each other, fixed while the record turns under them. Drawn as
            // wedges rather than a sweep gradient, whose seam showed as a thin white line.
            for ((start, a) in listOf(-60f to .1f, 120f to .07f)) for (k in 0..3) {
                drawArc(Color.White.copy(alpha = a * (1f - k * .25f)), start + k * 6f, 36f - k * 12f, true, Offset(center.x - r, center.y - r), Size(r * 2, r * 2))
            }
        }
        Box(Modifier.fillMaxSize(.42f).graphicsLayer { rotationZ = turn.floatValue }.clip(CircleShape).background(colors.accent), Alignment.Center) {
            if (ui.art != null) Image(ui.art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else {
                Icon(Icons.Outlined.MusicNote, null, Modifier.fillMaxSize(.5f), tint = colors.onAccent)
                Box(Modifier.align(Alignment.TopCenter).padding(top = 5.dp).size(4.dp).clip(CircleShape).background(colors.onAccent.copy(alpha = .8f)))
            }
        }
        Box(Modifier.fillMaxSize(.06f).clip(CircleShape).background(vinyl))
    }
}

@Composable
private fun DiscPlayer(cell: HomeCell, ui: MusicUi, actions: MusicActions, colors: WidgetColors) {
    WidgetFrame(cell, colors) { ws ->
        val mw = ws.width; val mh = ws.height
        when {
            // Icon-sized: the record is the button.
            ws.tiny -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Disc(ui, colors, actions.playPause, Modifier.size(ws.min))
            }
            ws.slim -> Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Disc(ui, colors, actions.open, Modifier.fillMaxHeight())
                Titles(ui, colors.content, colors.muted, ws, Modifier.weight(1f).padding(horizontal = 12.dp), k = 1.3f, bars = true, accent = colors.accent)
                Controls(ui, actions, colors, mh * .72f, skips = skipsFit(mw, mh * .72f, mh + 102.dp))
            }
            ws.wide || (ws.narrow.not() && mw > mh) -> Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Disc(ui, colors, actions.open, Modifier.size(min(mh, mw * .45f)))
                Spacer(Modifier.width(min(18.dp, mw * .05f)))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Titles(ui, colors.content, colors.muted, ws, bars = true, accent = colors.accent)
                    if (mh > 120.dp) Track(ui, colors)
                    Controls(ui, actions, colors, min(48.dp, mh * .34f), skips = skipsFit(mw - min(mh, mw * .45f) - min(18.dp, mw * .05f), min(48.dp, mh * .34f)))
                }
            }
            else -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
                // The controls and titles keep their room; the record takes the rest, and steps aside when that's too
                // little to read as a record.
                val controls = min(48.dp, (mh * .22f).coerceAtLeast(32.dp))
                val titles = if (mh > 150.dp) ws.text(.105f, 13f, 22f).value.dp * 2.6f else 0.dp
                val disc = min(mw, mh - titles - controls - 16.dp)
                if (disc >= 40.dp) Disc(ui, colors, actions.open, Modifier.size(disc))
                if (titles > 0.dp) Titles(ui, colors.content, colors.muted, ws, center = true)
                if (mh > 220.dp) Track(ui, colors, Modifier.padding(horizontal = 8.dp))
                Controls(ui, actions, colors, controls, skips = skipsFit(mw, controls))
            }
        }
    }
}

@Composable
private fun CardPlayer(cell: HomeCell, ui: MusicUi, actions: MusicActions, colors: WidgetColors) {
    // The art is the card; over it, text is white on a shade whatever the theme. Without art, the card's own colours.
    WidgetFrame(cell, colors, padding = 0f, onClick = actions.open) { ws ->
        val over = ui.art != null
        val title = if (over) Color.White else colors.content
        val sub = if (over) Color.White.copy(alpha = .8f) else colors.muted
        Box(Modifier.fillMaxSize()) {
            if (ui.art != null) {
                Image(ui.art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, .45f to Color.Black.copy(alpha = .08f), 1f to Color.Black.copy(alpha = .7f))))
            } else Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(lerp(colors.surface, colors.accent, .35f), colors.surface))), Alignment.Center) {
                Icon(Icons.Outlined.MusicNote, null, Modifier.fillMaxSize(.36f).graphicsLayer { alpha = .22f }, tint = colors.accent)
            }
            val pad = min(16.dp, ws.min * .1f)
            if (ws.tiny) Box(Modifier.fillMaxSize(), Alignment.Center) { PlayButton(ui, actions, colors, ws.min * .5f) }
            else if (ws.narrow && !ws.slim) Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(pad), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PlayButton(ui, actions, colors, min(44.dp, ws.width * .4f))
                if (ws.height > 140.dp) Titles(ui, title, sub, ws)
            }
            else Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(pad), verticalAlignment = Alignment.CenterVertically) {
                Titles(ui, title, sub, ws, Modifier.weight(1f).padding(end = 12.dp), k = if (ws.slim) 1.25f else 1f, bars = true, accent = if (over) Color.White else colors.accent)
                Controls(ui, actions, colors, if (ws.slim) ws.height * .7f else min(46.dp, ws.height * .3f), skips = skipsFit(ws.width, if (ws.slim) ws.height * .7f else min(46.dp, ws.height * .3f), 102.dp), content = title)
            }
        }
    }
}

@Composable
private fun BarPlayer(cell: HomeCell, ui: MusicUi, actions: MusicActions, colors: WidgetColors) {
    WidgetFrame(cell, colors, padding = .12f, maxPadding = 12.dp) { ws ->
        if (ws.tiny) { Box(Modifier.fillMaxSize(), Alignment.Center) { PlayButton(ui, actions, colors, ws.min * .8f) }; return@WidgetFrame }
        if (ws.narrow && ws.height > ws.width) {
            // A column: art on top, then the button.
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
                Art(ui, colors, Modifier.size(ws.width * .8f).widgetTap(actions.open))
                PlayButton(ui, actions, colors, min(ws.width * .6f, 48.dp))
            }
            return@WidgetFrame
        }
        val h = min(ws.height, 96.dp)
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Art(ui, colors, Modifier.size(h).widgetTap(actions.open))
            Titles(ui, colors.content, colors.muted, ws, Modifier.weight(1f).padding(horizontal = 12.dp), k = if (ws.slim) 1.3f else 1f, bars = true, accent = colors.accent)
            Controls(ui, actions, colors, min(h * .72f, 52.dp), skips = skipsFit(ws.width, min(h * .72f, 52.dp), 102.dp))
        }
    }
}

@Composable
private fun MinimalPlayer(cell: HomeCell, ui: MusicUi, actions: MusicActions, colors: WidgetColors) {
    WidgetFrame(cell, colors, padding = .1f, maxPadding = 12.dp) { ws ->
        val tall = ws.height > 90.dp && !ws.wide
        if (tall) Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Titles(ui, colors.content, colors.muted, ws, Modifier.fillMaxWidth().widgetTap(actions.open), k = 1.2f, bars = true, accent = colors.accent)
            Controls(ui, actions, colors, min(48.dp, ws.height * .3f), skips = skipsFit(ws.width, min(48.dp, ws.height * .3f)), fill = colors.content, ink = colors.surface.takeIf { it.alpha > .5f } ?: if (colors.content.red + colors.content.green > 1f) Color.Black else Color.White)
        } else Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Controls(ui, actions, colors, min(ws.height * .8f, 44.dp), skips = skipsFit(ws.width, min(ws.height * .8f, 44.dp), 140.dp), fill = Color.Transparent, ink = colors.content)
            if (!ws.tiny) Text(
                if (ui.hasTrack) "${ui.title}  ·  ${ui.subtitle}" else ui.subtitle,
                Modifier.weight(1f).padding(start = 6.dp).widgetTap(actions.open).basicMarquee(iterations = 2, repeatDelayMillis = 3000),
                color = colors.content, fontSize = ws.textByHeight(.32f, 12f, 18f), maxLines = 1,
            )
        }
    }
}

/** Picks the app music plays with: the installed apps that play music, less those kept out of lists (hidden, a focus mode). */
@Composable
internal fun MusicAppPicker(current: String?, s: Settings, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val context = LocalContext.current
    val kept = remember(s.hidden, s.modes, s.manualMode) { com.zpic.launcher.data.hiddenPackages(s, com.zpic.launcher.data.AppVisibility.now(s)) }
    // Two searches of every installed app and a name for each: read in the background, so the tap that opens this
    // doesn't stall. Null while it loads.
    val apps by produceState<List<PickItem>?>(null, kept) {
        value = withContext(Dispatchers.IO) { MusicControl.musicApps(context).filter { it !in kept }.map { PickItem(it, MusicControl.label(context, it), packageIcon = it) } }
    }
    SearchPickerSheet(
        "Play music with", apps, onDismiss, selected = setOfNotNull(current), empty = "No music apps found. Install one, then try again.", placeholder = "Search apps",
    ) { onPick(it.key) }
}

// ---------------------------------------------------------------- Battery

@Composable
internal fun rememberBattery(): Pair<Int, Boolean> {
    val context = LocalContext.current
    var state by remember { mutableStateOf(-1 to false) }
    DisposableEffect(Unit) {
        fun read(i: Intent?) {
            i ?: return
            val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1); val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            state = (if (level >= 0 && scale > 0) level * 100 / scale else -1) to (status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL ||
                // Plugged in and held (many phones stop at 80% to spare the battery) counts as charging too.
                i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0)
        }
        val receiver = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) = read(i) }
        read(ContextCompat.registerReceiver(context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED))
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return state
}

@Composable
fun BatteryWidget(cell: HomeCell, ink: Color) {
    val context = LocalContext.current
    val (level, charging) = rememberBattery()
    val colors = rememberWidgetColors(cell, ink)
    val low = level in 0..15 && !charging
    // The first level read is taken as it is; later changes glide.
    val fill = remember { Animatable(-1f) }
    LaunchedEffect(level) {
        val to = level.coerceAtLeast(0) / 100f
        if (fill.value < 0f || level < 0) fill.snapTo(to) else fill.animateTo(to, tween(900, easing = FastOutSlowInEasing))
    }
    val bar by animateColorAsState(if (low) colors.alert else colors.accent, tween(600), label = "low")
    val intro = LocalWidgetIntro.current
    // The number climbs with the entrance's sweep; read here only while the entrance runs.
    val shown = (level * FastOutSlowInEasing.transform(intro().coerceIn(0f, 1f))).roundToInt()
    val pct = if (level < 0) "–" else "$shown%"
    // The charging motion plays for a few seconds when charging starts or home comes into view, then rests, wavy but
    // still. Left running for as long as the phone charged, home drew 28 frames a second all night on the charger.
    val onScreen = rememberOnScreen()
    val moving = rememberBriefly(charging && onScreen, 6_000)
    val wave = rememberLoop(2400, running = moving)
    fun swept() = fill.value.coerceAtLeast(0f) * FastOutSlowInEasing.transform(intro().coerceIn(0f, 1f))
    val openBattery = { SystemActions.start(context, Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) ; Unit }
    WidgetFrame(cell, colors, onClick = openBattery) { ws ->
        val label = if (charging) "Charging" else "Battery"
        when (cell.batteryStyle()) {
            BatteryStyle.Ring -> {
                // Wide: the ring at the start, the number and the word beside it.
                if (ws.wide && !ws.tiny) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    // The ring takes at most a little under half the width, so "100%" and "Charging" always have room
                    // beside it; sized by height alone they ran out of it and were cut to "10" and "Char".
                    val ring = min(ws.height, ws.width * .45f)
                    Ring(swept = ::swept, color = bar, track = colors.track, wave = wave, charging = charging, modifier = Modifier.size(ring)) {
                        if (charging) Icon(Icons.Outlined.Bolt, "Charging", Modifier.fillMaxSize(.42f), tint = colors.content)
                    }
                    val room = (ws.width - ring - 14.dp).value.coerceAtLeast(24f)
                    Column(Modifier.padding(start = 14.dp).weight(1f)) {
                        Text(percent(pct), color = colors.content, fontSize = minOf(ws.textByHeight(.36f, 14f, 44f).value, room / 2.6f).sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.5).sp, maxLines = 1, softWrap = false)
                        Text(label, color = colors.muted, fontSize = minOf(ws.textByHeight(.17f, 11f, 16f).value, room / 5f).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Ring(swept = ::swept, color = bar, track = colors.track, wave = wave, charging = charging, modifier = Modifier.size(ws.min)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (charging && !ws.tiny) Icon(Icons.Outlined.Bolt, "Charging", Modifier.size(ws.min * .14f), tint = colors.content)
                            Text(percent(pct), color = colors.content, fontSize = ws.text(.24f, 11f), fontWeight = FontWeight.SemiBold, letterSpacing = (-.5).sp, maxLines = 1)
                        }
                    }
                }
            }
            BatteryStyle.Liquid -> LiquidBattery(::swept, pct, label, charging, bar, colors, wave, ws)
            BatteryStyle.Bar -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(if (ws.slim) 6.dp else 12.dp, Alignment.CenterVertically)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!ws.narrow) Text(label, Modifier.weight(1f), color = colors.muted, fontSize = ws.textByHeight(.16f, 11f, 15f), fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    else Spacer(Modifier.weight(1f))
                    if (charging) Icon(Icons.Outlined.Bolt, null, Modifier.size(18.dp), tint = colors.content)
                    Text(percent(pct), color = colors.content, fontSize = ws.textByHeight(if (ws.slim) .28f else .2f, 13f, 30f), fontWeight = FontWeight.SemiBold, letterSpacing = (-.3).sp, maxLines = 1)
                }
                // Drawn rather than laid out, so the fill can move every frame without re-measuring anything.
                Canvas(Modifier.fillMaxWidth().height(min(14.dp, ws.height * .18f).coerceAtLeast(6.dp))) {
                    val r = CornerRadius(size.height / 2)
                    drawRoundRect(colors.track, cornerRadius = r)
                    val w = (size.width * swept()).coerceAtLeast(if (swept() > 0f) size.height else 0f)
                    drawRoundRect(bar, size = Size(w, size.height), cornerRadius = r)
                    // While charging, a light runs along the filled part.
                    wave?.let { t ->
                        val x = w * t.value
                        drawRoundRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = .45f), Color.Transparent), x - size.height * 3, x + size.height * 3), size = Size(w, size.height), cornerRadius = r)
                    }
                }
            }
            BatteryStyle.Number -> FitBox(Modifier.fillMaxSize(), maxScale = 6f, alignX = .5f) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(percent(pct, colors.accent), color = if (low) bar else colors.content, fontSize = 46.sp, lineHeight = 50.sp, fontWeight = FontWeight.Light, letterSpacing = (-1.5).sp, maxLines = 1, softWrap = false)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (charging) Icon(Icons.Outlined.Bolt, null, Modifier.size(15.dp), tint = colors.accent)
                        Text(label, color = colors.muted, fontSize = 13.sp, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

/** True for [ms] each time [on] becomes true, then false: for motion that plays once and rests. */
@Composable
internal fun rememberBriefly(on: Boolean, ms: Long): Boolean {
    val state = androidx.compose.runtime.produceState(false, on) {
        value = on
        if (on) { delay(ms); value = false }
    }
    return state.value
}

/** The level round a ring, filling from twelve o'clock; while charging a bright crest travels round the fill. */
@Composable
private fun Ring(swept: () -> Float, color: Color, track: Color, wave: State<Float>?, charging: Boolean, modifier: Modifier, center: @Composable () -> Unit) {
    // Material 3 Expressive's wavy ring: it ripples while charging, the way Android's own controls show something in
    // progress, and lies smooth otherwise.
    BoxWithConstraints(modifier, Alignment.Center) {
        WavyRing(swept, color, track, active = charging, side = min(maxWidth, maxHeight), still = wave == null)
        center()
    }
}

/** Material 3 Expressive's wavy progress ring, sized to [side]: wavy while [active], smooth when not. The wave never travels. */
@Composable
internal fun WavyRing(progress: () -> Float, color: Color, track: Color, active: Boolean, side: Dp, still: Boolean = false) {
    val density = LocalDensity.current
    val stroke = with(density) { Stroke((side * .085f).toPx().coerceAtLeast(2.dp.toPx()), cap = StrokeCap.Round) }
    val amplitude by animateFloatAsState(if (active) 1f else 0f, LocalMotion.current.effects(), label = "wave")
    androidx.compose.material3.CircularWavyProgressIndicator(
        progress = progress, modifier = Modifier.size(side).padding(side * .02f), color = color, trackColor = track,
        stroke = stroke, trackStroke = stroke, gapSize = side * .04f, amplitude = { amplitude },
        // A still wave: a travelling one is water-like motion, which Zpic has none of, and it kept home drawing frames.
        wavelength = (side * .22f).coerceIn(8.dp, 40.dp), waveSpeed = 0.dp,
    )
}

/**
 * A capsule filled to the battery's level: a flat, calm fill, nothing sloshing about. Stored as "Liquid", the name
 * it had when it held water, so layouts that use it keep it.
 */
@Composable
private fun LiquidBattery(swept: () -> Float, pct: String, label: String, charging: Boolean, bar: Color, colors: WidgetColors, @Suppress("UNUSED_PARAMETER") wave: State<Float>?, ws: WidgetSize) {
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = CornerRadius(minOf(size.width, size.height) * .22f)
            drawRoundRect(colors.track, cornerRadius = r)
            val clip = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, r)) }
            clipPath(clip) {
                val h = size.height
                val top = h * (1f - swept().coerceIn(0f, 1f))
                drawRect(bar, Offset(0f, top), androidx.compose.ui.geometry.Size(size.width, h - top))
            }
        }
        // The text sits over both the liquid and the empty part, so it takes whichever colour suits the middle.
        val ink = if (swept() > .5f) colors.onAccent else colors.content
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(percent(pct), color = ink, fontSize = ws.text(.26f, 12f), fontWeight = FontWeight.SemiBold, letterSpacing = (-.6).sp, maxLines = 1)
            if (!ws.tiny) Row(verticalAlignment = Alignment.CenterVertically) {
                if (charging) Icon(Icons.Outlined.Bolt, if (ws.width < 110.dp) label else null, Modifier.size(14.dp), tint = ink)
                // In a narrow capsule the bolt says it alone; the word would be cut short.
                if (ws.width >= 110.dp || !charging) Text(label, color = ink.copy(alpha = .8f), fontSize = ws.text(.08f, 10f, 15f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// ---------------------------------------------------------------- Date

/** Opens the phone's calendar at today. */
internal fun openCalendar(context: Context, at: Long = System.currentTimeMillis()) {
    val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").also { android.content.ContentUris.appendId(it, at) }.build()
    if (!SystemActions.start(context, Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))) {
        SystemActions.start(context, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Today, kept current: it changes at midnight, so a minute's check is plenty. */
@Composable
internal fun rememberToday(): Calendar = produceState(Calendar.getInstance()) { while (true) { delay(60_000); value = Calendar.getInstance() } }.value

@Composable
fun DateWidget(cell: HomeCell, ink: Color) {
    val context = LocalContext.current
    val colors = rememberWidgetColors(cell, ink)
    val today = rememberToday()
    var asked by remember { mutableIntStateOf(0) }
    // Only the Agenda style shows the next event: the others needn't read the calendar every minute.
    val agenda = cell.dateStyle() == DateStyle.Agenda
    val event by produceState<String?>(null, today.get(Calendar.MINUTE), asked, agenda) { value = if (agenda) withContext(Dispatchers.IO) { nextEvent(context) } else null }
    val ask = rememberPermissionAsk(Manifest.permission.READ_CALENDAR) { asked++ }
    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == android.content.pm.PackageManager.PERMISSION_GRANTED
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val date = today.time
    val style = cell.dateStyle()
    WidgetFrame(cell, colors, padding = if (style == DateStyle.Month) .06f else .09f, maxPadding = if (style == DateStyle.Month) 12.dp else 16.dp, onClick = { openCalendar(context) }) { ws ->
        when (style) {
            DateStyle.Big -> {
                val day = today.get(Calendar.DAY_OF_MONTH)
                val weekday = SimpleDateFormat(if (ws.narrow) "EEE" else "EEEE", locale).format(date)
                val month = SimpleDateFormat(if (ws.narrow) "MMM" else "MMMM yyyy", locale).format(date)
                if (ws.wide) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    DayNumber(day, colors.content, ws.textByHeight(.82f, 18f, 120f))
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(weekday, color = colors.accent, fontSize = ws.textByHeight(.2f, 11f, 22f), fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(month, color = colors.muted, fontSize = ws.textByHeight(.17f, 10f, 18f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = if (ws.tiny) Alignment.CenterHorizontally else Alignment.Start) {
                    Text(weekday.uppercase(locale), color = colors.accent, fontSize = ws.text(.1f, 9f, 16f), fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp, maxLines = 1)
                    DayNumber(day, colors.content, ws.text(if (ws.tiny) .52f else .46f, 16f, 140f))
                    if (!ws.tiny) Text(month, color = colors.muted, fontSize = ws.text(.085f, 10f, 18f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            DateStyle.Agenda -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                Text(SimpleDateFormat(if (ws.narrow) "EEE d" else "EEE, MMM d", locale).format(date), color = colors.content, fontSize = ws.textByHeight(if (ws.slim) .3f else .16f, 13f, 26f), fontWeight = FontWeight.SemiBold, letterSpacing = (-.2).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!ws.tiny) {
                    Spacer(Modifier.height(if (ws.slim) 2.dp else 8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(width = 3.dp, height = if (ws.slim) 14.dp else 30.dp).clip(CircleShape).background(colors.accent))
                        // A new next event cross-fades in rather than jumping.
                        AnimatedContent(when { !granted -> "Tap to show your events"; event != null -> event!!; else -> "Nothing else today" }, transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(250)) }, label = "event") { line ->
                            Text(
                                line, Modifier.padding(start = 10.dp).then(if (!granted) Modifier.widgetTap { ask() } else Modifier),
                                color = colors.muted, fontSize = ws.textByHeight(if (ws.slim) .22f else .12f, 11f, 16f), maxLines = if (ws.slim) 1 else 2, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            DateStyle.Month -> MonthGrid(today, colors, ws)
        }
    }
}

/** A day number that rolls up into place when the day changes. */
@Composable
private fun DayNumber(day: Int, color: Color, size: androidx.compose.ui.unit.TextUnit) {
    AnimatedContent(
        day,
        transitionSpec = { (slideInVertically(tween(520, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(520))) togetherWith (slideOutVertically(tween(360)) { -it } + fadeOut(tween(300))) },
        label = "day",
    ) { d -> Text("$d", color = color, fontWeight = FontWeight.Light, letterSpacing = (-2).sp, maxLines = 1, fontSize = size, lineHeight = size * 1.02f) }
}

@Composable
internal fun MonthGrid(today: Calendar, colors: WidgetColors, ws: WidgetSize) {
    val intro = LocalWidgetIntro.current
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val first = (today.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
    val offset = (first.get(Calendar.DAY_OF_WEEK) - first.firstDayOfWeek + 7) % 7
    val days = today.getActualMaximum(Calendar.DAY_OF_MONTH)
    val rows = (offset + days + 6) / 7
    val day = today.get(Calendar.DAY_OF_MONTH)
    val names = remember(locale, first.firstDayOfWeek) {
        (0 until 7).map { i ->
            val c = Calendar.getInstance().apply { set(Calendar.DAY_OF_WEEK, (first.firstDayOfWeek - 1 + i) % 7 + 1) }
            SimpleDateFormat("EEEEE", locale).format(c.time)
        }
    }
    // Sized so every week fits: the month name, the weekday names and each week take a line of about twice the type.
    val byHeight = (ws.height.value - 4f) / ((rows + 2.2f) * 1.9f)
    val byWidth = ws.width.value / 7f / 1.8f
    val font = minOf(byHeight, byWidth).coerceIn(5f, 18f).sp
    val letters = if (ws.width.value / 7f < font.value * 2.3f) 1 else 2
    // Too small for a month: just today, big, with the month above it.
    if (font.value < 7f) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(SimpleDateFormat("MMM", locale).format(today.time), color = colors.accent, fontSize = ws.text(.18f, 9f), fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text("$day", color = colors.content, fontSize = ws.text(.5f, 14f), fontWeight = FontWeight.Light, maxLines = 1)
        }
        return
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
        Text(SimpleDateFormat("MMMM", locale).format(today.time), Modifier.padding(start = 4.dp), color = colors.accent, fontSize = font * 1.15f, lineHeight = font * 1.4f, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Row(Modifier.fillMaxWidth()) { names.forEach { Text(it.take(letters), Modifier.weight(1f), color = colors.muted, fontSize = font * .9f, lineHeight = font * 1.2f, textAlign = TextAlign.Center, maxLines = 1, softWrap = false) } }
        repeat(rows) { r ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { c ->
                    val n = r * 7 + c - offset + 1
                    Box(Modifier.weight(1f), Alignment.Center) {
                        if (n in 1..days) {
                            val on = n == day
                            // On the entrance the days ripple in from the top left, and today's circle pops last.
                            Box(
                                Modifier.size(font.value.dp * 1.8f).graphicsLayer {
                                    val t = FastOutSlowInEasing.transform(((intro() * 1.5f - (r + c) / 14f) / .5f).coerceIn(0f, 1f))
                                    alpha = t; val k = if (on) .4f + .6f * t else .8f + .2f * t; scaleX = k; scaleY = k
                                }.clip(CircleShape).background(if (on) colors.accent else Color.Transparent),
                                Alignment.Center,
                            ) {
                                // Its own line height: the theme's is set for body text and would push the number out of its circle.
                                Text("$n", color = if (on) colors.onAccent else if (n < day) colors.muted else colors.content, fontSize = font, lineHeight = font * 1.2f, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Glance

/** One thing the glance stack can show, with how much it matters right now (higher first). */
private data class Glimpse(val key: String, val weight: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector, val title: String, val line: String, val art: ImageBitmap? = null, val tap: () -> Unit = {})

/** Each kind of glance in its own Material 3 Expressive shape, so the bubble morphs as what matters changes. */
private fun glanceShape(key: String): androidx.graphics.shapes.RoundedPolygon = when (key) {
    "music" -> androidx.compose.material3.MaterialShapes.Cookie12Sided
    "on" -> androidx.compose.material3.MaterialShapes.Sunny
    "next" -> androidx.compose.material3.MaterialShapes.Cookie9Sided
    "free" -> androidx.compose.material3.MaterialShapes.Flower
    // Nothing on: a calm, smooth stone.
    "clear" -> Pebble
    "battery" -> androidx.compose.material3.MaterialShapes.Pill
    "ask" -> androidx.compose.material3.MaterialShapes.Gem
    else -> androidx.compose.material3.MaterialShapes.Clover4Leaf
}

/** "in 25 min", "in 2 h 10 min", for how long until something starts. */
private fun until(ms: Long): String {
    val m = (ms / 60_000).coerceAtLeast(0)
    return when { m < 1 -> "now"; m < 60 -> "in $m min"; m % 60 == 0L -> "in ${m / 60} h"; else -> "in ${m / 60} h ${m % 60} min" }
}

/**
 * What matters now, in one stack, the way Samsung's Fluid AI concept merges calendar items, free time and media into
 * a single glanceable set of floating cards: what's playing, the event that's on or coming up, the free time before
 * it, the battery when it needs a word, and otherwise a greeting. The most pressing is the big card; the rest follow
 * as small ones, and they flow into new places as things change.
 */
@Composable
fun GlanceWidget(cell: HomeCell, ink: Color, s: Settings) {
    val context = LocalContext.current
    val colors = rememberWidgetColors(cell, ink)
    val today = rememberToday()
    val music = rememberMusic(0)
    val (level, charging) = rememberBattery()
    // Asked from the card itself, and read again the moment it's allowed.
    var asked by remember { mutableIntStateOf(0) }
    val ask = rememberPermissionAsk(Manifest.permission.READ_CALENDAR) { asked++ }
    val granted = remember(asked) { ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == android.content.pm.PackageManager.PERMISSION_GRANTED }
    val events by produceState(emptyList<Event>(), today.get(Calendar.MINUTE), granted) { value = withContext(Dispatchers.IO) { upcomingEvents(context, 1, 8) } }
    val time = remember { android.text.format.DateFormat.getTimeFormat(context) }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val now = today.timeInMillis
    val items = remember(music.now, level, charging, events, today.get(Calendar.MINUTE), granted) {
        buildList {
            music.now?.let { m ->
                add(Glimpse("music", if (m.playing) 90 else 30, Icons.Outlined.MusicNote, m.title.ifBlank { "Music" }, if (m.playing) m.artist.ifBlank { "Playing" } else "Paused · ${m.artist}".trimEnd(' ', '·'), m.art) {
                    m.controller.transportControls.run { if (m.playing) pause() else play() }
                })
            }
            val timed = events.filter { !it.allDay }
            val on = timed.firstOrNull { it.begin <= now && it.end > now }
            val next = timed.firstOrNull { it.begin > now }
            on?.let { add(Glimpse("on", 95, Icons.Outlined.Event, it.title, "Now, until ${time.format(java.util.Date(it.end))}") { openCalendar(context, it.begin) }) }
            next?.let { e ->
                val soon = e.begin - now < 3 * 3_600_000L
                add(Glimpse("next", if (soon) 85 else 50, Icons.Outlined.Event, e.title, "${until(e.begin - now).replaceFirstChar { it.uppercase() }} · ${time.format(java.util.Date(e.begin))}") { openCalendar(context, e.begin) })
                // Time to yourself before it, when there's a real stretch of it.
                if (on == null && e.begin - now >= 3_600_000L) add(Glimpse("free", 40, Icons.Outlined.SelfImprovement, "Free until ${time.format(java.util.Date(e.begin))}", "Nothing planned before ${e.title}") { openCalendar(context, now) })
            }
            if (next == null && on == null && granted) add(Glimpse("clear", 20, Icons.Outlined.SelfImprovement, "Nothing else today", events.firstOrNull { it.allDay }?.title?.let { "All day: $it" } ?: "Your day is clear") { openCalendar(context) })
            if (level in 0..20 && !charging) add(Glimpse("battery", 88, Icons.Outlined.BatteryAlert, "Battery low", "$level% left") { SystemActions.start(context, Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) })
            else if (charging && level in 0..99) add(Glimpse("battery", 25, Icons.Outlined.Bolt, "Charging", "$level%"))
            if (!granted) add(Glimpse("ask", 10, Icons.Outlined.Event, "See your day here", "Tap to allow calendar") { ask() })
            // Always something: the greeting and the date.
            add(Glimpse("hello", 15, Icons.Outlined.AutoAwesome, greeting(today), SimpleDateFormat("EEEE, MMMM d", locale).format(today.time)) { openCalendar(context) })
        }.sortedByDescending { it.weight }
    }
    val intro = LocalWidgetIntro.current
    WidgetFrame(cell, colors) { ws ->
        val top = items.first()
        val room = when { ws.slim || ws.tiny || ws.width < 210.dp -> 0; else -> ((ws.height.value - 96f) / 52f).toInt().coerceIn(0, 3) }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // The big card: what matters most, crossfading and rising in when it changes.
            AnimatedContent(
                top, Modifier.fillMaxWidth().weight(1f),
                transitionSpec = { (fadeIn(tween(360)) + slideInVertically(tween(420, easing = FastOutSlowInEasing)) { it / 3 } + scaleIn(tween(420), .94f)) togetherWith (fadeOut(tween(200)) + scaleOut(tween(220), .96f)) },
                contentKey = { it.key }, label = "glance",
            ) { g ->
                // Narrow and tall: the bubble above the words, which then get the whole width and two lines.
                if (ws.width < 210.dp && !ws.slim) {
                    Column(Modifier.fillMaxSize().widgetTap(g.tap), verticalArrangement = Arrangement.Center) {
                        Box(Modifier.size(min(44.dp, ws.min * .38f)).morphingShape(glanceShape(g.key), spin = 40f).background(colors.accent), Alignment.Center) {
                            if (g.art != null) Image(g.art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            else Icon(g.icon, null, Modifier.fillMaxSize(.52f), tint = colors.onAccent)
                        }
                        if (ws.height > 96.dp) {
                            Text(g.title, Modifier.padding(top = 10.dp), color = colors.content, fontSize = ws.text(.12f, 13f, 20f), lineHeight = ws.text(.12f, 13f, 20f) * 1.15f, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(g.line, color = colors.muted, fontSize = ws.text(.09f, 11f, 14f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    return@AnimatedContent
                }
                Row(Modifier.fillMaxSize().widgetTap(g.tap), verticalAlignment = Alignment.CenterVertically) {
                    val bubble = if (ws.slim) ws.height * .78f else min(56.dp, ws.min * .4f)
                    Box(Modifier.size(bubble).morphingShape(glanceShape(g.key), spin = 40f).background(colors.accent), Alignment.Center) {
                        if (g.art != null) Image(g.art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        else Icon(g.icon, null, Modifier.fillMaxSize(.5f), tint = colors.onAccent)
                    }
                    if (!ws.tiny) Column(Modifier.padding(start = 14.dp).weight(1f)) {
                        Text(g.title, color = colors.content, fontSize = if (ws.slim) ws.textByHeight(.26f, 13f, 20f) else ws.text(.1f, 15f, 26f), fontWeight = FontWeight.SemiBold, letterSpacing = (-.3).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(g.line, color = colors.muted, fontSize = if (ws.slim) ws.textByHeight(.2f, 11f, 15f) else ws.text(.065f, 12f, 16f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            // The rest, as small floating cards that flow in one after another.
            items.drop(1).take(room).forEachIndexed { i, g ->
                androidx.compose.runtime.key(g.key) {
                    Row(
                        Modifier.fillMaxWidth().height(44.dp).graphicsLayer {
                            val t = FastOutSlowInEasing.transform(((intro() * 1.6f - .3f - i * .15f) / .6f).coerceIn(0f, 1f))
                            alpha = t; translationY = (1f - t) * 14.dp.toPx()
                        }.clip(RoundedCornerShape(16.dp)).background(colors.soft).widgetTap(g.tap).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(g.icon, null, Modifier.size(18.dp), tint = colors.accent)
                        Text(g.title, Modifier.padding(start = 10.dp).weight(1f, fill = false), color = colors.content, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("  ·  ${g.line}", color = colors.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

package com.zpic.launcher.ui

import kotlin.math.roundToInt

import androidx.compose.ui.geometry.CornerRadius

import androidx.compose.runtime.withFrameMillis

import androidx.compose.runtime.mutableFloatStateOf

import androidx.compose.runtime.staticCompositionLocalOf

import androidx.compose.runtime.CompositionLocalProvider

import androidx.compose.foundation.basicMarquee

import androidx.compose.animation.togetherWith

import androidx.compose.animation.slideOutVertically

import androidx.compose.animation.slideInVertically

import androidx.compose.animation.scaleOut

import androidx.compose.animation.scaleIn

import androidx.compose.animation.fadeOut

import androidx.compose.animation.fadeIn

import androidx.compose.animation.core.spring

import androidx.compose.animation.core.animateFloat

import androidx.compose.animation.core.rememberInfiniteTransition

import androidx.compose.animation.core.infiniteRepeatable

import androidx.compose.animation.core.RepeatMode

import androidx.compose.animation.core.LinearOutSlowInEasing

import androidx.compose.animation.core.FastOutSlowInEasing

import androidx.compose.animation.core.animateFloatAsState

import androidx.compose.animation.animateColorAsState

import androidx.compose.animation.AnimatedContent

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
import android.provider.Settings as AndroidSettings
import android.service.media.MediaBrowserService
import android.view.KeyEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.scale
import com.zpic.launcher.ZpicApp
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.data.Settings
import com.zpic.launcher.system.DotsService
import com.zpic.launcher.system.SystemActions
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.min

/*
 * Zpic's own widgets. Each one has a few designs (style) and a background (look) that can be mixed
 * freely, and every design lays itself out for the space it's given instead of being scaled to fit.
 */

enum class WidgetLook(val label: String) { Zpic("Zpic"), Glass("Translucent"), Solid("Solid"), Clear("No background"), Accent("Accent") }
enum class MusicStyle(val label: String) { Disc("Disc"), Card("Album art"), Bar("Bar"), Minimal("Minimal") }
enum class BatteryStyle(val label: String) { Ring("Ring"), Bar("Bar"), Number("Number") }
enum class DateStyle(val label: String) { Big("Big date"), Agenda("Next event"), Month("Month") }

val HomeKind.isBuiltInWidget get() = this == HomeKind.Media || this == HomeKind.Battery || this == HomeKind.Calendar

fun HomeCell.lookOf(default: WidgetLook): WidgetLook = WidgetLook.entries.firstOrNull { it.name == look } ?: default
fun HomeCell.musicStyle() = MusicStyle.entries.firstOrNull { it.name == style } ?: MusicStyle.Disc
fun HomeCell.batteryStyle() = BatteryStyle.entries.firstOrNull { it.name == style } ?: BatteryStyle.Ring
fun HomeCell.dateStyle() = DateStyle.entries.firstOrNull { it.name == style } ?: DateStyle.Big

/** The background a widget starts with: Minimal music reads best straight on the wallpaper. */
/** Zpic's own look unless you chose another; the one-line player sits on the wallpaper. */
fun HomeCell.defaultLook() = if (kind == HomeKind.Media && musicStyle() == MusicStyle.Minimal) WidgetLook.Clear else WidgetLook.Zpic
fun HomeCell.currentLook() = lookOf(defaultLook())

/** Text and control colours that work on a given background. */
data class LookColors(val content: Color, val muted: Color, val onContent: Color)

/** A widget's own text and background colours, when it has them; read where each widget draws itself. */
data class WidgetPaint(val tint: Color? = null, val bg: Color? = null, val radius: androidx.compose.ui.unit.Dp? = null)
internal val LocalWidgetPaint = staticCompositionLocalOf { WidgetPaint() }

fun lookColors(look: WidgetLook, ink: Color, scheme: ColorScheme, paint: WidgetPaint = WidgetPaint()): LookColors =
    paint.tint?.let { t -> LookColors(t, t.copy(alpha = .72f), if (t.luminanceSimple() > .5f) Color.Black else Color.White) }
        // A background of your own with automatic text: dark text on a light colour, white on a dark one.
        ?: paint.bg?.let { b -> val t = if (b.luminanceSimple() > .55f) Color(0xFF1A1B20) else Color.White; LookColors(t, t.copy(alpha = .72f), if (t == Color.White) Color.Black else Color.White) }
        ?: lookColorsOf(look, ink, scheme)

private fun lookColorsOf(look: WidgetLook, ink: Color, scheme: ColorScheme): LookColors = when (look) {
    WidgetLook.Zpic -> LookColors(ZpicPalette.Lavender, ZpicPalette.Periwinkle, ZpicPalette.Deep)
    WidgetLook.Glass -> LookColors(Color.White, Color.White.copy(alpha = .72f), Color.Black)
    WidgetLook.Solid -> LookColors(scheme.onSurface, scheme.onSurfaceVariant, scheme.surface)
    WidgetLook.Clear -> LookColors(ink, ink.copy(alpha = .72f), if (ink.luminanceSimple() > .5f) Color.Black else Color.White)
    WidgetLook.Accent -> LookColors(scheme.onPrimaryContainer, scheme.onPrimaryContainer.copy(alpha = .72f), scheme.primaryContainer)
}

private fun Color.luminanceSimple() = .2126f * red + .7152f * green + .0722f * blue

/** Translucent is a smoky glass that keeps white text readable on any wallpaper, light or dark. */
fun Modifier.lookSurface(look: WidgetLook, shape: Shape, scheme: ColorScheme, paint: WidgetPaint = WidgetPaint()): Modifier {
    // Corners of your own replace the design's.
    // Zpic's cards have their own slanted corners; pills and round parts keep their shape.
    val s = paint.radius?.let { RoundedCornerShape(it) } ?: if (look == WidgetLook.Zpic && shape == CardShape) ZpicCardShape else shape
    return if (paint.bg != null) clip(s).background(paint.bg).border(1.dp, Hairline, s) else lookSurfaceOf(look, s, scheme)
}

/** A barely-there edge that defines a card against any wallpaper without drawing a line around it. */
private val Hairline = Brush.verticalGradient(listOf(Color.White.copy(alpha = .14f), Color.White.copy(alpha = .03f)))

/** The corners every one of Zpic's widget cards is drawn with, unless you give it your own. */
val CardShape = RoundedCornerShape(28.dp)

private fun Modifier.lookSurfaceOf(look: WidgetLook, shape: Shape, scheme: ColorScheme): Modifier = when (look) {
    // The mark's deep indigo, lit from the top left in its periwinkle, with a lavender hairline: the same on any
    // wallpaper and in either theme, because it's Zpic's own.
    WidgetLook.Zpic -> clip(shape).background(Brush.linearGradient(listOf(ZpicPalette.Indigo, ZpicPalette.Deep)))
        .background(Brush.radialGradient(listOf(ZpicPalette.Periwinkle.copy(alpha = .16f), Color.Transparent), Offset.Zero, 520f))
        .border(1.dp, Brush.linearGradient(listOf(ZpicPalette.Lavender.copy(alpha = .22f), ZpicPalette.Lavender.copy(alpha = .04f))), shape)
    // Smoked glass: dark enough for white text on any wallpaper, a soft sheen from above, and an edge lit at the top
    // and fading down, the way light catches real glass.
    WidgetLook.Glass -> clip(shape).background(Color.Black.copy(alpha = .3f))
        .background(Brush.verticalGradient(0f to Color.White.copy(alpha = .09f), .55f to Color.Transparent))
        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .26f), Color.White.copy(alpha = .05f))), shape)
    WidgetLook.Solid -> clip(shape).background(scheme.surfaceContainerHigh)
        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .04f), Color.Transparent)))
        .border(1.dp, scheme.outlineVariant.copy(alpha = .4f), shape)
    WidgetLook.Clear -> this
    WidgetLook.Accent -> clip(shape)
        .background(Brush.linearGradient(listOf(scheme.primaryContainer, androidx.compose.ui.graphics.lerp(scheme.primaryContainer, scheme.tertiaryContainer, .38f))))
        .border(1.dp, Hairline, shape)
}

/** "72%" with a smaller percent sign, as a premium dial sets it: the number is what matters. */
private fun percent(text: String, sign: Color = Color.Unspecified): AnnotatedString = buildAnnotatedString {
    if (text.endsWith('%')) { append(text.dropLast(1)); withStyle(SpanStyle(fontSize = .58.em, fontWeight = FontWeight.Normal, color = sign)) { append("%") } }
    else append(text)
}

/** How far a widget's entrance has got, 0 to 1; read it only in draw and layer blocks. */
internal val LocalWidgetIntro = staticCompositionLocalOf<() -> Float> { { 1f } }

/**
 * Any built-in widget, by kind. [preview] makes it inert, for the style picker. Each time home comes back
 * ([resumeTick] changes) it settles in, and its own parts animate in with it: rings sweep, counts climb.
 */
@Composable
fun BuiltInWidget(cell: HomeCell, box: DpSize, ink: Color, s: Settings, preview: Boolean = false, resumeTick: Int = 0) {
    val level = LocalMotion.current.level
    val intro = remember { Animatable(1f) }
    LaunchedEffect(resumeTick) {
        if (resumeTick > 0 && !preview && level != com.zpic.launcher.data.MotionLevel.Reduced) { intro.snapTo(0f); intro.animateTo(1f, tween(800, easing = LinearOutSlowInEasing)) }
    }
    val at = remember { { intro.value } }
    val paint = remember(cell.tint, cell.bg, cell.radius) { WidgetPaint(cell.tint?.let { Color(it) }, cell.bg?.let { Color(it) }, cell.radius?.dp) }
    CompositionLocalProvider(LocalWidgetIntro provides at, LocalWidgetPaint provides paint) {
        Box(Modifier.graphicsLayer {
            val t = FastOutSlowInEasing.transform(intro.value)
            alpha = (t * 1.4f).coerceAtMost(1f)
            scaleX = .94f + .06f * t; scaleY = .94f + .06f * t
        }) {
            when (cell.kind) {
                HomeKind.Media -> MusicWidget(cell, box, ink, s, preview)
                HomeKind.Battery -> BatteryWidget(cell, ink)
                HomeKind.Calendar -> DateWidget(cell, ink, preview)
                else -> Unit
            }
        }
    }
}

// ---------------------------------------------------------------- Music

private data class NowPlaying(val controller: MediaController, val pkg: String, val title: String, val artist: String, val playing: Boolean, val art: ImageBitmap?)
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
    val state by produceState(MusicState(hasAccess(context), null), refresh, lifecycle) {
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
                    NowPlaying(it, it.packageName, title, artist, it.playbackState?.state in active, lastArt)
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

private class MusicUi(val title: String, val subtitle: String, val playing: Boolean, val art: ImageBitmap?, val hasTrack: Boolean)
private class MusicActions(val playPause: () -> Unit, val next: () -> Unit, val previous: () -> Unit, val open: () -> Unit)

@Composable
fun MusicWidget(cell: HomeCell, box: DpSize, ink: Color, s: Settings, preview: Boolean = false) {
    val context = LocalContext.current
    val app = context.applicationContext as ZpicApp
    val scope = rememberCoroutineScope()
    val enabled = !preview && !LocalHomeEditing.current
    var refresh by remember { mutableIntStateOf(0) }
    val music = rememberMusic(refresh)
    val latest by rememberUpdatedState(music)
    var picking by remember { mutableStateOf(false) }
    val fixed = s.musicApp
    val now = music.now
    val fixedLabel = remember(fixed) { fixed?.let { MusicControl.label(context, it) } }

    fun start(pkg: String) {
        MusicControl.resume(context, pkg)
        refresh++
        // Some apps won't start from the background. If nothing is playing a moment later, open the app instead.
        scope.launch { delay(4000); if (latest.now?.playing != true) MusicControl.open(context, pkg) }
    }

    // Looked up once per playing app, not on every refresh: it's a package manager call.
    val playerLabel = remember(now?.pkg) { now?.pkg?.let { MusicControl.label(context, it) } }
    val ui = MusicUi(
        title = now?.title?.ifBlank { null } ?: when { now != null -> playerLabel.orEmpty(); !music.access -> "Music"; else -> "Nothing playing" },
        subtitle = when {
            now != null -> now.artist.ifBlank { playerLabel.orEmpty() }
            !music.access -> "Tap to allow access"
            fixedLabel != null -> "Tap play for $fixedLabel"
            else -> "Tap play to pick an app"
        },
        playing = now?.playing == true, art = now?.art, hasTrack = now != null,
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
    val scheme = MaterialTheme.colorScheme
    val look = cell.currentLook()
    val colors = lookColors(look, ink, scheme, LocalWidgetPaint.current)
    when (cell.musicStyle()) {
        MusicStyle.Disc -> DiscPlayer(ui, actions, look, colors, enabled)
        MusicStyle.Card -> CardPlayer(ui, actions, look, colors, enabled)
        MusicStyle.Bar -> BarPlayer(ui, actions, look, colors, enabled)
        MusicStyle.Minimal -> MinimalPlayer(ui, actions, look, colors, enabled)
    }
    if (picking) MusicAppPicker(fixed, { picking = false }) { pkg ->
        picking = false
        app.settings.update { it.copy(musicApp = pkg) }
        start(pkg)
    }
}

@Composable
private fun Modifier.tap(enabled: Boolean, onClick: () -> Unit) =
    clickable(remember { MutableInteractionSource() }, null, enabled = enabled, onClick = onClick)

/** Previous, play or pause, next. The play button is solid so it's the obvious thing to press. */
@Composable
private fun Controls(ui: MusicUi, actions: MusicActions, colors: LookColors, enabled: Boolean, modifier: Modifier = Modifier, size: Dp = 44.dp, skips: Boolean = true, sig: Boolean = false) {
    // Zpic's look: the play button is the mark's amber rounded square, the obvious thing to press.
    val playShape = if (sig) ZpicSquircle else CircleShape
    val playBg = if (sig) ZpicPalette.Amber else colors.content
    val playInk = if (sig) ZpicPalette.Deep else colors.onContent
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(size * .18f)) {
        if (ui.hasTrack && skips) Icon(Icons.Outlined.SkipPrevious, "Previous", Modifier.size(size * .8f).clip(CircleShape).tap(enabled, actions.previous).padding(size * .12f), tint = colors.content)
        Box(Modifier.size(size).clip(playShape).background(playBg).tap(enabled, actions.playPause), Alignment.Center) {
            // Play turns into pause with a quarter turn and a pop, rather than swapping.
            AnimatedContent(
                ui.playing,
                transitionSpec = { (fadeIn(tween(220)) + scaleIn(spring(.5f, 600f), .6f)) togetherWith (fadeOut(tween(120)) + scaleOut(tween(120), .6f)) },
                label = "play",
            ) { playing ->
                Icon(if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, if (playing) "Pause" else "Play", Modifier.size(size * .56f), tint = playInk)
            }
        }
        if (ui.hasTrack && skips) Icon(Icons.Outlined.SkipNext, "Next", Modifier.size(size * .8f).clip(CircleShape).tap(enabled, actions.next).padding(size * .12f), tint = colors.content)
    }
}

@Composable
private fun Titles(ui: MusicUi, colors: LookColors, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start, scale: Float = 1f) {
    // A new track slides in from below; a title too long for its space scrolls gently instead of being cut off.
    AnimatedContent(
        ui.title to ui.subtitle, modifier,
        transitionSpec = { (slideInVertically(tween(380)) { it / 2 } + fadeIn(tween(380))) togetherWith (slideOutVertically(tween(240)) { -it / 2 } + fadeOut(tween(240))) },
        contentAlignment = if (align == TextAlign.Center) Alignment.TopCenter else Alignment.TopStart,
        label = "track",
    ) { (title, subtitle) ->
        Column(horizontalAlignment = if (align == TextAlign.Center) Alignment.CenterHorizontally else Alignment.Start) {
            Text(title, Modifier.basicMarquee(iterations = 3, repeatDelayMillis = 2400), color = colors.content, fontSize = (16 * scale).sp, lineHeight = (20 * scale).sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.1).sp, maxLines = 1, textAlign = align)
            Text(subtitle, color = colors.muted, fontSize = (13 * scale).sp, lineHeight = (17 * scale).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = align)
        }
    }
}

/** A translucent record that turns while music plays and rests where it stopped. */
@Composable
private fun Disc(ui: MusicUi, onClick: () -> Unit, enabled: Boolean, modifier: Modifier, sig: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    // Spins up when music starts and coasts to a stop when it pauses, like a real turntable.
    val turn = remember { mutableFloatStateOf(0f) }
    val speed = remember { Animatable(0f) }
    LaunchedEffect(ui.playing) {
        val playing = ui.playing
        launch { speed.animateTo(if (playing) 1f else 0f, tween(if (playing) 700 else 1600, easing = FastOutSlowInEasing)) }
        // Frames only while the record is actually turning: playing, or still coasting after a pause.
        var last = 0L
        while (playing || speed.value > 0f) withFrameMillis { t ->
            if (last != 0L) turn.floatValue = (turn.floatValue + (t - last) * speed.value * 360f / 9000f) % 360f
            last = t
        }
    }
    if (sig) { CookieDisc(ui, turn, onClick, enabled, modifier); return }
    Box(modifier.aspectRatio(1f).clip(CircleShape).tap(enabled, onClick), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            drawCircle(Brush.radialGradient(listOf(Color(0xFF26272C), Color(0xFF111215)), center, r), r)
            // Grooves, then the light: two soft wedges across from each other, fixed while the record turns under them,
            // as a lamp catches a real record.
            var g = .5f
            while (g < .97f) { drawCircle(Color.White.copy(alpha = .045f), r * g, style = Stroke(.8.dp.toPx())); g += .045f }
            drawCircle(
                Brush.sweepGradient(
                    0f to Color.Transparent, .1f to Color.White.copy(alpha = .13f), .2f to Color.Transparent,
                    .5f to Color.Transparent, .6f to Color.White.copy(alpha = .1f), .7f to Color.Transparent, 1f to Color.Transparent,
                    center = center,
                ),
                r,
            )
            drawCircle(Color.White.copy(alpha = .14f), r - .5.dp.toPx(), style = Stroke(1.dp.toPx()))
        }
        Box(Modifier.fillMaxSize(.42f).graphicsLayer { rotationZ = turn.floatValue }.clip(CircleShape).background(scheme.primary), Alignment.Center) {
            if (ui.art != null) Image(ui.art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else {
                Icon(Icons.Outlined.MusicNote, null, Modifier.fillMaxSize(.5f), tint = scheme.onPrimary)
                // A mark off-centre, so the turning shows even without album art.
                Box(Modifier.align(Alignment.TopCenter).padding(top = 6.dp).size(5.dp).clip(CircleShape).background(scheme.onPrimary.copy(alpha = .8f)))
            }
        }
        if (ui.art != null) Box(Modifier.fillMaxSize(.06f).clip(CircleShape).background(Color.Black.copy(alpha = .7f)))
    }
}

/**
 * Zpic's record: the scalloped cookie from its mark, deep indigo with grooves that follow its edge. Because its edge
 * isn't round you see it turn, and the light stays put while it does. The label is the album art, or the amber of the
 * mark with a note.
 */
@Composable
private fun CookieDisc(ui: MusicUi, turn: androidx.compose.runtime.MutableFloatState, onClick: () -> Unit, enabled: Boolean, modifier: Modifier) {
    val shape = remember { CookieShape() }
    Box(modifier.aspectRatio(1f).clip(shape).tap(enabled, onClick), Alignment.Center) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = turn.floatValue }) {
            drawPath(cookiePath(size), Brush.radialGradient(listOf(Color(0xFF262A5C), ZpicPalette.Deep), center, size.minDimension / 2f))
            var g = .52f
            while (g < .95f) {
                val sz = Size(size.width * g, size.height * g)
                translate((size.width - sz.width) / 2f, (size.height - sz.height) / 2f) { drawPath(cookiePath(sz), ZpicPalette.Lavender.copy(alpha = .06f), style = Stroke(.8.dp.toPx())) }
                g += .06f
            }
            drawPath(cookiePath(size, inset = .75.dp.toPx()), ZpicPalette.Lavender.copy(alpha = .2f), style = Stroke(1.dp.toPx()))
        }
        // The light, fixed while the record turns under it.
        Canvas(Modifier.fillMaxSize()) {
            drawPath(
                cookiePath(size),
                Brush.sweepGradient(0f to Color.Transparent, .1f to Color.White.copy(alpha = .12f), .2f to Color.Transparent, .55f to Color.Transparent, .65f to ZpicPalette.Periwinkle.copy(alpha = .12f), .75f to Color.Transparent, 1f to Color.Transparent, center = center),
            )
        }
        Box(Modifier.fillMaxSize(.42f).graphicsLayer { rotationZ = turn.floatValue }.clip(CircleShape).background(ZpicPalette.Amber), Alignment.Center) {
            if (ui.art != null) Image(ui.art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else {
                Icon(Icons.Outlined.MusicNote, null, Modifier.fillMaxSize(.5f), tint = ZpicPalette.Deep)
                Box(Modifier.align(Alignment.TopCenter).padding(top = 6.dp).size(5.dp).clip(CircleShape).background(ZpicPalette.Deep.copy(alpha = .7f)))
            }
        }
        Box(Modifier.fillMaxSize(.06f).clip(CircleShape).background(ZpicPalette.Deep))
    }
}

@Composable
private fun DiscPlayer(ui: MusicUi, actions: MusicActions, look: WidgetLook, colors: LookColors, enabled: Boolean) {
    val sig = look == WidgetLook.Zpic
    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize().lookSurface(look, CardShape, scheme, LocalWidgetPaint.current).padding(12.dp)) {
        val mw = maxWidth; val mh = maxHeight
        val wide = maxWidth > maxHeight * 1.25f
        if (wide) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Disc(ui, actions.open, enabled, Modifier.size(min(mh, mw * .42f)), sig)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Titles(ui, colors)
                Controls(ui, actions, colors, enabled, size = min(44.dp, mh * .34f), skips = mw >= 260.dp, sig = sig)
            }
        } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
            // Titles and controls first; the record takes what height is left, and steps aside when that's too little
            // to read as a record. Forcing it in squashed the play button into a pill.
            val titles = 38.dp
            val controls = min(40.dp, (mh - titles - 8.dp).coerceAtLeast(28.dp))
            val disc = min(mw, mh - titles - controls - 16.dp)
            if (disc >= 44.dp) Disc(ui, actions.open, enabled, Modifier.size(disc), sig)
            Titles(ui, colors, align = TextAlign.Center)
            Controls(ui, actions, colors, enabled, size = controls, skips = mw >= 150.dp, sig = sig)
        }
    }
}

@Composable
private fun CardPlayer(ui: MusicUi, actions: MusicActions, look: WidgetLook, colors: LookColors, enabled: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val sig = look == WidgetLook.Zpic
    val shape = LocalWidgetPaint.current.radius?.let { RoundedCornerShape(it) } ?: if (sig) ZpicCardShape else CardShape
    val art = ui.art
    // Over album art the text is always white on a shade; without art the chosen background applies.
    val paint = LocalWidgetPaint.current
    // Over album art (or the cover made from the theme) text is white on a shade, unless you chose its colour.
    val c = if (paint.tint != null || (art == null && paint.bg != null)) colors
    else if (art != null || look != WidgetLook.Clear) LookColors(Color.White, Color.White.copy(alpha = .78f), Color.Black) else colors
    BoxWithConstraints(Modifier.fillMaxSize().then(if (look != WidgetLook.Clear) Modifier.clip(shape) else Modifier).tap(enabled, actions.open)) {
        // Narrow cards keep the title and just the play button; skip buttons need room to be worth it.
        val roomy = maxWidth >= 240.dp
        val narrow = maxWidth < 200.dp
        if (art != null) {
            Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, .45f to Color.Black.copy(alpha = .1f), 1f to Color.Black.copy(alpha = .72f))))
        } else if (look != WidgetLook.Clear) {
            // No cover: a soft cover made from the theme colours, so the card still reads as album art.
            Box(Modifier.fillMaxSize().background(paint.bg?.let { androidx.compose.ui.graphics.SolidColor(it) } ?: if (sig) Brush.linearGradient(listOf(ZpicPalette.Periwinkle, ZpicPalette.Indigo, ZpicPalette.Deep)) else Brush.linearGradient(listOf(scheme.primary, scheme.tertiary, scheme.secondaryContainer))))
            Icon(Icons.Outlined.MusicNote, null, Modifier.align(Alignment.Center).fillMaxSize(.42f), tint = Color.White.copy(alpha = .22f))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, .5f to Color.Transparent, 1f to Color.Black.copy(alpha = .55f))))
        }
        // A narrow card puts the controls above the titles, so the title keeps the full width to itself; when it's
        // short as well there's no room for both above each other, so the play button sits beside the titles.
        if (maxWidth < 200.dp && maxHeight >= 140.dp) Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Controls(ui, actions, c, enabled, Modifier.align(Alignment.End), size = 40.dp, skips = false, sig = sig)
            Titles(ui, c, modifier = Modifier.fillMaxWidth())
        }
        else Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(if (narrow) 12.dp else 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Titles(ui, c, modifier = Modifier.weight(1f).padding(end = 12.dp))
            Controls(ui, actions, c, enabled, size = if (narrow) 40.dp else 44.dp, skips = roomy, sig = sig)
        }
    }
}

@Composable
private fun BarPlayer(ui: MusicUi, actions: MusicActions, look: WidgetLook, colors: LookColors, enabled: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val sig = look == WidgetLook.Zpic
    val artShape = remember(sig) { if (sig) CookieShape() else CircleShape }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val mw = maxWidth; val mh = maxHeight
        // The controls keep a bar's proportions. The card fills a cell of about a bar's height, leaving no empty band
        // around it, but stays a bar in a taller one instead of becoming a big card with a strip of controls in it.
        val h = min(maxHeight, 72.dp)
        Row(
            Modifier.fillMaxWidth().height(min(mh, h * 1.6f)).lookSurface(look, RoundedCornerShape(h / 2), scheme, LocalWidgetPaint.current).padding(horizontal = h * .14f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(h * .7f).clip(artShape).background(if (sig) ZpicPalette.Periwinkle else scheme.primary).tap(enabled, actions.open), Alignment.Center) {
                if (ui.art != null) Image(ui.art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Icon(Icons.Outlined.MusicNote, null, Modifier.fillMaxSize(.5f), tint = if (sig) ZpicPalette.Deep else scheme.onPrimary)
            }
            Titles(ui, colors, scale = .92f, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
            Controls(ui, actions, colors, enabled, size = h * .56f, skips = mw >= 260.dp, sig = sig)
        }
    }
}

@Composable
private fun MinimalPlayer(ui: MusicUi, actions: MusicActions, look: WidgetLook, colors: LookColors, enabled: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val sig = look == WidgetLook.Zpic
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Row(
            Modifier.lookSurface(look, RoundedCornerShape(50), scheme, LocalWidgetPaint.current).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (ui.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, if (ui.playing) "Pause" else "Play",
                Modifier.size(28.dp).clip(if (sig) ZpicSquircle else CircleShape).then(if (sig) Modifier.background(ZpicPalette.Amber) else Modifier).tap(enabled, actions.playPause).padding(if (sig) 4.dp else 2.dp), tint = if (sig) ZpicPalette.Deep else colors.content,
            )
            Text(
                if (ui.hasTrack) "${ui.title}  ·  ${ui.subtitle}" else ui.subtitle,
                Modifier.padding(start = 8.dp).tap(enabled, actions.open), color = colors.content, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MusicAppPicker(current: String?, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val context = LocalContext.current
    // Two searches of every installed app and a name for each: read in the background, so the tap that opens this
    // doesn't stall. Null while it loads.
    val apps by produceState<List<String>?>(null) { value = withContext(Dispatchers.IO) { MusicControl.musicApps(context) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Play music with") },
        text = {
            val list = apps
            if (list == null) Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { CircularProgressIndicator() }
            else if (list.isEmpty()) Text("No music apps found. Install one, then try again.")
            else LazyColumn {
                items(list, key = { it }) { pkg ->
                    val icon = remember(pkg) { runCatching { context.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull() }
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onPick(pkg) }
                            .background(if (pkg == current) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (icon != null) Image(icon, null, Modifier.size(36.dp))
                        Text(MusicControl.label(context, pkg), Modifier.padding(start = 14.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

// ---------------------------------------------------------------- Battery

@Composable
private fun rememberBattery(): Pair<Int, Boolean> {
    val context = LocalContext.current
    var state by remember { mutableStateOf(-1 to false) }
    DisposableEffect(Unit) {
        fun read(i: Intent?) {
            i ?: return
            val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1); val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            state = (if (level >= 0 && scale > 0) level * 100 / scale else -1) to (status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL)
        }
        val receiver = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) = read(i) }
        read(ContextCompat.registerReceiver(context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED))
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return state
}

@Composable
fun BatteryWidget(cell: HomeCell, ink: Color) {
    val scheme = MaterialTheme.colorScheme
    val (level, charging) = rememberBattery()
    val look = cell.currentLook()
    val colors = lookColors(look, ink, scheme, LocalWidgetPaint.current)
    val low = level in 0..15 && !charging
    // Level changes glide, low battery fades to red, and on the entrance the fill sweeps up from empty.
    // The first level read is taken as it is; later changes glide. Gliding from empty too, under the entrance's own
    // sweep, left the ring far behind its number.
    val fill = remember { Animatable(-1f) }
    LaunchedEffect(level) {
        val to = level.coerceAtLeast(0) / 100f
        if (fill.value < 0f || level < 0) fill.snapTo(to) else fill.animateTo(to, tween(900, easing = FastOutSlowInEasing))
    }
    val sig = look == WidgetLook.Zpic
    // Zpic's look fills in the mark's amber; low battery turns coral in any look.
    val bar by animateColorAsState(if (low) (if (sig) ZpicPalette.Coral else Color(0xFFFF6B5E)) else if (sig) ZpicPalette.Amber else colors.content, tween(600), label = "low")
    val sign = if (sig) ZpicPalette.Amber else Color.Unspecified
    val intro = LocalWidgetIntro.current
    // The number climbs with the sweep; read here only while the entrance runs.
    val shown = (level * FastOutSlowInEasing.transform(intro().coerceIn(0f, 1f))).roundToInt()
    val pct = if (level < 0) "–" else "$shown%"
    // The glow breathes only while charging: running all the time, it kept home drawing frames for nothing.
    val pulse = if (charging) rememberInfiniteTransition(label = "charge").animateFloat(.2f, .55f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse").value else .35f
    fun swept() = fill.value.coerceAtLeast(0f) * FastOutSlowInEasing.transform(intro().coerceIn(0f, 1f))
    // The bar is a slim card centred in its space; the ring and number fill theirs.
    val slim = cell.batteryStyle() == BatteryStyle.Bar
    // The ring's panel is square around the ring, so a narrow cell gives a smaller ring rather than a tall pill.
    val ring = cell.batteryStyle() == BatteryStyle.Ring
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    val square = min(maxWidth, maxHeight)
    // A small panel gets a smaller margin, in proportion, so what's in it isn't shrunk to make room for the edge.
    val inset = if (slim) 0.dp else min(14.dp, square * .1f)
    BoxWithConstraints(
        (if (ring) Modifier.size(square) else Modifier.fillMaxSize()).then(if (slim) Modifier else Modifier.lookSurface(look, CardShape, scheme, LocalWidgetPaint.current)).padding(inset),
        contentAlignment = Alignment.Center,
    ) {
        val mw = maxWidth; val mh = maxHeight
        val side = min(maxWidth, maxHeight)
        val density = LocalDensity.current
        when (cell.batteryStyle()) {
            BatteryStyle.Ring -> Box(Modifier.size(side), Alignment.Center) {
                // Zpic's look: the level runs round the scalloped edge of the mark's cookie instead of a plain ring.
                if (sig) Canvas(Modifier.fillMaxSize()) {
                    val w = size.minDimension * .085f
                    val edge = cookiePath(size, depth = .055f, inset = w * 1.15f)
                    drawPath(edge, ZpicPalette.Periwinkle.copy(alpha = .22f), style = Stroke(w))
                    val run = androidx.compose.ui.graphics.PathMeasure().apply { setPath(edge, false) }
                    val part = Path()
                    if (swept() > 0f) run.getSegment(0f, run.length * swept(), part, true)
                    if (charging) drawPath(part, bar.copy(alpha = pulse * .5f), style = Stroke(w * 2.2f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                    drawPath(part, bar, style = Stroke(w, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                } else Canvas(Modifier.fillMaxSize()) {
                    val w = size.minDimension * .09f
                    // Room for the charging glow, which is wider than the ring: otherwise the panel's edge cut it off.
                    val inset = w * 1.1f
                    drawArc(colors.content.copy(alpha = .18f), 0f, 360f, false, Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2), style = Stroke(w))
                    // While charging, a soft glow breathes under the filled arc.
                    if (charging) drawArc(bar.copy(alpha = pulse * .5f), -90f, 360f * swept(), false, Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2), style = Stroke(w * 2.2f, cap = StrokeCap.Round))
                    drawArc(bar, -90f, 360f * swept(), false, Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2), style = Stroke(w, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (charging) Icon(Icons.Outlined.Bolt, "Charging", Modifier.size(side * .14f).graphicsLayer { val k = .9f + pulse * .3f; scaleX = k; scaleY = k }, tint = if (sig) ZpicPalette.Amber else colors.content)
                    Text(percent(pct, sign), color = colors.content, fontSize = with(density) { (side * if (sig) .24f else .22f).toSp() }, fontWeight = if (sig) FontWeight.Bold else FontWeight.Medium, letterSpacing = if (sig) (-1).sp else (-.5).sp, maxLines = 1)
                }
            }
            // A bar's card, however tall its cell: a big card with a thin bar in the middle read as a mistake.
            BatteryStyle.Bar -> Column(Modifier.fillMaxWidth().height(min(mh, 128.dp)).lookSurface(look, CardShape, scheme, LocalWidgetPaint.current).padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Spaced capitals need room; where there isn't enough, Zpic's mark stands in for the word.
                    if (sig && mw < 190.dp) { ZpicMark(size = 13.dp); Spacer(Modifier.weight(1f)) }
                    else Text(if (sig) (if (charging) "CHARGING" else "BATTERY") else if (charging) "Charging" else "Battery", Modifier.weight(1f), color = colors.muted, fontSize = if (sig) 11.sp else 13.sp, fontWeight = if (sig) FontWeight.SemiBold else FontWeight.Medium, letterSpacing = if (sig) 1.6.sp else .2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (charging) Icon(Icons.Outlined.Bolt, null, Modifier.size(18.dp), tint = if (sig) ZpicPalette.Amber else colors.content)
                    Text(percent(pct, sign), color = colors.content, fontSize = if (sig) 22.sp else 20.sp, fontWeight = if (sig) FontWeight.Bold else FontWeight.SemiBold, letterSpacing = if (sig) (-.6).sp else (-.3).sp)
                }
                // Zpic's look: ten of the mark's rounded squares, lit one by one, instead of a smooth bar.
                if (sig) Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                    val n = 10; val gap = 3.dp.toPx()
                    val w = (size.width - gap * (n - 1)) / n
                    val lit = swept() * n
                    for (i in 0 until n) {
                        val x = i * (w + gap)
                        val r = CornerRadius(size.height * .32f)
                        drawRoundRect(ZpicPalette.Periwinkle.copy(alpha = .2f), Offset(x, 0f), Size(w, size.height), r)
                        // Whole segments, the one in progress lit faintly: a sliver of one read as a glitch.
                        val part = (lit - i).coerceIn(0f, 1f)
                        if (part > 0f) {
                            val a = if (part >= .999f) 1f else .25f + part * .4f
                            if (charging && part >= .999f) drawRoundRect(bar.copy(alpha = pulse * .4f), Offset(x - 1.dp.toPx(), -1.dp.toPx()), Size(w + 2.dp.toPx(), size.height + 2.dp.toPx()), r)
                            drawRoundRect(bar.copy(alpha = a), Offset(x, 0f), Size(w, size.height), r)
                        }
                    }
                } else
                // Drawn rather than laid out, so the fill can move every frame without re-measuring anything.
                Canvas(Modifier.fillMaxWidth().height(10.dp)) {
                    val r = CornerRadius(size.height / 2)
                    drawRoundRect(colors.content.copy(alpha = .18f), cornerRadius = r)
                    val w = (size.width * swept()).coerceAtLeast(if (fill.value > 0f && swept() > 0f) size.height else 0f)
                    if (charging) drawRoundRect(bar.copy(alpha = pulse * .35f), size = Size(w, size.height), cornerRadius = r)
                    drawRoundRect(bar, size = Size(w, size.height), cornerRadius = r)
                }
            }
            // Laid out once at a set size and scaled as a whole to fit: the number and its label stay one line each
            // and in proportion, where sizing the number alone left the label to wrap in a narrow cell.
            BatteryStyle.Number -> FitBox(Modifier.fillMaxSize(), maxScale = 4f, alignX = .5f) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // Zpic's look: a heavy number in lavender, its percent sign in the mark's amber.
                    Text(percent(pct, sign), color = if (sig && !low) colors.content else bar, fontSize = 46.sp, lineHeight = 50.sp, fontWeight = if (sig) FontWeight.Bold else FontWeight.Light, letterSpacing = (-1.5).sp, maxLines = 1, softWrap = false)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (charging) Icon(Icons.Outlined.Bolt, null, Modifier.size(15.dp), tint = if (sig) ZpicPalette.Amber else colors.muted)
                        Text(if (sig) (if (charging) "CHARGING" else "BATTERY") else if (charging) "Charging" else "Battery", color = colors.muted, fontSize = if (sig) 11.sp else 13.sp, letterSpacing = if (sig) 1.6.sp else 0.sp, fontWeight = if (sig) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
    }
}

// ---------------------------------------------------------------- Date

@Composable
fun DateWidget(cell: HomeCell, ink: Color, preview: Boolean = false) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val look = cell.currentLook()
    val colors = lookColors(look, ink, scheme, LocalWidgetPaint.current)
    val today by produceState(Calendar.getInstance()) { while (true) { value = Calendar.getInstance(); delay(60_000) } }
    var asked by remember { mutableIntStateOf(0) }
    val event by produceState<String?>(null, today.get(Calendar.MINUTE), asked) { value = withContext(Dispatchers.IO) { nextEvent(context) } }
    val ask = rememberPermissionAsk(Manifest.permission.READ_CALENDAR) { asked++ }
    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == android.content.pm.PackageManager.PERMISSION_GRANTED
    val enabled = !preview && !LocalHomeEditing.current
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val date = today.time
    val sig = look == WidgetLook.Zpic
    // A month needs every bit of width for its seven columns, so its margin is smaller.
    val inset = if (cell.dateStyle() == DateStyle.Month) 12.dp else 16.dp
    BoxWithConstraints(Modifier.fillMaxSize().lookSurface(look, CardShape, scheme, LocalWidgetPaint.current).padding(inset)) {
        val mw = maxWidth; val mh = maxHeight
        val density = LocalDensity.current
        when (cell.dateStyle()) {
            DateStyle.Big -> Box(Modifier.fillMaxSize()) {
                // Zpic's signature in the corner of its own date: the mark, small.
                if (sig) ZpicMark(Modifier.align(Alignment.TopEnd), size = min(16.dp, mw * .12f))
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                Text(SimpleDateFormat("EEEE", locale).format(date).uppercase(locale), color = scheme.primary.takeIf { look == WidgetLook.Solid && LocalWidgetPaint.current == WidgetPaint() } ?: colors.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = if (sig) 2.sp else 1.4.sp, maxLines = 1)
                // At midnight the new day number slides up into place.
                AnimatedContent(
                    today.get(Calendar.DAY_OF_MONTH),
                    transitionSpec = { (slideInVertically(tween(520, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(520))) togetherWith (slideOutVertically(tween(360)) { -it } + fadeOut(tween(300))) },
                    label = "day",
                ) { d ->
                    Text("$d", color = colors.content, fontWeight = if (sig) FontWeight.Bold else FontWeight.Light, letterSpacing = if (sig) (-3).sp else (-2).sp, maxLines = 1, fontSize = with(density) { min(mh * .5f, mw * .5f).toSp() })
                }
                Text(SimpleDateFormat("MMMM yyyy", locale).format(date), color = if (sig) ZpicPalette.Amber else colors.muted, fontSize = 14.sp, fontWeight = if (sig) FontWeight.Medium else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            DateStyle.Agenda -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                Text(SimpleDateFormat("EEE, MMM d", locale).format(date), color = colors.content, fontSize = min(22f, mw.value * .13f).sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.2).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Zpic's look marks the next event with the mark's amber cookie.
                    if (sig) Box(Modifier.size(14.dp).clip(remember { CookieShape(lobes = 8, depth = .1f) }).background(ZpicPalette.Amber))
                    else Box(Modifier.size(width = 3.dp, height = 32.dp).clip(CircleShape).background(scheme.primary.takeIf { look == WidgetLook.Solid && LocalWidgetPaint.current == WidgetPaint() } ?: colors.content.copy(alpha = .6f)))
                    // A new next event cross-fades in rather than jumping.
                    AnimatedContent(when { !granted -> "Tap to show your events"; event != null -> event!!; else -> "Nothing else today" }, transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(250)) }, label = "event") { line ->
                        Text(
                            line, Modifier.padding(start = 10.dp).then(if (!granted) Modifier.tap(enabled) { ask() } else Modifier),
                            color = colors.muted, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            DateStyle.Month -> MonthGrid(today, colors, scheme, mh, mw, sig)
        }
    }
}

@Composable
private fun MonthGrid(today: Calendar, colors: LookColors, scheme: ColorScheme, height: Dp, width: Dp = Dp.Unspecified, sig: Boolean = false) {
    // Zpic's look marks today with the mark's amber cookie instead of a circle.
    val todayShape = remember(sig) { if (sig) CookieShape(lobes = 8, depth = .09f) else CircleShape }
    val intro = LocalWidgetIntro.current
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val first = (today.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
    val offset = (first.get(Calendar.DAY_OF_WEEK) - first.firstDayOfWeek + 7) % 7
    val days = today.getActualMaximum(Calendar.DAY_OF_MONTH)
    val rows = (offset + days + 6) / 7
    val day = today.get(Calendar.DAY_OF_MONTH)
    val names = (0 until 7).map { i ->
        val c = Calendar.getInstance().apply { set(Calendar.DAY_OF_WEEK, (first.firstDayOfWeek - 1 + i) % 7 + 1) }
        SimpleDateFormat("EEEEE", locale).format(c.time)
    }
    // Sized so every week fits: the month name, the weekday names and each week take a line of about twice the type.
    val byHeight = (height.value - 8f) / ((rows + 2.2f) * 2f)
    // Two digits and today's circle must fit in a seventh of the width as well.
    val byWidth = if (width != Dp.Unspecified) width.value / 7f / 1.8f else byHeight
    val font = minOf(byHeight, byWidth).coerceIn(6f, 15f).sp
    // Two-letter day names only where a column has room for them; otherwise one, so they never run together.
    val letters = if (width != Dp.Unspecified && width.value / 7f < font.value * 2.3f) 1 else 2
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
        Text(SimpleDateFormat("MMMM", locale).format(today.time).let { if (sig) it.uppercase(locale) else it }, color = colors.content, fontSize = font * 1.2f, lineHeight = font * 1.4f, fontWeight = if (sig) FontWeight.Bold else FontWeight.Medium, letterSpacing = if (sig) 1.2.sp else 0.sp, maxLines = 1)
        // One line each, whatever the locale's short names are, so the weeks below always have their room.
        Row(Modifier.fillMaxWidth()) { names.forEach { Text(it.take(letters), Modifier.weight(1f), color = colors.muted, fontSize = font, lineHeight = font * 1.2f, textAlign = TextAlign.Center, maxLines = 1, softWrap = false) } }
        repeat(rows) { r ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { c ->
                    val n = r * 7 + c - offset + 1
                    Box(Modifier.weight(1f), Alignment.Center) {
                        if (n in 1..days) {
                            val on = n == day
                            // On the entrance the days ripple in from the top left, and today's circle pops last.
                            Box(
                                Modifier.size(font.value.dp * 1.75f).graphicsLayer {
                                    val t = FastOutSlowInEasing.transform(((intro() * 1.5f - (r + c) / 14f) / .5f).coerceIn(0f, 1f))
                                    alpha = t; val k = if (on) .4f + .6f * t else .8f + .2f * t; scaleX = k; scaleY = k
                                }.clip(todayShape).background(if (on) (if (sig) ZpicPalette.Amber else colors.content) else Color.Transparent),
                                Alignment.Center,
                            ) {
                                // Its own line height: the theme's is set for body text and would push the number out of its circle.
                                Text("$n", color = if (on) colors.onContent else colors.content, fontSize = font, lineHeight = font * 1.2f, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Style sheet

/** Pick a design and a background for a built-in widget, with live previews of each. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetStyleSheet(cell: HomeCell, s: Settings, ink: Color, onDismiss: () -> Unit, onChange: (HomeCell) -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as ZpicApp
    val scheme = MaterialTheme.colorScheme
    var picking by remember { mutableStateOf(false) }
    val styles: List<Pair<String, String>> = when (cell.kind) {
        HomeKind.Media -> MusicStyle.entries.map { it.name to it.label }
        HomeKind.Battery -> BatteryStyle.entries.map { it.name to it.label }
        HomeKind.Calendar -> DateStyle.entries.map { it.name to it.label }
        else -> emptyList()
    }
    val current = cell.style.ifEmpty { styles.firstOrNull()?.first.orEmpty() }
    val title = when (cell.kind) { HomeKind.Media -> "Music player"; HomeKind.Battery -> "Battery"; else -> "Date" }
    ModalBottomSheet(onDismiss, sheetState = rememberFullSheetState()) {
        // Scrolls, so on a small phone or with large text its last rows (the music app, one look for all) stay reachable.
        Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(title, Modifier.padding(start = 24.dp, bottom = 16.dp), style = MaterialTheme.typography.headlineSmall)
            Text("Style", Modifier.padding(start = 24.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall, color = scheme.primary)
            LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(styles, key = { it.first }) { (name, label) ->
                    val on = name == current
                    Column(Modifier.clip(RoundedCornerShape(24.dp)).clickable { onChange(cell.copy(style = name)) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        // A small stand-in for the wallpaper, so translucent and clear backgrounds read as they will at home.
                        Box(
                            Modifier.size(168.dp, 120.dp).clip(RoundedCornerShape(22.dp))
                                .background(Brush.linearGradient(listOf(scheme.primary.copy(alpha = .9f), scheme.tertiary.copy(alpha = .7f), Color(0xFF15161A))))
                                .border(BorderStroke(if (on) 3.dp else 0.dp, if (on) scheme.primary else Color.Transparent), RoundedCornerShape(22.dp))
                                .clickable { onChange(cell.copy(style = name)) }.padding(8.dp),
                        ) {
                            // Drawn at the size of a real widget on home and scaled down whole: drawn at the preview's own small
                            // size, a bar player crushed its title to two letters.
                            FitBox(Modifier.fillMaxSize(), maxScale = 1f, alignX = .5f) {
                                Box(Modifier.size(240.dp, 164.dp)) { BuiltInWidget(cell.copy(style = name), DpSize(240.dp, 164.dp), Color.White, s, preview = true) }
                            }
                            Box(Modifier.matchParentSizeCompat().clickable { onChange(cell.copy(style = name)) })
                        }
                        Text(label, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelLarge, color = if (on) scheme.primary else scheme.onSurface)
                    }
                }
            }
            var pickingTint by remember { mutableStateOf(false) }
            var pickingBg by remember { mutableStateOf(false) }
            Text("Corners", Modifier.padding(start = 24.dp, top = 20.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall, color = scheme.primary)
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf<Pair<Int?, String>>(null to "Design's own", 0 to "Square", 10 to "Slight", 20 to "Rounded", 32 to "Very round").forEach { (r, name) ->
                    FilterChip(cell.radius == r, { onChange(cell.copy(radius = r)) }, label = { Text(name, maxLines = 1) })
                }
            }
            Text("Background", Modifier.padding(start = 24.dp, top = 20.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall, color = scheme.primary)
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val look = cell.currentLook()
                WidgetLook.entries.forEach { l ->
                    FilterChip(look == l && cell.bg == null, { onChange(cell.copy(look = l.name, bg = null)) }, label = { Text(l.label, maxLines = 1) })
                }
                ColorChip("My colour", cell.bg) { pickingBg = true }
            }
            Text("Text", Modifier.padding(start = 24.dp, top = 16.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall, color = scheme.primary)
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(cell.tint == null, { onChange(cell.copy(tint = null)) }, label = { Text("Automatic", maxLines = 1) })
                ColorChip("My colour", cell.tint) { pickingTint = true }
            }
            // The same background, text colour and corners on every Zpic widget, in one tap.
            val home = (LocalContext.current.applicationContext as ZpicApp).home
            TextButton({
                home.updateAll { c -> if (c.kind.isBuiltInWidget && c.id != cell.id) c.copy(look = cell.look, tint = cell.tint, bg = cell.bg, radius = cell.radius) else c }
                SystemActions.toast(context, "Applied to all your Zpic widgets")
            }, Modifier.padding(start = 12.dp, top = 8.dp)) { Text("Use this look on all Zpic widgets") }
            if (pickingTint) ColorPickerSheet("Text colour", cell.tint, { pickingTint = false }, autoLabel = "Automatic", live = { c -> onChange(cell.copy(tint = c)) }) { c -> pickingTint = false; onChange(cell.copy(tint = c)) }
            if (pickingBg) ColorPickerSheet("Background colour", cell.bg, { pickingBg = false }, autoLabel = null, withAlpha = true, live = { c -> onChange(cell.copy(bg = c)) }) { c -> pickingBg = false; onChange(cell.copy(bg = c)) }
            if (cell.kind == HomeKind.Media) {
                val label = s.musicApp?.let { remember(it) { MusicControl.label(context, it) } }
                Row(
                    Modifier.fillMaxWidth().padding(top = 16.dp).clickable { picking = true }.padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Music app", style = MaterialTheme.typography.bodyLarge)
                        Text(label ?: "Asks the first time you tap play", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    TextButton({ picking = true }) { Text(if (label == null) "Choose" else "Change") }
                }
            }
        }
    }
    if (picking) MusicAppPicker(s.musicApp, { picking = false }) { pkg -> picking = false; app.settings.update { it.copy(musicApp = pkg) } }
}

/** A tap shield over a preview, filling the box it sits in. */
private fun Modifier.matchParentSizeCompat() = fillMaxSize()

/** A chip naming a colour setting, with its swatch, or "Auto" while it follows the widget's look. */
@Composable
private fun ColorChip(label: String, color: Int?, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    FilterChip(
        color != null, onClick, label = { Text(label, maxLines = 1) },
        leadingIcon = {
            Box(Modifier.size(18.dp).clip(CircleShape).background(color?.let { Color(it) } ?: scheme.surfaceVariant).border(1.dp, scheme.outline, CircleShape))
        },
    )
}

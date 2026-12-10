package com.zpic.launcher.system

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.DoNotDisturbOff
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.zpic.launcher.ZpicApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/*
 * The dynamic island: a black shape that grows out of the camera cutout to show what's going on, wherever the camera
 * is (a hole in the middle or to either side, a pill, a notch) and in every app. It's drawn by Zpic's accessibility
 * service, over everything, in a window only as big as the island, so it never takes a touch meant for the app below.
 * It reads nothing on screen: only what's playing (through notification access), new notifications, charging, the
 * sound mode and the torch. With nothing to show it's gone.
 */

/** What's playing. */
data class IslandMusic(
    val pkg: String, val title: String, val artist: String, val playing: Boolean, val art: Bitmap?,
    val position: Long, val at: Long, val speed: Float, val duration: Long,
) {
    fun progress(now: Long = SystemClock.elapsedRealtime()): Float =
        if (duration <= 0) 0f else ((position + if (playing) ((now - at) * speed).toLong() else 0L).toFloat() / duration).coerceIn(0f, 1f)
    fun elapsed(now: Long = SystemClock.elapsedRealtime()) = (progress(now) * duration).toLong()
}

/** Something that happened, shown for a moment. */
sealed interface IslandAlert {
    val id: Long
    data class Charging(val level: Int, override val id: Long = SystemClock.uptimeMillis()) : IslandAlert
    data class Ringer(val mode: Int, override val id: Long = SystemClock.uptimeMillis()) : IslandAlert
    data class Note(val app: String, val title: String, val text: String, val icon: Bitmap?, val note: ShelfNote?, val pkg: String, override val id: Long = SystemClock.uptimeMillis()) : IslandAlert
    data class LowBattery(val level: Int, override val id: Long = SystemClock.uptimeMillis()) : IslandAlert
    /** Headphones or a speaker connected, by its name. */
    data class Device(val name: String, override val id: Long = SystemClock.uptimeMillis()) : IslandAlert
    data class Dnd(val on: Boolean, override val id: Long = SystemClock.uptimeMillis()) : IslandAlert
}

/** The island's host inside the accessibility service: its window, what feeds it, and the settings that switch it. */
class IslandHost(private val service: AccessibilityService) {
    private val app get() = service.application as ZpicApp
    private val scope: CoroutineScope = MainScope()
    private val handler = Handler(Looper.getMainLooper())
    private val wm = service.getSystemService(WindowManager::class.java)

    val music = MutableStateFlow<IslandMusic?>(null)
    val torch = MutableStateFlow(false)
    val alert = MutableStateFlow<IslandAlert?>(null)
    /** Something going on live: a call, a timer or stopwatch (the phone's or Zpic's own), directions, a download. */
    val live = MutableStateFlow<LiveNote?>(null)
    /** Zpic's settings, which shape and size the island as they change. */
    val settings get() = app.settings.settings
    /** Asks the island to open its card (to try it from settings): the moment it was asked. */
    val opener = MutableStateFlow(0L)
    /** The cutout, the screen and whether the island can be shown at all (portrait, the status bar showing). */
    val frame = MutableStateFlow(Frame())

    data class Frame(
        val hole: IslandGeometry.Hole = IslandGeometry.Hole(0f, 0f, 0f, 0f), val screenW: Int = 0, val density: Float = 1f,
        val portrait: Boolean = true, val statusShown: Boolean = true,
    )

    private var view: ComposeView? = null
    private var pad: TouchPad? = null
    private var owner: OverlayOwner? = null
    private var params: WindowManager.LayoutParams? = null
    private var padParams: WindowManager.LayoutParams? = null
    private var sources: Job? = null
    /** A tap somewhere other than the island, while it's open or showing news: the moment it happened. */
    val outside = MutableStateFlow(0L)

    fun start() {
        scope.launch {
            app.settings.settings.map { it.island }.distinctUntilChanged().collect { on -> if (on) attach() else detach() }
        }
    }

    fun stop() { detach(); scope.cancel() }

    fun configChanged() { readFrame() }

    // ---------------------------------------------------------------- Windows

    /*
     * Two windows. The island is drawn in one that never moves: it sits at the screen's top-left corner, takes no
     * touches and only grows or shrinks to cover the island, so the island is drawn at fixed screen positions and can
     * never jump when a window moves a frame late. Touches go to a second, invisible window placed exactly over the
     * island, which hands them on to the first and hears about taps anywhere else, so an open island can close.
     */
    private fun attach() {
        if (view != null) return
        readFrame()
        val o = OverlayOwner().also { it.start(); owner = it }
        val v = ComposeView(service).apply {
            setViewTreeLifecycleOwner(o); setViewTreeSavedStateRegistryOwner(o)
            setContent { IslandUi(this@IslandHost) }
        }
        val cutout = if (Build.VERSION.SDK_INT >= 30) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        val p = WindowManager.LayoutParams(
            1, 1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 0; y = 0; layoutInDisplayCutoutMode = cutout; title = "Zpic island" }
        val t = TouchPad(service, onOutside = { outside.value = SystemClock.uptimeMillis() }) { e -> forward(e) }
        val tp = WindowManager.LayoutParams(
            1, 1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START; x = -10; y = -10; layoutInDisplayCutoutMode = cutout; title = "Zpic island touch" }
        runCatching { wm.addView(v, p) }.onFailure { o.stop(); owner = null; return }
        runCatching { wm.addView(t, tp) }.onFailure { runCatching { wm.removeView(v) }; o.stop(); owner = null; return }
        view = v; params = p; pad = t; padParams = tp
        (service as? LockService)?.watchWindows(true)
        sources = scope.launch { watch() }
        if (service.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) debugHook()
    }

    /** A touch on the island's touch window, handed to the island where it's drawn (the same place on screen). */
    private fun forward(e: android.view.MotionEvent) {
        val v = view ?: return; val tp = padParams ?: return; val p = params ?: return
        val c = android.view.MotionEvent.obtain(e)
        c.offsetLocation((tp.x - p.x).toFloat(), (tp.y - p.y).toFloat())
        v.dispatchTouchEvent(c)
        c.recycle()
    }

    private var testSession: android.media.session.MediaSession? = null

    /**
     * Debug builds only: lets the island be tried from a computer (adb shell am broadcast -a com.zpic.launcher.ISLAND
     * --es show note|music|charge|silent|stop), since a test runner restarting Zpic would stop the service it lives in.
     */
    private fun debugHook() {
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                when (i.getStringExtra("show")) {
                    "note" -> demo()
                    "charge" -> show(IslandAlert.Charging(i.getIntExtra("level", 64)))
                    "silent" -> show(IslandAlert.Ringer(AudioManager.RINGER_MODE_SILENT))
                    "low" -> show(IslandAlert.LowBattery(14))
                    "device" -> show(IslandAlert.Device("Pixel Buds Pro"))
                    "dnd" -> show(IslandAlert.Dnd(true))
                    "timer" -> live.value = LiveNote("t", service.packageName, LiveNote.Kind.Timer, "Timer", "Pasta", clock = System.currentTimeMillis() + 754_000, countDown = true)
                    "call" -> live.value = LiveNote("c", "com.android.dialer", LiveNote.Kind.Call, "Ana Ruiz", "Ongoing call", clock = System.currentTimeMillis() - 151_000)
                    "download" -> live.value = LiveNote("d", "com.android.providers.downloads", LiveNote.Kind.Progress, "Downloading", "holiday-photos.zip", progress = 62, max = 100)
                    "nolive" -> live.value = null
                    "vibrate" -> show(IslandAlert.Ringer(AudioManager.RINGER_MODE_VIBRATE))
                    "music" -> {
                        val ms = testSession ?: android.media.session.MediaSession(service, "zpic-island-test").also { testSession = it }
                        val art = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).also { b ->
                            android.graphics.Canvas(b).drawPaint(android.graphics.Paint().apply { shader = android.graphics.LinearGradient(0f, 0f, 200f, 200f, 0xFFFF6B3D.toInt(), 0xFF7A1CAC.toInt(), android.graphics.Shader.TileMode.CLAMP) })
                        }
                        ms.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, "Golden Hour").putString(MediaMetadata.METADATA_KEY_ARTIST, "The Test Band")
                            .putLong(MediaMetadata.METADATA_KEY_DURATION, 214_000).putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art).build())
                        ms.setPlaybackState(PlaybackState.Builder().setState(PlaybackState.STATE_PLAYING, 61_000, 1f)
                            .setActions(PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS).build())
                        ms.isActive = true
                    }
                    "stop" -> { testSession?.release(); testSession = null }
                    // A camera hole where the test phone has none: x and y of its middle and its size, px.
                    "hole" -> {
                        val d = frame.value.density
                        frame.value = frame.value.copy(hole = IslandGeometry.Hole(i.getFloatExtra("x", 540f), i.getFloatExtra("y", 22f * d), i.getFloatExtra("size", 30f * d), i.getFloatExtra("size", 30f * d)))
                    }
                    "realhole" -> readFrame()
                    "windows" -> android.util.Log.i("ZISLAND", "windows: " + runCatching { service.windows.joinToString { w -> "${w.type}:${w.title}:${android.graphics.Rect().also { w.getBoundsInScreen(it) }}" } }.getOrDefault("?"))
                }
            }
        }
        runCatching { ContextCompat.registerReceiver(service, r, IntentFilter("com.zpic.launcher.ISLAND"), ContextCompat.RECEIVER_EXPORTED) }
        receivers += r
    }

    /**
     * Which windows are on screen, from the accessibility service (their kinds and places, never their contents): the
     * status bar's window goes when an app hides it for a full-screen video or game, and the island steps aside.
     */
    fun windowsChanged(list: List<android.view.accessibility.AccessibilityWindowInfo>) {
        val statusId = service.resources.getIdentifier("status_bar_height", "dimen", "android")
        val status = if (statusId > 0) service.resources.getDimensionPixelSize(statusId) else 0
        val r = android.graphics.Rect()
        val shown = list.any { w ->
            w.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_SYSTEM && run { w.getBoundsInScreen(r); r.top <= 0 && r.height() in 1..(status * 2).coerceAtLeast(1) && r.width() >= frame.value.screenW * 9 / 10 }
        }
        if (shown != frame.value.statusShown) frame.value = frame.value.copy(statusShown = shown)
    }

    private fun detach() {
        (service as? LockService)?.watchWindows(false)
        frame.value = frame.value.copy(statusShown = true)
        sources?.cancel(); sources = null
        stopSources()
        view?.let { runCatching { wm.removeView(it) } }
        pad?.let { runCatching { wm.removeView(it) } }
        owner?.stop()
        view = null; owner = null; params = null; pad = null; padParams = null
        music.value = null; alert.value = null
        // A sample opened once from settings mustn't open the card by itself when the island is next switched on.
        opener.value = 0L
    }

    /**
     * Sizes the drawing window to reach [draw] (screen px; it stays at the top-left corner, so nothing drawn in it moves)
     * and puts the touch window exactly over [touch], or out of the way and untouchable for none. [watch]: hear about taps
     * anywhere else, while the island is open or showing news.
     */
    internal fun place(draw: IslandGeometry.Box?, touch: IslandGeometry.Box?, watch: Boolean) {
        val v = view ?: return; val p = params ?: return
        val w = draw?.let { (it.right + 4f).roundToInt().coerceIn(1, frame.value.screenW.coerceAtLeast(1)) } ?: 1
        val h = draw?.let { (it.bottom + 4f).roundToInt().coerceAtLeast(1) } ?: 1
        if (p.width != w || p.height != h) {
            if (w > p.width || h > p.height) grownAt = SystemClock.uptimeMillis()
            p.width = w; p.height = h; runCatching { wm.updateViewLayout(v, p) }
        }
        val t = pad ?: return; val tp = padParams ?: return
        val x: Int; val y: Int; val tw: Int; val th: Int
        if (touch == null) { x = -10; y = -10; tw = 1; th = 1 }
        else { x = (touch.left - 2f).toInt(); y = (touch.top - 2f).toInt(); tw = (touch.width + 4f).roundToInt().coerceAtLeast(1); th = (touch.height + 4f).roundToInt().coerceAtLeast(1) }
        var flags = if (touch != null) tp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv() else tp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        flags = if (touch != null && watch) flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH else flags and WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH.inv()
        if (tp.x == x && tp.y == y && tp.width == tw && tp.height == th && tp.flags == flags) return
        tp.x = x; tp.y = y; tp.width = tw; tp.height = th; tp.flags = flags
        runCatching { wm.updateViewLayout(t, tp) }
    }

    /**
     * When the drawing window was last made bigger. The window manager applies a new size a frame or two later, so an
     * island about to grow into it waits that long, or its edge would be cut off for a frame.
     */
    internal var grownAt = 0L
        private set

    private fun readFrame() {
        val metrics = service.resources.displayMetrics
        val statusId = service.resources.getIdentifier("status_bar_height", "dimen", "android")
        val status = if (statusId > 0) service.resources.getDimensionPixelSize(statusId) else (24 * metrics.density).toInt()
        @Suppress("DEPRECATION") val display = wm.defaultDisplay
        val rects = runCatching { display.cutout?.boundingRects.orEmpty().map { intArrayOf(it.left, it.top, it.right, it.bottom) } }.getOrDefault(emptyList())
        val size = android.graphics.Point().also { @Suppress("DEPRECATION") display.getRealSize(it) }
        frame.value = frame.value.copy(
            hole = IslandGeometry.hole(size.x, status, rects), screenW = size.x, density = metrics.density, portrait = size.y >= size.x,
        )
    }

    // ---------------------------------------------------------------- What feeds it

    private val mediaListener = MediaSessionManager.OnActiveSessionsChangedListener { list -> track(list.orEmpty()) }
    private val controllers = mutableMapOf<MediaController, MediaController.Callback>()
    private var mediaOn = false
    private var lastArtKey: String? = null
    private var lastArt: Bitmap? = null
    private var pausedSince = 0L
    private val receivers = mutableListOf<BroadcastReceiver>()
    private var torchCb: CameraManager.TorchCallback? = null
    private var audioCb: android.media.AudioDeviceCallback? = null
    private var hideAlert: Runnable? = null
    /** Whether the torch is on, whatever the settings say; shown only while Sound, devices and torch is on. */
    private var torchOn = false
    /** Ticks to make the live activity be looked at again (Zpic's timer ending). */
    private val liveTick = MutableStateFlow(0L)
    private val timerEnd = Runnable { liveTick.value = SystemClock.uptimeMillis() }

    private suspend fun watch() {
        startMusic()
        startSignals()
        // Switching music or the torch off (or on) in settings shows at once, not at the player's or torch's next change.
        scope.launch { app.settings.settings.map { it.islandMusic }.distinctUntilChanged().collect { refreshMusic() } }
        scope.launch { app.settings.settings.map { it.islandSound }.distinctUntilChanged().collect { on -> torch.value = torchOn && on } }
        // Live: the phone's own ongoing calls, clocks, directions and downloads, and Zpic's own running timer or stopwatch.
        scope.launch {
            kotlinx.coroutines.flow.combine(DotsService.ongoing, app.settings.settings, liveTick) { notes, s, _ -> notes to s }.collect { (notes, s) ->
                if (!s.islandLive) { realLive = null; if (demoLive == null) live.value = null; return@collect }
                val now = System.currentTimeMillis()
                val zpic = com.zpic.launcher.data.gridOf(s).firstNotNullOfOrNull { c ->
                    if (c.kind != com.zpic.launcher.data.HomeKind.Timer) return@firstNotNullOfOrNull null
                    val end = c.opts["end"]?.toLongOrNull()?.takeIf { it > now }
                    val start = c.opts["start"]?.toLongOrNull()
                    when {
                        end != null -> LiveNote("zpic-timer-${c.id}", service.packageName, LiveNote.Kind.Timer, "Timer", "", clock = end, countDown = true)
                        start != null -> LiveNote("zpic-watch-${c.id}", service.packageName, LiveNote.Kind.Timer, "Stopwatch", "", clock = start - (c.opts["acc"]?.toLongOrNull() ?: 0L))
                        else -> null
                    }
                }
                fun wanted(k: LiveNote.Kind) = when (k) {
                    LiveNote.Kind.Call -> s.islandCalls; LiveNote.Kind.Timer -> s.islandTimers
                    LiveNote.Kind.Navigation -> s.islandDirections; LiveNote.Kind.Progress -> s.islandDownloads
                }
                // Zpic's own timer ending is looked at again the moment it ends, so it doesn't sit there reading 0:00.
                handler.removeCallbacks(timerEnd)
                zpic?.takeIf { it.countDown }?.clock?.let { end -> handler.postDelayed(timerEnd, (end - now).coerceAtLeast(0L) + 300L) }
                val shown = notes.filter { wanted(it.kind) }
                realLive = shown.firstOrNull { it.kind == LiveNote.Kind.Call } ?: shown.firstOrNull { it.kind == LiveNote.Kind.Timer } ?: zpic?.takeIf { s.islandTimers } ?: shown.firstOrNull()
                if (demoLive == null) live.value = realLive
            }
        }
        // New notifications: compared with what was already there, so opening the island doesn't replay old ones. Each is
        // known by its key and when it was posted, so a chat's next message (the same notification, posted again) is news.
        // While notification access is reconnecting nothing counts: its first full list is what was already there.
        var known: Set<String>? = null
        kotlinx.coroutines.flow.combine(DotsService.waiting, DotsService.connected) { l, c -> l to c }.collect { (list, connected) ->
            if (!mediaOn) startMusic()
            if (!connected) { known = null; return@collect }
            val notes = list.flatMap { w -> w.notes.map { w.packageName to it } }
            fun id(n: ShelfNote) = n.key + "@" + n.time
            val keys = notes.map { id(it.second) }.toSet()
            val before = known
            known = keys
            if (before == null || !app.settings.settings.value.islandAlerts) return@collect
            // Only notifications made to be heard: a silent or minimised one stays in the panel and the shelf.
            val fresh = notes.filter { id(it.second) !in before && it.second.loud }.maxByOrNull { it.second.time } ?: return@collect
            val (pkg, n) = fresh
            val pm = service.packageManager
            val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
            val icon = runCatching { pm.getApplicationIcon(pkg).let { d -> android.graphics.Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).also { b -> d.setBounds(0, 0, 96, 96); d.draw(android.graphics.Canvas(b)) } } }.getOrNull()
            show(IslandAlert.Note(label, n.title.ifBlank { label }, n.text, icon, n, pkg))
        }
    }

    fun show(a: IslandAlert) {
        alert.value = a
        hideAlert?.let { handler.removeCallbacks(it) }
        val r = Runnable { if (alert.value?.id == a.id) alert.value = null }
        hideAlert = r
        val ms = app.settings.settings.value.islandAlertMs.coerceIn(1500, 10_000).toLong()
        // News with words to read stays the whole time; a single word, a little less.
        handler.postDelayed(r, when (a) { is IslandAlert.Note -> ms; is IslandAlert.Charging, is IslandAlert.LowBattery, is IslandAlert.Device -> ms * 3 / 4; is IslandAlert.Ringer, is IslandAlert.Dnd -> (ms / 2).coerceAtLeast(1500L) })
    }

    fun dismissAlert() { hideAlert?.let { handler.removeCallbacks(it) }; alert.value = null }

    private var demoLive: LiveNote? = null
    /** What's really going on live, kept while a sample shows in its place. */
    private var realLive: LiveNote? = null

    /** A sample, so the island can be tried from Zpic's settings: a notification, music, a timer or charging. */
    fun demo(kind: String = "note") {
        when (kind) {
            "music" -> {
                music.value = IslandMusic(service.packageName, "Golden Hour", "A sample track", true, null, 61_000, SystemClock.elapsedRealtime(), 1f, 214_000)
                opener.value = SystemClock.uptimeMillis()
                handler.removeCallbacks(graceEnd)
                handler.postDelayed({ refreshMusic() }, 9000)
            }
            "timer" -> {
                val l = LiveNote("zpic-demo", service.packageName, LiveNote.Kind.Timer, "Timer", "A sample timer", clock = System.currentTimeMillis() + 4 * 60_000 + 59_000, countDown = true)
                demoLive = l; live.value = l
                handler.postDelayed({ if (demoLive === l) { demoLive = null; live.value = realLive } }, 9000)
            }
            "charge" -> {
                val b = service.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                show(IslandAlert.Charging(b?.let { it.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, 0) * 100 / it.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1) } ?: 64))
            }
            else -> show(IslandAlert.Note("Zpic", "This is your island", "New notifications, music, charging and more show here, then it tucks away.", null, null, service.packageName))
        }
    }

    private fun startMusic() {
        val msm = service.getSystemService(MediaSessionManager::class.java) ?: return
        val comp = ComponentName(service, DotsService::class.java)
        runCatching {
            msm.addOnActiveSessionsChangedListener(mediaListener, comp, handler)
            track(msm.getActiveSessions(comp))
            mediaOn = true
        }
    }

    private fun track(list: List<MediaController>) {
        controllers.forEach { (c, cb) -> runCatching { c.unregisterCallback(cb) } }
        controllers.clear()
        for (c in list) {
            val cb = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) = refreshMusic()
                override fun onMetadataChanged(metadata: MediaMetadata?) = refreshMusic()
                override fun onSessionDestroyed() = refreshMusic()
            }
            runCatching { c.registerCallback(cb, handler); controllers[c] = cb }
        }
        refreshMusic()
    }

    private val graceEnd = Runnable { refreshMusic() }

    private fun refreshMusic() {
        if (!app.settings.settings.value.islandMusic) { music.value = null; return }
        val active = setOf(PlaybackState.STATE_PLAYING, PlaybackState.STATE_BUFFERING, PlaybackState.STATE_CONNECTING)
        fun titled(c: MediaController) = !c.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank()
        val list = controllers.keys.toList()
        val c = list.firstOrNull { it.playbackState?.state in active && titled(it) } ?: list.firstOrNull { titled(it) && it.playbackState?.state == PlaybackState.STATE_PAUSED }
        if (c == null) { music.value = null; return }
        val playing = c.playbackState?.state in active
        // Paused, it stays a little while (so pausing from the island doesn't make it vanish under the finger), then goes.
        if (playing) pausedSince = 0L
        else {
            if (pausedSince == 0L) pausedSince = SystemClock.elapsedRealtime()
            val left = 20_000L - (SystemClock.elapsedRealtime() - pausedSince)
            handler.removeCallbacks(graceEnd)
            if (left <= 0) { music.value = null; return }
            handler.postDelayed(graceEnd, left + 50)
        }
        val md = c.metadata
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: ""
        val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: ""
        // The cover is looked at again whenever the app gives a new one: many apps send the title first and the picture a
        // moment later, and two tracks can share a title and artist.
        val raw = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val key = c.packageName + title + artist + "#" + (raw?.let { System.identityHashCode(it).toString() + ":" + it.generationId } ?: "none")
        if (key != lastArtKey) {
            lastArtKey = key
            lastArt = raw?.let { b ->
                val side = maxOf(b.width, b.height).coerceAtLeast(1); val f = 192f / side
                runCatching { Bitmap.createScaledBitmap(b, (b.width * f).toInt().coerceAtLeast(1), (b.height * f).toInt().coerceAtLeast(1), true) }.getOrNull()
            }
        }
        val ps = c.playbackState
        music.value = IslandMusic(
            c.packageName, title, artist, playing, lastArt, ps?.position ?: 0, ps?.lastPositionUpdateTime ?: 0,
            ps?.playbackSpeed?.takeIf { it > 0f } ?: 1f, md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0,
        )
    }

    internal fun control(action: (MediaController.TransportControls) -> Unit) {
        val m = music.value ?: return
        controllers.keys.firstOrNull { it.packageName == m.pkg }?.let { runCatching { action(it.transportControls) } }
    }

    internal fun openApp(pkg: String) {
        service.packageManager.getLaunchIntentForPackage(pkg)?.let { SystemActions.start(service, it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    internal fun openNote(a: IslandAlert.Note) {
        dismissAlert()
        val n = a.note
        if (n == null || !DotsService.open(service, n)) openApp(a.pkg)
    }

    internal fun openLive(l: LiveNote) {
        val sent = l.action?.let { a -> runCatching {
            val o = android.app.ActivityOptions.makeBasic()
            if (Build.VERSION.SDK_INT >= 34) @Suppress("DEPRECATION") o.setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            a.send(service, 0, null, null, null, null, o.toBundle())
        }.isSuccess } == true
        if (!sent) openApp(l.pkg)
    }

    internal fun torchOff() {
        val cm = service.getSystemService(CameraManager::class.java) ?: return
        runCatching { cm.cameraIdList.forEach { id -> runCatching { cm.setTorchMode(id, false) } } }
    }

    private fun startSignals() {
        val armedAt = SystemClock.uptimeMillis()
        fun receiver(vararg actions: String, on: (Intent) -> Unit) {
            val r = object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) {
                    // A sticky broadcast replays as it's registered: that's not news.
                    if (isInitialStickyBroadcast || SystemClock.uptimeMillis() - armedAt < 800) return
                    on(i)
                }
            }
            runCatching { ContextCompat.registerReceiver(service, r, IntentFilter().apply { actions.forEach { addAction(it) } }, ContextCompat.RECEIVER_EXPORTED) }
            receivers += r
        }
        receiver(Intent.ACTION_POWER_CONNECTED) {
            if (!app.settings.settings.value.islandCharging) return@receiver
            val b = service.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = b?.let { it.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, 0) * 100 / it.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1) } ?: 0
            show(IslandAlert.Charging(level))
        }
        receiver(Intent.ACTION_BATTERY_LOW) {
            if (!app.settings.settings.value.islandCharging) return@receiver
            val b = service.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            show(IslandAlert.LowBattery(b?.let { it.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, 0) * 100 / it.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1) } ?: 15))
        }
        receiver(android.app.NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED) {
            if (!app.settings.settings.value.islandSound) return@receiver
            val f = service.getSystemService(android.app.NotificationManager::class.java)?.currentInterruptionFilter ?: return@receiver
            show(IslandAlert.Dnd(f != android.app.NotificationManager.INTERRUPTION_FILTER_ALL))
        }
        // Headphones and speakers, by name, as they connect: no permission, only the audio system's own list.
        val am = service.getSystemService(AudioManager::class.java)
        val kinds = setOf(android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES, android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET, android.media.AudioDeviceInfo.TYPE_USB_HEADSET) +
            (if (Build.VERSION.SDK_INT >= 31) setOf(android.media.AudioDeviceInfo.TYPE_BLE_HEADSET, android.media.AudioDeviceInfo.TYPE_BLE_SPEAKER) else emptySet())
        val devices = object : android.media.AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out android.media.AudioDeviceInfo>) {
                if (SystemClock.uptimeMillis() - armedAt < 1500 || !app.settings.settings.value.islandSound) return
                val d = added.firstOrNull { it.isSink && it.type in kinds } ?: return
                show(IslandAlert.Device(d.productName?.toString()?.takeIf { it.isNotBlank() && it != android.os.Build.MODEL } ?: if (d.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP) "Bluetooth audio" else "Headphones"))
            }
        }
        runCatching { am?.registerAudioDeviceCallback(devices, handler); audioCb = devices }
        receiver(AudioManager.RINGER_MODE_CHANGED_ACTION) { i ->
            if (app.settings.settings.value.islandSound) show(IslandAlert.Ringer(i.getIntExtra(AudioManager.EXTRA_RINGER_MODE, AudioManager.RINGER_MODE_NORMAL)))
        }
        val cm = service.getSystemService(CameraManager::class.java)
        val cb = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                torchOn = enabled
                torch.value = enabled && app.settings.settings.value.islandSound
            }
        }
        runCatching { cm?.registerTorchCallback(cb, handler); torchCb = cb }
    }

    private fun stopSources() {
        val msm = service.getSystemService(MediaSessionManager::class.java)
        runCatching { msm?.removeOnActiveSessionsChangedListener(mediaListener) }
        controllers.forEach { (c, cb) -> runCatching { c.unregisterCallback(cb) } }
        controllers.clear(); mediaOn = false
        receivers.forEach { runCatching { service.unregisterReceiver(it) } }
        receivers.clear()
        torchCb?.let { cb -> runCatching { service.getSystemService(CameraManager::class.java)?.unregisterTorchCallback(cb) } }
        torchCb = null; torch.value = false
        audioCb?.let { cb -> runCatching { service.getSystemService(AudioManager::class.java)?.unregisterAudioDeviceCallback(cb) } }; audioCb = null
        live.value = null
        handler.removeCallbacksAndMessages(null)
    }
}

/** A lifecycle for the overlay's Compose content, which has no activity to borrow one from. */
private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
    fun start() { saved.performAttach(); saved.performRestore(null); registry.currentState = Lifecycle.State.RESUMED }
    fun stop() { registry.currentState = Lifecycle.State.DESTROYED }
}

/** The island's invisible touch window: hands each touch on, and says when a tap lands anywhere else. */
@android.annotation.SuppressLint("ViewConstructor", "ClickableViewAccessibility")
private class TouchPad(context: Context, private val onOutside: () -> Unit, private val onTouch: (android.view.MotionEvent) -> Unit) : android.view.View(context) {
    override fun onTouchEvent(e: android.view.MotionEvent): Boolean {
        if (e.actionMasked == android.view.MotionEvent.ACTION_OUTSIDE) { onOutside(); return true }
        onTouch(e)
        return true
    }
}

// ---------------------------------------------------------------- What it looks like

/** The island's forms: tucked around the hole, wide for a moment's news, or open as a card. */
private enum class Form { Gone, Compact, Wide, Card }

/*
 * Springs that move and stop, with at most one small overshoot. Opening, the island spreads sideways a touch ahead of
 * dropping down. Closing, every edge draws in on one even spring with no overshoot: lifting first and drawing in after,
 * on two springs, read as a stutter halfway.
 */
private fun <T> spread() = spring<T>(dampingRatio = .82f, stiffness = 420f)
private fun <T> drop() = spring<T>(dampingRatio = .88f, stiffness = 300f)
private fun <T> close() = spring<T>(dampingRatio = 1f, stiffness = 460f)

/** What the island's content is drawn in on what's behind it: text, accent, what reads on the accent, a faint well. */
@androidx.compose.runtime.Immutable
private data class Ink(val text: Color, val accent: Color, val onAccent: Color, val well: Color)

private val LocalInk = androidx.compose.runtime.staticCompositionLocalOf { Ink(Color.White, Color(0xFFB4C5FF), Color.Black, Color.White.copy(alpha = .1f)) }

/** The island's colours: its pill round the camera, its open card, and the ink on each. */
private data class Look(val scheme: ColorScheme, val pill: Color, val card: Color, val pillInk: Ink, val cardInk: Ink)

/**
 * Zpic's theme, light or dark, when the island follows it; else black with the phone's own colours. Round the camera
 * it's always dark (in a light theme, the theme's darkest tone) so the lens disappears into it.
 */
@Composable
private fun rememberLook(s: com.zpic.launcher.data.Settings): Look {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    if (!s.islandTheme) {
        val scheme = remember { if (Build.VERSION.SDK_INT >= 31) dynamicDarkColorScheme(ctx) else darkColorScheme() }
        val ink = Ink(Color.White, scheme.primary, scheme.onPrimary, Color.White.copy(alpha = .1f))
        return remember(scheme) { Look(scheme, Color.Black, Color.Black, ink, ink) }
    }
    val dark = com.zpic.launcher.ui.isZpicDark(s)
    val scheme = com.zpic.launcher.ui.rememberZpicScheme(s, dark)
    return remember(scheme, dark, s.pureBlack) {
        if (dark) {
            val ink = Ink(scheme.onSurface, scheme.primary, scheme.onPrimary, scheme.onSurface.copy(alpha = .1f))
            val pill = if (s.pureBlack) Color.Black else androidx.compose.ui.graphics.lerp(Color.Black, scheme.surfaceContainerLowest, .6f)
            // Raised a step above the theme's surfaces, so the card stands apart from Zpic's own screens behind it.
            Look(scheme, pill, scheme.surfaceContainerHighest, ink, ink)
        } else Look(
            scheme, scheme.inverseSurface, scheme.surfaceContainerLow,
            Ink(scheme.inverseOnSurface, scheme.inversePrimary, scheme.inverseSurface, scheme.inverseOnSurface.copy(alpha = .12f)),
            Ink(scheme.onSurface, scheme.primary, scheme.onPrimary, scheme.onSurface.copy(alpha = .07f)),
        )
    }
}

/** The island's outline at the place on screen it has reached. */
private data class Outline(val l: Float, val t: Float, val r: Float, val b: Float, val c: Float) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density) =
        androidx.compose.ui.graphics.Outline.Rounded(androidx.compose.ui.geometry.RoundRect(l, t, maxOf(l, r), maxOf(t, b), androidx.compose.ui.geometry.CornerRadius(c)))
}

@Composable
private fun IslandUi(host: IslandHost) {
    val view = androidx.compose.ui.platform.LocalView.current
    val music by host.music.collectAsState()
    val torch by host.torch.collectAsState()
    val alert by host.alert.collectAsState()
    val live by host.live.collectAsState()
    val raw by host.frame.collectAsState()
    val s by host.settings.collectAsState()
    val look = rememberLook(s)
    var open by remember { mutableStateOf(false) }
    var touchedAt by remember { mutableStateOf(0L) }
    // Asked to open (a sample from settings).
    val asked by host.opener.collectAsState()
    LaunchedEffect(asked) { if (asked > 0L) { open = true; touchedAt = SystemClock.uptimeMillis() } }
    // Nothing left to open: the card closes.
    LaunchedEffect(music == null && live == null) { if (music == null && live == null) open = false }
    // Open, it closes by itself once left alone a while.
    LaunchedEffect(open, touchedAt, s.islandCloseMs) { if (open) { delay(s.islandCloseMs.coerceIn(2000, 30_000).toLong()); open = false } }
    // A tap anywhere else closes the card and puts news away, as tapping outside any popup does.
    LaunchedEffect(Unit) {
        var seen = host.outside.value
        host.outside.collect { at -> if (at != seen) { seen = at; open = false; host.dismissAlert() } }
    }
    // A light tap as news arrives.
    LaunchedEffect(alert?.id) {
        if (alert != null && s.islandHaptic) view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) android.view.HapticFeedbackConstants.CONFIRM else android.view.HapticFeedbackConstants.KEYBOARD_TAP)
    }

    val d = raw.density
    // Where the camera is, moved as set so the island can sit exactly round the lens.
    val f = raw.copy(hole = raw.hole.copy(cx = raw.hole.cx + s.islandNudgeX * d, cy = raw.hole.cy + s.islandNudgeY * d))
    val scale = s.islandSize.coerceIn(.7f, 1.4f)
    val h = IslandGeometry.height(f.hole, d, scale)
    val rowTop = f.hole.cy - h / 2f
    val density = LocalDensity.current
    // Text on the pill is sized by the pill, not by the phone's text size: the pill can't grow taller to fit bigger text.
    val rowStyle = with(density) { androidx.compose.ui.text.TextStyle(fontSize = (h * .44f).coerceIn(11f * d, 17f * d).toDp().toSp(), fontWeight = FontWeight.SemiBold) }
    // A moment's word, measured, so the island is as long as it needs and no longer.
    val word = when (val al = alert) {
        is IslandAlert.Charging -> "${al.level}%"
        is IslandAlert.LowBattery -> "${al.level}%"
        is IslandAlert.Device -> al.name
        is IslandAlert.Dnd -> if (al.on) "Do not disturb" else "Alerts on"
        is IslandAlert.Ringer -> when (al.mode) { AudioManager.RINGER_MODE_SILENT -> "Silent"; AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"; else -> "Sound on" }
        else -> ""
    }
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    fun measure(t: String) = if (t.isEmpty()) 0f else measurer.measure(t, rowStyle, maxLines = 1).size.width.toFloat()
    val wordW = remember(word, rowStyle) { measure(word) }
    // How much room the screen leaves past the hole for what follows [lead] px of something else: beside a wide notch
    // or a hole near the edge there may be little, and nothing may run past the island's end.
    val half = IslandGeometry.half(f.hole, d, h)
    fun room(lead: Float) = when (IslandGeometry.side(f.hole, f.screenW)) {
        IslandGeometry.Side.Center -> f.screenW - 6f * d - (f.hole.cx + half)
        IslandGeometry.Side.Left -> f.screenW - 6f * d - (f.hole.cx + half) - lead
        IslandGeometry.Side.Right -> f.hole.cx - half - 6f * d - lead
    }.coerceAtLeast(h)
    // Never wider than there's room for; the word then ends in an ellipsis.
    val wideTrail = (wordW + h * .75f).coerceIn(h * 1.2f, f.screenW * .62f).coerceAtMost(room(h * 1.15f))
    // A running clock gets room for its longest reading, so its digits never run past the island's end. Looked at every
    // second (the reading itself ticks further down, where this didn't see it pass an hour); it changes only on the hour.
    val long by produceState((live?.reading()?.length ?: 0) > 5, live) {
        while (true) { value = (live?.reading()?.length ?: 0) > 5; if (live?.clock == null) break; delay(1000) }
    }
    val clockW = remember(live?.clock != null, long, rowStyle, h, half) { (if (live?.clock != null) measure(if (long) "8:88:88" else "88:88") + h * .55f else h * .95f).coerceAtMost(room(h * .95f)) }
    val visible = f.portrait && (f.statusShown || s.islandFullScreen) && f.screenW > 0
    val form = when {
        !visible -> Form.Gone
        alert is IslandAlert.Note -> Form.Card
        alert != null -> Form.Wide
        open && (live != null || music != null) -> Form.Card
        live != null || music != null || torch -> Form.Compact
        else -> Form.Gone
    }
    // The open card is as tall as what's in it, measured; until it has been, about that tall.
    val heights = remember { androidx.compose.runtime.mutableStateMapOf<String, Float>() }
    val cardKind = when { alert is IslandAlert.Note -> "note"; live != null -> "live"; else -> "music" }
    val guess = when (cardKind) { "note" -> 92f; "live" -> if (music != null) 300f else 124f; else -> 190f } * d
    val cardBox = IslandGeometry.card(f.hole, f.screenW, d, ((heights[cardKind] ?: guess) - h).coerceAtLeast(36f * d), s.islandCardWidth.coerceIn(240, 480) * d, scale)
    // Gone, it has shrunk into the camera itself.
    val dot = IslandGeometry.compact(f.hole, f.screenW, d, 0f, 0f, scale).let { b ->
        val r = minOf(f.hole.w, f.hole.h).coerceAtLeast(2f * d) / 2f
        IslandGeometry.Box(f.hole.cx - r, b.top + b.height / 2f - r, f.hole.cx + r, b.top + b.height / 2f + r)
    }
    val target = when (form) {
        Form.Gone -> dot
        Form.Compact -> when {
            live != null -> IslandGeometry.compact(f.hole, f.screenW, d, h * .95f, clockW, scale)
            else -> IslandGeometry.compact(f.hole, f.screenW, d, if (music != null) h * .95f else 0f, if (music != null || torch) h * .95f else 0f, scale)
        }
        Form.Wide -> IslandGeometry.compact(f.hole, f.screenW, d, h * 1.15f, wideTrail, scale)
        Form.Card -> cardBox
    }
    val corner = if (form == Form.Card) minOf(28f * d, target.height / 2f) else target.height / 2f
    val l = remember { Animatable(dot.left) }; val t = remember { Animatable(dot.top) }
    val r = remember { Animatable(dot.right) }; val b = remember { Animatable(dot.bottom) }
    val c = remember { Animatable(dot.height / 2f) }
    val a = remember { Animatable(0f) }
    var from by remember { mutableStateOf(dot) }
    var settled by remember { mutableStateOf(true) }
    /** Where the last animation was going: settled means settled there, not at a target that has just changed. */
    var goal by remember { mutableStateOf(dot) }
    LaunchedEffect(target, corner, form) {
        // Back from nothing, it always grows out of the camera, wherever it was when it went.
        if (form != Form.Gone && a.value < .02f) { l.snapTo(dot.left); t.snapTo(dot.top); r.snapTo(dot.right); b.snapTo(dot.bottom); c.snapTo(dot.height / 2f) }
        from = IslandGeometry.Box(l.value, t.value, r.value, b.value)
        goal = target
        settled = false
        // The drawing window grows first and the island after it, a frame or two later, so it's never cut off. Closing,
        // the window stays as it is until the island has drawn in, so it starts at once.
        if (SystemClock.uptimeMillis() - host.grownAt < 120) repeat(2) { androidx.compose.runtime.withFrameNanos { } }
        val growing = target.width * target.height >= from.width * from.height
        val across = if (growing) spread<Float>() else close()
        val down = if (growing) drop<Float>() else close()
        kotlinx.coroutines.coroutineScope {
            launch { l.animateTo(target.left, across) }; launch { r.animateTo(target.right, across) }
            launch { t.animateTo(target.top, down) }; launch { b.animateTo(target.bottom, down) }
            launch { c.animateTo(corner, down) }
            if (form == Form.Gone) launch { delay(120); a.animateTo(0f, tween(180)) } else launch { a.animateTo(1f, tween(120)) }
        }
        // The drawing window is trimmed to the island only once it has been still a moment: resizing a window as the
        // last frames of a close are drawn could show as a hitch at the very end.
        delay(400)
        settled = true
    }
    // The drawing window reaches as far as the island goes; touches only where it rests. As the target changes it still
    // covers where the island is now: trimmed straight to a smaller target, it cut the open card down to the pill for a
    // frame as it began to close, the stutter seen on closing.
    val still = settled && goal == target
    val reach = when {
        still -> if (form == Form.Gone) null else target
        settled -> goal.union(target)
        else -> from.union(target)
    }
    val glowPad = 3f * d
    SideEffect {
        host.place(
            reach?.let { IslandGeometry.Box(it.left - glowPad, it.top - glowPad, it.right + glowPad, it.bottom + glowPad) },
            target.takeIf { form != Form.Gone }, watch = form == Form.Card || form == Form.Wide,
        )
    }
    // Closing, it turns back to the pill's colour quickly: a light card fading to the dark pill over the whole close
    // looked washed-out grey halfway (seen frame by frame).
    val ground = androidx.compose.animation.animateColorAsState(if (form == Form.Card) look.card else look.pill, if (form == Form.Card) tween(280) else tween(120), label = "ground")
    // News arriving lights the island's rim for a moment, in its colour.
    val glow = remember { Animatable(0f) }
    val glowColor = when (alert) { is IslandAlert.Charging -> Color(0xFF7BE08A); is IslandAlert.LowBattery -> Color(0xFFFF6B6B); else -> look.pillInk.accent }
    LaunchedEffect(alert?.id) {
        if (alert == null) return@LaunchedEffect
        glow.snapTo(0f); delay(160)
        glow.animateTo(1f, tween(240)); glow.animateTo(0f, tween(1100, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }

    MaterialTheme(colorScheme = look.scheme) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = a.value; clip = true; shape = Outline(l.value, t.value, r.value, b.value, c.value) }
                .drawBehind { drawRect(ground.value) }
                .drawWithContent {
                    drawContent()
                    val g = glow.value
                    if (g > 0f) {
                        val w = 1.6f * d
                        drawRoundRect(
                            glowColor.copy(alpha = g * .9f), Offset(l.value + w / 2f, t.value + w / 2f),
                            androidx.compose.ui.geometry.Size((r.value - l.value - w).coerceAtLeast(0f), (b.value - t.value - w).coerceAtLeast(0f)),
                            androidx.compose.ui.geometry.CornerRadius((c.value - w / 2f).coerceAtLeast(0f)), style = Stroke(w),
                        )
                    }
                }
                .pointerInput(form, music, torch, alert, live, s.islandTapOpensApp) {
                    detectTapGestures(
                        onTap = {
                            touchedAt = SystemClock.uptimeMillis()
                            val al = alert
                            when {
                                al is IslandAlert.Note -> host.openNote(al)
                                al != null -> host.dismissAlert()
                                form == Form.Compact && (live != null || music != null) ->
                                    if (s.islandTapOpensApp) live?.let { host.openLive(it) } ?: music?.let { host.openApp(it.pkg) } else open = true
                                form == Form.Card && live != null -> { open = false; host.openLive(live!!) }
                                form == Form.Compact && torch -> host.torchOff()
                            }
                        },
                        onLongPress = { live?.let { host.openLive(it) } ?: music?.let { host.openApp(it.pkg) } },
                    )
                }
                // Up puts it away; down on the compact island opens its card.
                .pointerInput(form, music != null, live != null) {
                    var total = 0f; var done = false
                    detectVerticalDragGestures(onDragStart = { total = 0f; done = false }) { change, dy ->
                        total += dy
                        if (done) return@detectVerticalDragGestures
                        if (total < -10.dp.toPx()) { done = true; change.consume(); open = false; host.dismissAlert() }
                        else if (total > 10.dp.toPx() && form == Form.Compact && (music != null || live != null)) { done = true; change.consume(); touchedAt = SystemClock.uptimeMillis(); open = true }
                    }
                },
        ) {
            AnimatedContent(
                Triple(form, alert?.id ?: 0L, cardKind), Modifier.fillMaxSize(), label = "island",
                transitionSpec = { fadeIn(tween(160, delayMillis = 60)) togetherWith fadeOut(tween(110)) using null },
            ) { (sh, _, kind) ->
              // A plain box between: the transition hands its content the whole window as its smallest size, which made
              // the card's content as wide as the window instead of the card.
              Box(Modifier.fillMaxSize()) {
                val rowH = with(density) { h.toDp() }
                val holeX = f.hole.cx
                // What sits on the pill: one row, laid out across the screen at the camera's height.
                @Composable fun row(content: @Composable () -> Unit) = androidx.compose.runtime.CompositionLocalProvider(LocalInk provides look.pillInk) {
                    Box(Modifier.offset { IntOffset(0, rowTop.roundToInt()) }.fillMaxWidth().height(rowH)) { content() }
                }
                when (sh) {
                    Form.Gone -> Box(Modifier.fillMaxSize())
                    Form.Compact -> row { live?.let { LiveCompact(it, f, holeX, h, rowH, clockW, rowStyle) } ?: Compact(music, torch, f, holeX, h, rowH) }
                    Form.Wide -> row {
                        when (val al = alert) {
                            is IslandAlert.Charging -> Wide(null, word, f, holeX, h, rowH, wideTrail, rowStyle, tint = Color(0xFF7BE08A), battery = al.level)
                            is IslandAlert.Ringer -> {
                                val icon = when (al.mode) { AudioManager.RINGER_MODE_SILENT -> Icons.Outlined.VolumeOff; AudioManager.RINGER_MODE_VIBRATE -> Icons.Outlined.Vibration; else -> Icons.Outlined.VolumeUp }
                                Wide(icon, word, f, holeX, h, rowH, wideTrail, rowStyle)
                            }
                            is IslandAlert.LowBattery -> Wide(null, word, f, holeX, h, rowH, wideTrail, rowStyle, tint = Color(0xFFFF6B6B), battery = al.level)
                            is IslandAlert.Device -> Wide(Icons.Outlined.Headphones, word, f, holeX, h, rowH, wideTrail, rowStyle)
                            is IslandAlert.Dnd -> Wide(if (al.on) Icons.Outlined.DoNotDisturbOn else Icons.Outlined.DoNotDisturbOff, word, f, holeX, h, rowH, wideTrail, rowStyle)
                            else -> Box(Modifier.fillMaxSize())
                        }
                    }
                    // Laid out at its natural height and its final width (the island grows round it, uncovering it), its
                    // text no bigger than fits a card.
                    Form.Card -> androidx.compose.runtime.CompositionLocalProvider(
                        LocalDensity provides androidx.compose.ui.unit.Density(density.density, density.fontScale.coerceAtMost(1.3f)),
                        LocalInk provides look.cardInk,
                    ) {
                        Box(
                            Modifier.offset { IntOffset(cardBox.left.roundToInt(), rowTop.roundToInt()) }
                                .width(with(density) { cardBox.width.toDp() })
                                .wrapContentHeight(Alignment.Top, unbounded = true)
                                .onSizeChanged { if (it.height > 0) heights[kind] = it.height.toFloat() },
                        ) {
                            when (val al = alert) {
                                is IslandAlert.Note -> NoteCard(al, rowH)
                                // With something live and music both going, the live card and the player under it: music's
                                // controls were out of reach for as long as a call, directions or a timer lasted.
                                else -> live?.takeIf { kind == "live" }?.let { l ->
                                    Column {
                                        LiveCard(l, rowH)
                                        music?.let { MusicCard(it, host, 0.dp) { touchedAt = SystemClock.uptimeMillis() } }
                                    }
                                } ?: music?.let { MusicCard(it, host, rowH) { touchedAt = SystemClock.uptimeMillis() } }
                            }
                        }
                    }
                }
              }
            }
        }
    }
}

/**
 * Content arriving on the island: a card's parts come into focus, from a soft blur and a little smaller to sharp and full
 * size, [order] steps after the island starts to grow, one after another; what sits on the pill fades and settles in.
 */
@Composable
private fun Reveal(order: Int = 0, modifier: Modifier = Modifier, rise: Boolean = true, content: @Composable () -> Unit) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(70L + order * 50L); p.animateTo(1f, spring(dampingRatio = 1f, stiffness = 340f)) }
    Box(
        modifier.graphicsLayer {
            val v = p.value
            alpha = v
            if (rise) translationY = (1f - v) * 8.dp.toPx()
            val k = .92f + .08f * v
            scaleX = k; scaleY = k
            // The blur only for a card's parts: a pill's few dots arrive as the island is still closing round them, and a
            // blur pass then is costly on some phones.
            if (rise && Build.VERSION.SDK_INT >= 31 && v < .98f) {
                val blur = (1f - v) * 10.dp.toPx()
                renderEffect = androidx.compose.ui.graphics.BlurEffect(blur, blur, androidx.compose.ui.graphics.TileMode.Decal)
            }
        },
    ) { content() }
}

/**
 * The two places beside the hole, as px from the screen's left: before it and after it for a hole in the middle, both
 * on the inner side for a hole to one side.
 */
private fun slots(f: IslandHost.Frame, holeX: Float, h: Float): Pair<Float, Float> {
    val half = IslandGeometry.half(f.hole, f.density, h)
    val slot = h * .95f
    return when (IslandGeometry.side(f.hole, f.screenW)) {
        IslandGeometry.Side.Center -> (holeX - half - slot / 2f) to (holeX + half + slot / 2f)
        IslandGeometry.Side.Left -> (holeX + half + slot / 2f) to (holeX + half + slot * 1.5f)
        IslandGeometry.Side.Right -> (holeX - half - slot * 1.5f) to (holeX - half - slot / 2f)
    }
}

@Composable
private fun Compact(music: IslandMusic?, torch: Boolean, f: IslandHost.Frame, holeX: Float, h: Float, rowH: androidx.compose.ui.unit.Dp) {
    val ink = LocalInk.current
    val density = LocalDensity.current
    val (first, second) = slots(f, holeX, h)
    val dot = rowH * .68f
    fun Modifier.at(x: Float) = offset { IntOffset((x - with(density) { dot.toPx() } / 2f).roundToInt(), ((h - with(density) { dot.toPx() }) / 2f).roundToInt()) }.size(dot)
    Box(Modifier.fillMaxSize()) {
        if (music != null) {
            // The cover, round, and how far through the track it is.
            Reveal(0, Modifier.at(first), rise = false) {
                Box(Modifier.fillMaxSize().clip(CircleShape).background(ink.well), Alignment.Center) {
                    music.art?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                        ?: Icon(Icons.Outlined.MusicNote, null, Modifier.size(dot * .6f), tint = ink.accent)
                }
            }
            val p by produceState(music.progress(), music) { while (true) { value = music.progress(); delay(1000) } }
            val shown by androidx.compose.animation.core.animateFloatAsState(p, tween(900), label = "ring")
            Reveal(1, Modifier.at(second), rise = false) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val w = dot.toPx() * .12f
                        drawArc(ink.accent.copy(alpha = .22f), 0f, 360f, false, style = Stroke(w))
                        drawArc(ink.accent, -90f, 360f * shown, false, style = Stroke(w, cap = StrokeCap.Round))
                    }
                    Icon(if (music.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, null, Modifier.size(dot * .5f), tint = ink.accent)
                }
            }
        } else if (torch) {
            Reveal(0, Modifier.at(second), rise = false) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { Icon(Icons.Outlined.FlashlightOn, "Torch on, tap to turn off", Modifier.size(dot * .78f), tint = Color(0xFFFFD36B)) }
            }
        }
    }
}

/** A battery that fills to [level] as it arrives, in [color]; with a bolt while charging. */
@Composable
private fun Battery(level: Int, color: Color, charging: Boolean, modifier: Modifier) {
    val fill = remember { Animatable(0f) }
    LaunchedEffect(level) { fill.animateTo(level.coerceIn(0, 100) / 100f, tween(900, delayMillis = 180, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val sw = h * .08f
        val bodyW = w * .84f; val bodyH = h * .56f
        val top = (h - bodyH) / 2f
        drawRoundRect(color.copy(alpha = .5f), Offset(sw / 2f, top + sw / 2f), androidx.compose.ui.geometry.Size(bodyW - sw, bodyH - sw), androidx.compose.ui.geometry.CornerRadius(bodyH * .28f), style = Stroke(sw))
        drawRoundRect(color.copy(alpha = .5f), Offset(bodyW + sw * .6f, top + bodyH * .32f), androidx.compose.ui.geometry.Size(w - bodyW - sw * .6f, bodyH * .36f), androidx.compose.ui.geometry.CornerRadius(sw))
        val inset = sw * 2f
        val full = bodyW - inset * 2f
        drawRoundRect(color, Offset(inset, top + inset), androidx.compose.ui.geometry.Size((full * fill.value).coerceAtLeast(0f), bodyH - inset * 2f), androidx.compose.ui.geometry.CornerRadius(bodyH * .16f))
        if (charging) {
            // A bolt across the middle, cut out of the fill.
            val cx = bodyW / 2f; val cy = h / 2f; val bh = bodyH * .62f
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(cx + bh * .12f, cy - bh / 2f); lineTo(cx - bh * .26f, cy + bh * .06f); lineTo(cx - bh * .02f, cy + bh * .06f)
                lineTo(cx - bh * .12f, cy + bh / 2f); lineTo(cx + bh * .26f, cy - bh * .06f); lineTo(cx + bh * .02f, cy - bh * .06f); close()
            }
            drawPath(path, Color.Black.copy(alpha = .55f))
        }
    }
}

/** A moment's news, as a phone's own island says it: its symbol on one side of the camera, one word on the other. */
@Composable
private fun Wide(icon: ImageVector?, word: String, f: IslandHost.Frame, holeX: Float, h: Float, rowH: androidx.compose.ui.unit.Dp, trail: Float, style: androidx.compose.ui.text.TextStyle, tint: Color? = null, battery: Int? = null) {
    val ink = LocalInk.current
    val density = LocalDensity.current
    val half = IslandGeometry.half(f.hole, f.density, h)
    val side = IslandGeometry.side(f.hole, f.screenW)
    val iconSize = rowH * .6f
    // Where each goes, px from the screen's left: before and after the hole, or both after a hole to one side.
    val lead = h * 1.15f
    val iconX = when (side) { IslandGeometry.Side.Center -> holeX - half - lead / 2f; IslandGeometry.Side.Left -> holeX + half + lead / 2f; IslandGeometry.Side.Right -> holeX - half - trail - lead / 2f }
    val wordX = when (side) { IslandGeometry.Side.Center -> holeX + half + h * .3f; IslandGeometry.Side.Left -> holeX + half + lead; IslandGeometry.Side.Right -> holeX - half - trail + h * .15f }
    val wordW = with(density) { (trail - h * .45f).coerceAtLeast(1f).toDp() }
    Box(Modifier.fillMaxSize()) {
        val at = Modifier.offset { IntOffset((iconX - with(density) { iconSize.toPx() } / 2f).roundToInt(), ((h - with(density) { iconSize.toPx() }) / 2f).roundToInt()) }.size(iconSize)
        Reveal(0, at, rise = false) {
            if (battery != null) Battery(battery, tint ?: ink.accent, charging = tint == Color(0xFF7BE08A), modifier = Modifier.fillMaxSize())
            else if (icon != null) Icon(icon, null, Modifier.fillMaxSize(), tint = tint ?: ink.accent)
        }
        Reveal(1, Modifier.offset { IntOffset(wordX.roundToInt(), 0) }.width(wordW).height(rowH), rise = false) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                Text(word, color = tint ?: ink.text, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** What a live activity looks like: its symbol and colour. */
private fun LiveNote.look(accent: Color): Pair<ImageVector, Color> = when (kind) {
    LiveNote.Kind.Call -> Icons.Outlined.Call to Color(0xFF6FDD8B)
    LiveNote.Kind.Timer -> Icons.Outlined.Timer to Color(0xFFFFB86B)
    LiveNote.Kind.Navigation -> Icons.Outlined.Navigation to Color(0xFF7FB2FF)
    LiveNote.Kind.Progress -> Icons.Outlined.Download to accent
}

/** A clock's reading now: time left counting down, time passed counting up. */
private fun LiveNote.reading(now: Long = System.currentTimeMillis()): String {
    val base = clock ?: return ""
    val ms = if (countDown) (base - now).coerceAtLeast(0) else (now - base).coerceAtLeast(0)
    val t = ms / 1000
    return if (t >= 3600) "%d:%02d:%02d".format(t / 3600, t / 60 % 60, t % 60) else "%d:%02d".format(t / 60, t % 60)
}

@Composable
private fun LiveCompact(l: LiveNote, f: IslandHost.Frame, holeX: Float, h: Float, rowH: androidx.compose.ui.unit.Dp, trail: Float, style: androidx.compose.ui.text.TextStyle) {
    val ink = LocalInk.current
    val density = LocalDensity.current
    val (icon, tint) = l.look(ink.accent)
    val half = IslandGeometry.half(f.hole, f.density, h)
    val side = IslandGeometry.side(f.hole, f.screenW)
    val dot = rowH * .66f
    val slot = h * .95f
    // The symbol before the hole (or first, beside a hole to one side), the reading after it.
    val iconX = when (side) { IslandGeometry.Side.Center -> holeX - half - slot / 2f; IslandGeometry.Side.Left -> holeX + half + slot / 2f; IslandGeometry.Side.Right -> holeX - half - trail - slot / 2f }
    val readX = when (side) { IslandGeometry.Side.Center -> holeX + half + trail / 2f; IslandGeometry.Side.Left -> holeX + half + slot + trail / 2f; IslandGeometry.Side.Right -> holeX - half - trail / 2f }
    val reading by produceState(l.reading(), l) { while (true) { value = l.reading(); delay(1000) } }
    Box(Modifier.fillMaxSize()) {
        Reveal(0, Modifier.offset { IntOffset((iconX - with(density) { dot.toPx() } / 2f).roundToInt(), ((h - with(density) { dot.toPx() }) / 2f).roundToInt()) }.size(dot), rise = false) {
            Box(Modifier.fillMaxSize().clip(CircleShape).background(tint.copy(alpha = .18f)), Alignment.Center) { Icon(icon, null, Modifier.size(dot * .62f), tint = tint) }
        }
        val readW = with(density) { trail.toDp() }
        Reveal(1, Modifier.offset { IntOffset((readX - trail / 2f).roundToInt(), 0) }.width(readW).height(rowH), rise = false) {
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                if (l.clock != null) Text(reading, color = tint, style = style, maxLines = 1, softWrap = false)
                else if (l.max > 0 && !l.indeterminate) Canvas(Modifier.size(dot)) {
                    val w = this.size.minDimension * .12f
                    drawArc(tint.copy(alpha = .22f), 0f, 360f, false, style = Stroke(w))
                    drawArc(tint, -90f, 360f * l.progress / l.max.coerceAtLeast(1), false, style = Stroke(w, cap = StrokeCap.Round))
                }
                else Icon(icon, null, Modifier.size(dot * .7f), tint = tint)
            }
        }
    }
}

/** A live activity opened: what it is, its clock or progress large, and a tap opens it in its app. */
@Composable
private fun LiveCard(l: LiveNote, rowH: androidx.compose.ui.unit.Dp) {
    val ink = LocalInk.current
    val (icon, tint) = l.look(ink.accent)
    val reading by produceState(l.reading(), l) { while (true) { value = l.reading(); delay(1000) } }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = rowH + 2.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Reveal(0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(tint.copy(alpha = .18f)), Alignment.Center) { Icon(icon, null, Modifier.size(24.dp), tint = tint) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(l.title.ifBlank { when (l.kind) { LiveNote.Kind.Call -> "Call"; LiveNote.Kind.Timer -> "Timer"; LiveNote.Kind.Navigation -> "Directions"; LiveNote.Kind.Progress -> "In progress" } }, color = ink.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (l.text.isNotBlank()) Text(l.text, color = ink.text.copy(alpha = .7f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (l.clock != null) Text(reading, Modifier.padding(start = 8.dp), color = tint, fontSize = 24.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
            }
        }
        if (l.max > 0 || l.indeterminate) Reveal(1) {
            val f = if (l.max > 0) (l.progress.toFloat() / l.max).coerceIn(0f, 1f) else 0f
            val shown by androidx.compose.animation.core.animateFloatAsState(f, tween(600), label = "live")
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(tint.copy(alpha = .22f))) {
                if (!l.indeterminate) Box(Modifier.fillMaxWidth(shown).height(6.dp).clip(CircleShape).background(tint))
            }
        }
        Reveal(2) { Text("Tap to open", color = ink.text.copy(alpha = .5f), fontSize = 12.sp, maxLines = 1) }
    }
}

@Composable
private fun NoteCard(a: IslandAlert.Note, rowH: androidx.compose.ui.unit.Dp) {
    val ink = LocalInk.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = rowH + 2.dp, bottom = 16.dp), verticalAlignment = Alignment.Top) {
        Reveal(0) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(ink.well), Alignment.Center) {
                a.icon?.let { Image(it.asImageBitmap(), null, Modifier.size(32.dp)) } ?: Icon(Icons.Outlined.Notifications, null, tint = ink.accent)
            }
        }
        Spacer(Modifier.width(12.dp))
        Reveal(1, Modifier.weight(1f)) {
            Column {
                Text("${a.app} · now", color = ink.accent, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(a.title, color = ink.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (a.text.isNotBlank()) Text(a.text, color = ink.text.copy(alpha = .72f), fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun MusicCard(m: IslandMusic, host: IslandHost, rowH: androidx.compose.ui.unit.Dp, touched: () -> Unit) {
    val ink = LocalInk.current
    val p by produceState(m.progress(), m) { while (true) { value = m.progress(); delay(500) } }
    fun clock(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return "%d:%02d".format(s / 60, s % 60) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = rowH + 2.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Reveal(0) {
            Row(Modifier.clickable { touched(); host.openApp(m.pkg) }, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(ink.well), Alignment.Center) {
                    m.art?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } ?: Icon(Icons.Outlined.MusicNote, null, tint = ink.accent)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(m.title.ifBlank { "Playing" }, color = ink.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (m.artist.isNotBlank()) Text(m.artist, color = ink.text.copy(alpha = .7f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (m.duration > 0) Reveal(1) {
            Column {
                Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(ink.accent.copy(alpha = .22f))) {
                    Box(Modifier.fillMaxWidth(p).height(4.dp).clip(CircleShape).background(ink.accent))
                }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Text(clock((p * m.duration).toLong()), color = ink.text.copy(alpha = .6f), fontSize = 11.sp, maxLines = 1)
                    Spacer(Modifier.weight(1f))
                    Text("-" + clock(m.duration - (p * m.duration).toLong()), color = ink.text.copy(alpha = .6f), fontSize = 11.sp, maxLines = 1)
                }
            }
        }
        Reveal(2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                @Composable fun button(icon: ImageVector, label: String, big: Boolean = false, onClick: () -> Unit) {
                    Box(
                        Modifier.size(if (big) 52.dp else 40.dp).clip(CircleShape).background(if (big) ink.accent else ink.well)
                            .clickable { touched(); onClick() },
                        Alignment.Center,
                    ) { Icon(icon, label, Modifier.size(if (big) 28.dp else 22.dp), tint = if (big) ink.onAccent else ink.text) }
                }
                button(Icons.Outlined.SkipPrevious, "Previous") { host.control { it.skipToPrevious() } }
                button(if (m.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, if (m.playing) "Pause" else "Play", big = true) { host.control { if (m.playing) it.pause() else it.play() } }
                button(Icons.Outlined.SkipNext, "Next") { host.control { it.skipToNext() } }
            }
        }
        // The torch on while music plays: the pill shows the music, so the torch is turned off from here.
        val torch by host.torch.collectAsState()
        if (torch) Reveal(3) {
            Row(
                Modifier.fillMaxWidth().clip(CircleShape).background(ink.well).clickable { touched(); host.torchOff() }.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.FlashlightOn, null, Modifier.size(20.dp), tint = Color(0xFFFFD36B))
                Spacer(Modifier.width(10.dp))
                Text("Torch on", color = ink.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text("Turn off", color = ink.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

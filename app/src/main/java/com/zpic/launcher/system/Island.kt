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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.FlashlightOn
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
    /** The cutout, the screen and whether the island can be shown at all (portrait, the status bar showing). */
    val frame = MutableStateFlow(Frame())

    data class Frame(
        val hole: IslandGeometry.Hole = IslandGeometry.Hole(0f, 0f, 0f, 0f), val screenW: Int = 0, val density: Float = 1f,
        val portrait: Boolean = true, val statusShown: Boolean = true,
    )

    private var view: ComposeView? = null
    private var owner: OverlayOwner? = null
    private var params: WindowManager.LayoutParams? = null
    private var sources: Job? = null

    fun start() {
        scope.launch {
            app.settings.settings.map { it.island }.distinctUntilChanged().collect { on -> if (on) attach() else detach() }
        }
    }

    fun stop() { detach(); scope.cancel() }

    fun configChanged() { readFrame() }

    // ---------------------------------------------------------------- Window

    private fun attach() {
        if (view != null) return
        readFrame()
        val o = OverlayOwner().also { it.start(); owner = it }
        val v = ComposeView(service).apply {
            setViewTreeLifecycleOwner(o); setViewTreeSavedStateRegistryOwner(o)
            setContent { IslandUi(this@IslandHost) }
        }
        val p = WindowManager.LayoutParams(
            1, 1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = -10; y = -10
            layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            title = "Zpic island"
        }
        runCatching { wm.addView(v, p) }.onFailure { o.stop(); owner = null; return }
        view = v; params = p
        (service as? LockService)?.watchWindows(true)
        sources = scope.launch { watch() }
        if (service.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) debugHook()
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
        owner?.stop()
        view = null; owner = null; params = null
        music.value = null; alert.value = null
    }

    /** Puts the window exactly over [box] (screen px), or out of the way and untouchable for none. */
    internal fun place(box: IslandGeometry.Box?) {
        val v = view ?: return; val p = params ?: return
        val x: Int; val y: Int; val w: Int; val h: Int; val touch: Boolean
        if (box == null) { x = -10; y = -10; w = 1; h = 1; touch = false }
        else { x = box.left.toInt(); y = box.top.toInt(); w = box.width.roundToInt().coerceAtLeast(1); h = box.height.roundToInt().coerceAtLeast(1); touch = true }
        val flags = if (touch) p.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv() else p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        if (p.x == x && p.y == y && p.width == w && p.height == h && p.flags == flags) return
        p.x = x; p.y = y; p.width = w; p.height = h; p.flags = flags
        runCatching { wm.updateViewLayout(v, p) }
    }

    /** Where the window is now, so the island is drawn at the same place on screen whatever the window's size. */
    internal fun origin(): IntOffset = params?.let { IntOffset(it.x, it.y) } ?: IntOffset.Zero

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
    private var hideAlert: Runnable? = null

    private suspend fun watch() {
        startMusic()
        startSignals()
        // New notifications: compared with what was already there, so opening the island doesn't replay old ones.
        var known: Set<String>? = null
        DotsService.waiting.collect { list ->
            if (!mediaOn) startMusic()
            val notes = list.flatMap { w -> w.notes.map { w.packageName to it } }
            val keys = notes.map { it.second.key }.toSet()
            val before = known
            known = keys
            if (before == null || !app.settings.settings.value.islandAlerts) return@collect
            val fresh = notes.filter { it.second.key !in before }.maxByOrNull { it.second.time } ?: return@collect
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
        handler.postDelayed(r, when (a) { is IslandAlert.Note -> 4600L; is IslandAlert.Charging -> 3200L; is IslandAlert.Ringer -> 2200L })
    }

    fun dismissAlert() { hideAlert?.let { handler.removeCallbacks(it) }; alert.value = null }

    /** A sample, so the island can be tried from Zpic's settings. */
    fun demo() {
        show(IslandAlert.Note("Zpic", "This is your island", "New notifications, music, charging and more show here, then it tucks away.", null, null, service.packageName))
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
        val key = c.packageName + title + artist
        if (key != lastArtKey) {
            lastArtKey = key
            lastArt = (md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART))?.let { b ->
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
        receiver(AudioManager.RINGER_MODE_CHANGED_ACTION) { i ->
            if (app.settings.settings.value.islandSound) show(IslandAlert.Ringer(i.getIntExtra(AudioManager.EXTRA_RINGER_MODE, AudioManager.RINGER_MODE_NORMAL)))
        }
        val cm = service.getSystemService(CameraManager::class.java)
        val cb = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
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

// ---------------------------------------------------------------- What it looks like

/** The island's shapes: tucked around the hole, wide for a moment's news, or open as a card. */
private enum class Shape { Gone, Compact, Wide, Card }

/** Springs with life in them but no wobble: one gentle overshoot, settling fast (Material 3 Expressive's spatial spring). */
private fun <T> grow() = spring<T>(dampingRatio = .78f, stiffness = 380f)
private fun <T> shrink() = spring<T>(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow)

@Composable
private fun IslandUi(host: IslandHost) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scheme: ColorScheme = remember { if (Build.VERSION.SDK_INT >= 31) dynamicDarkColorScheme(ctx) else darkColorScheme() }
    val music by host.music.collectAsState()
    val torch by host.torch.collectAsState()
    val alert by host.alert.collectAsState()
    val f by host.frame.collectAsState()
    var open by remember { mutableStateOf(false) }
    var touchedAt by remember { mutableStateOf(0L) }
    if (music == null) open = false
    // Open, it closes by itself once left alone a while.
    LaunchedEffect(open, touchedAt) { if (open) { delay(6000); open = false } }

    val d = f.density
    val h = IslandGeometry.height(f.hole, d)
    val visible = f.portrait && f.statusShown && f.screenW > 0
    val shape = when {
        !visible -> Shape.Gone
        alert is IslandAlert.Note -> Shape.Card
        alert != null -> Shape.Wide
        open && music != null -> Shape.Card
        music != null || torch -> Shape.Compact
        else -> Shape.Gone
    }
    val target = when (shape) {
        Shape.Gone -> IslandGeometry.compact(f.hole, f.screenW, d, 0f, 0f).let { b ->
            // Shrinks into the hole itself before it goes.
            val cx = f.hole.cx; val r = maxOf(f.hole.w, f.hole.h) / 2f
            IslandGeometry.Box(cx - r, b.top + (b.height / 2f - r), cx + r, b.top + (b.height / 2f + r))
        }
        Shape.Compact -> IslandGeometry.compact(f.hole, f.screenW, d, if (music != null) h * .95f else 0f, if (music != null || torch) h * .95f else 0f)
        Shape.Wide -> IslandGeometry.compact(f.hole, f.screenW, d, h * 1.15f, h * 1.9f)
        Shape.Card -> IslandGeometry.card(f.hole, f.screenW, d, if (alert is IslandAlert.Note) 86f * d else 150f * d)
    }
    val corner = if (shape == Shape.Card) 30f * d else target.height / 2f
    val l = remember { Animatable(target.left) }; val t = remember { Animatable(target.top) }
    val r = remember { Animatable(target.right) }; val b = remember { Animatable(target.bottom) }
    val c = remember { Animatable(corner) }
    val a = remember { Animatable(if (shape == Shape.Gone) 0f else 1f) }
    var from by remember { mutableStateOf(target) }
    var settled by remember { mutableStateOf(true) }
    LaunchedEffect(target, corner, shape) {
        from = IslandGeometry.Box(l.value, t.value, r.value, b.value)
        settled = false
        val growing = target.width * target.height >= from.width * from.height
        val spec = if (growing) grow<Float>() else shrink()
        if (shape != Shape.Gone) a.snapTo(1f)
        kotlinx.coroutines.coroutineScope {
            launch { l.animateTo(target.left, spec) }; launch { t.animateTo(target.top, spec) }
            launch { r.animateTo(target.right, spec) }; launch { b.animateTo(target.bottom, spec) }
            launch { c.animateTo(corner, spec) }
            if (shape == Shape.Gone) launch { delay(140); a.animateTo(0f, tween(160)) }
        }
        settled = true
    }
    // The window covers the island wherever it's going, and only that: nothing else on screen loses a touch.
    val window = if (shape == Shape.Gone && settled) null else if (settled) target else from.union(target)
    SideEffect { host.place(window?.let { IslandGeometry.Box(it.left - 2, it.top - 2, it.right + 2, it.bottom + 2) }) }

    MaterialTheme(colorScheme = scheme) {
        Box(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            Box(
                Modifier
                    .offset { val o = host.origin(); IntOffset((l.value - o.x).roundToInt(), (t.value - o.y).roundToInt()) }
                    .size(with(density) { (r.value - l.value).coerceAtLeast(0f).toDp() }, with(density) { (b.value - t.value).coerceAtLeast(0f).toDp() })
                    .graphicsLayer { alpha = a.value; shadowElevation = if (shape == Shape.Card) 18f * d else 0f; this.shape = RoundedCornerShape(c.value); clip = true }
                    .background(Color.Black)
                    .pointerInput(shape, music, torch, alert) {
                        detectTapGestures(
                            onTap = {
                                touchedAt = SystemClock.uptimeMillis()
                                val al = alert
                                when {
                                    al is IslandAlert.Note -> host.openNote(al)
                                    al != null -> host.dismissAlert()
                                    shape == Shape.Compact && music != null -> open = true
                                    shape == Shape.Compact && torch -> host.torchOff()
                                }
                            },
                            onLongPress = { music?.let { host.openApp(it.pkg) } },
                        )
                    }
                    .pointerInput(shape) { detectVerticalDragGestures { change, dy -> if (dy < -6f) { change.consume(); open = false; host.dismissAlert() } } },
            ) {
                val holeX = f.hole.cx - l.value
                AnimatedContent(
                    shape to (alert?.id ?: 0L), label = "island",
                    transitionSpec = { (fadeIn(tween(220, delayMillis = 90)) + scaleIn(tween(260, delayMillis = 60), initialScale = .94f)) togetherWith fadeOut(tween(90)) },
                ) { (s, _) ->
                    val rowH = with(density) { h.toDp() }
                    when (s) {
                        Shape.Gone -> Box(Modifier.fillMaxSize())
                        Shape.Compact -> Compact(music, torch, f, holeX, h, rowH)
                        Shape.Wide -> when (val al = alert) {
                            is IslandAlert.Charging -> Wide(Icons.Outlined.BatteryChargingFull, "${al.level}%", true, f, holeX, h, rowH)
                            is IslandAlert.Ringer -> {
                                val (icon, name) = when (al.mode) { AudioManager.RINGER_MODE_SILENT -> Icons.Outlined.VolumeOff to "Silent"; AudioManager.RINGER_MODE_VIBRATE -> Icons.Outlined.Vibration to "Vibrate"; else -> Icons.Outlined.VolumeUp to "Sound on" }
                                Wide(icon, name, false, f, holeX, h, rowH)
                            }
                            else -> Box(Modifier.fillMaxSize())
                        }
                        Shape.Card -> when (val al = alert) {
                            is IslandAlert.Note -> NoteCard(al, rowH)
                            else -> music?.let { MusicCard(it, host, rowH) { touchedAt = SystemClock.uptimeMillis() } } ?: Box(Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
    }
}

/**
 * The two places beside the hole, as px from the island's left: before it and after it for a hole in the middle, both
 * on the inner side for a hole to one side.
 */
private fun slots(f: IslandHost.Frame, holeX: Float, h: Float): Pair<Float, Float> {
    val half = maxOf(f.hole.w / 2f + 6f * f.density, h / 2f)
    val slot = h * .95f
    return when (IslandGeometry.side(f.hole, f.screenW)) {
        IslandGeometry.Side.Center -> (holeX - half - slot / 2f) to (holeX + half + slot / 2f)
        IslandGeometry.Side.Left -> (holeX + half + slot / 2f) to (holeX + half + slot * 1.5f)
        IslandGeometry.Side.Right -> (holeX - half - slot * 1.5f) to (holeX - half - slot / 2f)
    }
}

@Composable
private fun Compact(music: IslandMusic?, torch: Boolean, f: IslandHost.Frame, holeX: Float, h: Float, rowH: androidx.compose.ui.unit.Dp) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val (first, second) = slots(f, holeX, h)
    val dot = rowH * .68f
    fun Modifier.at(x: Float) = offset { IntOffset((x - with(density) { dot.toPx() } / 2f).roundToInt(), ((h - with(density) { dot.toPx() }) / 2f).roundToInt()) }.size(dot)
    Box(Modifier.fillMaxSize()) {
        if (music != null) {
            // The cover, round, and how far through the track it is.
            Box(Modifier.at(first).clip(CircleShape).background(scheme.surfaceContainerHighest), Alignment.Center) {
                music.art?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    ?: Icon(Icons.Outlined.MusicNote, null, Modifier.size(dot * .6f), tint = scheme.primary)
            }
            val p by produceState(music.progress(), music) { while (true) { value = music.progress(); delay(1000) } }
            Box(Modifier.at(second), Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = dot.toPx() * .12f
                    drawArc(scheme.primary.copy(alpha = .22f), 0f, 360f, false, style = Stroke(w))
                    drawArc(scheme.primary, -90f, 360f * p, false, style = Stroke(w, cap = StrokeCap.Round))
                }
                Icon(if (music.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, null, Modifier.size(dot * .5f), tint = scheme.primary)
            }
        } else if (torch) {
            Box(Modifier.at(second), Alignment.Center) { Icon(Icons.Outlined.FlashlightOn, "Torch on, tap to turn off", Modifier.size(dot * .78f), tint = scheme.tertiary) }
        }
    }
}

/** A moment's news, as a phone's own island says it: its symbol on one side of the camera, one word on the other. */
@Composable
private fun Wide(icon: ImageVector, word: String, charging: Boolean, f: IslandHost.Frame, holeX: Float, h: Float, rowH: androidx.compose.ui.unit.Dp) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val half = maxOf(f.hole.w / 2f + 6f * f.density, h / 2f)
    val side = IslandGeometry.side(f.hole, f.screenW)
    val iconSize = rowH * .6f
    val green = Color(0xFF7BE08A)
    // Where each goes, px from the island's left: before and after the hole, or both after a hole to one side.
    val iconX = when (side) { IslandGeometry.Side.Center -> holeX - half - h * .58f; IslandGeometry.Side.Left -> holeX + half + h * .58f; IslandGeometry.Side.Right -> holeX - half - h * 2.4f }
    val wordX = when (side) { IslandGeometry.Side.Center -> holeX + half + h * .3f; IslandGeometry.Side.Left -> holeX + half + h * 1.25f; IslandGeometry.Side.Right -> holeX - half - h * 1.75f }
    Box(Modifier.fillMaxSize()) {
        Icon(icon, null, Modifier.offset { IntOffset((iconX - with(density) { iconSize.toPx() } / 2f).roundToInt(), ((h - with(density) { iconSize.toPx() }) / 2f).roundToInt()) }.size(iconSize), tint = if (charging) green else scheme.primary)
        Box(Modifier.offset { IntOffset(wordX.roundToInt(), 0) }.height(rowH), contentAlignment = Alignment.CenterStart) {
            Text(word, color = if (charging) green else Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun NoteCard(a: IslandAlert.Note, rowH: androidx.compose.ui.unit.Dp) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = rowH - 4.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(scheme.surfaceContainerHighest), Alignment.Center) {
                a.icon?.let { Image(it.asImageBitmap(), null, Modifier.size(32.dp)) } ?: Icon(Icons.Outlined.Notifications, null, tint = scheme.primary)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("${a.app} · now", color = scheme.primary, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                Text(a.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (a.text.isNotBlank()) Text(a.text, color = Color.White.copy(alpha = .72f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun MusicCard(m: IslandMusic, host: IslandHost, rowH: androidx.compose.ui.unit.Dp, touched: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val p by produceState(m.progress(), m) { while (true) { value = m.progress(); delay(500) } }
    fun clock(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return "%d:%02d".format(s / 60, s % 60) }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = rowH - 2.dp, bottom = 14.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Row(Modifier.clickable { touched(); host.openApp(m.pkg) }, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)).background(scheme.surfaceContainerHighest), Alignment.Center) {
                m.art?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } ?: Icon(Icons.Outlined.MusicNote, null, tint = scheme.primary)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(m.title.ifBlank { "Playing" }, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (m.artist.isNotBlank()) Text(m.artist, color = Color.White.copy(alpha = .7f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (m.duration > 0) Column {
            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(scheme.primary.copy(alpha = .22f))) {
                Box(Modifier.fillMaxWidth(p).height(4.dp).clip(CircleShape).background(scheme.primary))
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text(clock((p * m.duration).toLong()), color = Color.White.copy(alpha = .6f), fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text("-" + clock(m.duration - (p * m.duration).toLong()), color = Color.White.copy(alpha = .6f), fontSize = 11.sp)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            @Composable fun button(icon: ImageVector, label: String, big: Boolean = false, onClick: () -> Unit) {
                Box(
                    Modifier.size(if (big) 52.dp else 40.dp).clip(CircleShape).background(if (big) scheme.primary else Color.White.copy(alpha = .08f))
                        .clickable { touched(); onClick() },
                    Alignment.Center,
                ) { Icon(icon, label, Modifier.size(if (big) 28.dp else 22.dp), tint = if (big) scheme.onPrimary else Color.White) }
            }
            button(Icons.Outlined.SkipPrevious, "Previous") { host.control { it.skipToPrevious() } }
            button(if (m.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, if (m.playing) "Pause" else "Play", big = true) { host.control { if (m.playing) it.pause() else it.play() } }
            button(Icons.Outlined.SkipNext, "Next") { host.control { it.skipToNext() } }
        }
    }
}

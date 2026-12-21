package com.zpic.launcher.system

import android.app.KeyguardManager
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat
import com.zpic.launcher.ZpicApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Zpic's moving wallpaper: the scene picked in Zpic, showing its lock screen moment while the phone is locked and
 * turning into its home screen moment as it unlocks. It draws only while that happens (a second and a half per
 * unlock unless set otherwise) and otherwise sits still, so it costs nothing at rest.
 *
 * An animated scene does the same with motion: its first frame on the lock screen, its motion played as the phone
 * unlocks (each frame rendered small and scaled up), then its last frame, still, on home.
 */
private const val WATCH_MS = 150L

class MotionWallpaper : WallpaperService() {
    override fun onCreateEngine(): Engine = SceneEngine()

    private inner class SceneEngine : Engine() {
        private val app get() = application as ZpicApp
        private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
        private val handler = Handler(Looper.getMainLooper())
        /**
         * The unlock's frames are drawn on a thread of their own: the wallpaper shares the launcher's process, and
         * rendering an animated scene frame by frame on the main thread made home stutter just as it appeared.
         */
        private val drawThread = android.os.HandlerThread("zpic-wallpaper", android.os.Process.THREAD_PRIORITY_DISPLAY).apply { start() }
        private val drawHandler = Handler(drawThread.looper)
        /** One drawing at a time, from whichever thread, and none once the surface is gone. */
        private val drawLock = Any()
        @Volatile private var surfaceAlive = true
        private val scope = MainScope()
        @Volatile private var scene = Scenes.default
        @Volatile private var tones = scene.tones.first()
        @Volatile private var progress = 1f
        @Volatile private var from = 1f
        @Volatile private var startNs = 0L
        /** This unlock's length, read as it starts, so changing it mid-way can't make it jump. */
        @Volatile private var lengthMs = UNLOCK_MS
        @Volatile private var playing = false
        private var visible = false
        private var colors: WallpaperColors? = null
        /** The lit scene's rendered frames, once ready; until then its ground colour shows. */
        @Volatile private var frames: Frames? = null
        /** An animated scene's small frame, kept between frames of its unlock. */
        private var buffer: Scenes.LiveBuffer? = null
        private val animated get() = scene.kind == SceneKind.Animated

        /** On Android 14 and later the lock screen can have its own engine: that one always shows the lock moment. */
        private val lockOnly get() = Build.VERSION.SDK_INT >= 34 && wallpaperFlags == WallpaperManager.FLAG_LOCK
        private val locked get() = lockOnly || keyguard.isKeyguardLocked

        private val frame = object : Choreographer.FrameCallback {
            override fun doFrame(now: Long) {
                if (!playing) return
                val f = ((now - startNs) / 1_000_000f / lengthMs).coerceIn(0f, 1f)
                progress = from + (1f - from) * f
                draw()
                if (f < 1f) Choreographer.getInstance().postFrameCallback(this)
                else { playing = false; if (isPreview) handler.postDelayed(previewAgain, 2200) }
            }
        }

        /**
         * Some phones never tell a wallpaper about USER_PRESENT, so while the lock screen is up it also looks, a few
         * times a second, for the moment it goes. That's all it does, and only while the lock screen is showing.
         */
        private val watch: Runnable = object : Runnable {
            override fun run() {
                if (lockOnly) return
                if (!keyguard.isKeyguardLocked) play() else handler.postDelayed(this, WATCH_MS)
            }
        }

        /** The system's preview, where you decide whether to set it, plays the unlock over and over. */
        private val previewAgain = Runnable { show(0f); handler.postDelayed(previewPlay, 900) }
        private val previewPlay = Runnable { play() }

        private val screen = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    // Back to the lock moment while the screen is dark, ready for the next unlock.
                    Intent.ACTION_SCREEN_OFF -> { handler.removeCallbacks(watch); show(0f) }
                    Intent.ACTION_USER_PRESENT -> { handler.removeCallbacks(watch); play() }
                    // A phone with no lock screen never sends USER_PRESENT: it's unlocked the moment the screen is on.
                    Intent.ACTION_SCREEN_ON -> if (!locked) play() else { show(0f); handler.removeCallbacks(watch); handler.postDelayed(watch, WATCH_MS) }
                }
            }
        }

        override fun onCreate(holder: SurfaceHolder) {
            super.onCreate(holder)
            setTouchEventsEnabled(false)
            progress = if (locked) 0f else 1f
            if (!isPreview) ContextCompat.registerReceiver(
                this@MotionWallpaper, screen,
                IntentFilter().apply { addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT) },
                // Only the system can send these, but USER_PRESENT doesn't reach a receiver marked not exported.
                ContextCompat.RECEIVER_EXPORTED,
            )
            scope.launch {
                app.settings.settings.map { it.wallScene to it.wallTones }.distinctUntilChanged().collect { (id, t) ->
                    scene = Scenes.byId(id)
                    tones = scene.tones.getOrElse(t) { scene.tones.first() }
                    colors = null
                    frames = null
                    notifyColorsChanged()
                    draw()
                    prepare()
                    if (!isPreview && !lockOnly) publish()
                }
            }
        }

        override fun onDestroy() {
            playing = false
            handler.removeCallbacksAndMessages(null)
            drawHandler.removeCallbacksAndMessages(null)
            drawHandler.post { Choreographer.getInstance().removeFrameCallback(frame) }
            drawThread.quitSafely()
            if (!isPreview) runCatching { unregisterReceiver(screen) }
            scope.cancel()
            super.onDestroy()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (!visible) {
                handler.removeCallbacksAndMessages(null)
                // Hidden mid-unlock (straight into an app), it stops drawing at once and rests at home's moment: it went
                // on rendering the rest of the unlock onto a surface no one could see.
                if (playing) { playing = false; drawHandler.post { Choreographer.getInstance().removeFrameCallback(frame) }; progress = 1f }
                return
            }
            if (isPreview) { handler.removeCallbacksAndMessages(null); previewAgain.run(); return }
            if (locked && !lockOnly) handler.postDelayed(watch, WATCH_MS)
            // Unlocked while the screen was on but the wallpaper hidden (say, straight into an app): it's home's moment now.
            // Unless this is the unlock itself, still being watched for: Android can show the wallpaper a moment before
            // the watch sees the lock screen go, and jumping then skipped the unlock's change altogether.
            if (!locked && progress < 1f && !playing) {
                if (handler.hasCallbacks(watch)) { handler.removeCallbacks(watch); play() } else progress = 1f
            }
            draw()
        }

        override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) = draw()
        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) { super.onSurfaceChanged(holder, format, width, height); draw(); prepare() }

        /** Renders (or loads) a lit scene's frames off the main thread, then shows them. */
        private fun prepare() {
            val sc = scene; val tn = tones
            if (sc.lit == null && sc.live == null) return
            val box = surfaceHolder?.surfaceFrame ?: return
            if (box.width() <= 0 || box.height() <= 0) return
            scope.launch {
                // A quick, small render first (a fraction of a second), so the lock screen never waits on a blank colour,
                // then the full one: from the disk after the first time, so a restart shows it at once.
                for (limit in listOf(180, 720)) {
                    val f = withContext(Dispatchers.Default) { runCatching { Scenes.frames(sc, tn, box.width(), box.height(), limit) }.getOrNull() }
                    if (sc !== scene || tn !== tones) return@launch
                    if (f != null) { frames = f; draw() }
                }
            }
        }

        override fun onComputeColors(): WallpaperColors? {
            colors?.let { return it }
            // Its home moment is what the theme should follow: that's what sits behind Zpic.
            return runCatching { WallpaperColors.fromBitmap(Scenes.render(scene, tones, 1f, 108, 240)) }.getOrNull().also { colors = it }
        }

        private fun show(p: Float) {
            playing = false
            drawHandler.post { Choreographer.getInstance().removeFrameCallback(frame) }
            progress = p
            draw()
        }

        private fun play() {
            if (lockOnly || progress >= 1f) return
            from = progress
            lengthMs = unlockMs(app.settings.settings.value)
            startNs = System.nanoTime()
            // The frame loop runs on the drawing thread's own Choreographer.
            if (!playing) { playing = true; drawHandler.post { Choreographer.getInstance().run { removeFrameCallback(frame); postFrameCallback(frame) } } }
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) { surfaceAlive = true; super.onSurfaceCreated(holder) }

        // Waits for a frame being drawn to finish, so nothing draws to the surface after this returns.
        override fun onSurfaceDestroyed(holder: SurfaceHolder) { synchronized(drawLock) { surfaceAlive = false }; super.onSurfaceDestroyed(holder) }

        private fun draw() = synchronized(drawLock) { if (surfaceAlive) drawNow() }

        private fun drawNow() {
            val holder = surfaceHolder ?: return
            val frame = holder.surfaceFrame
            if (frame.width() <= 0 || frame.height() <= 0) return
            val canvas = runCatching { holder.lockHardwareCanvas() }.getOrNull() ?: return
            try {
                val f = frames
                // Mid-unlock (or before its frames are ready) an animated scene is rendered for this moment; at rest it
                // shows its ready-made lock or home frame.
                if (animated && (f == null || progress > 0f && progress < 1f)) {
                    val b = buffer?.takeIf { it.screenW == frame.width() && it.screenH == frame.height() } ?: Scenes.LiveBuffer(frame.width(), frame.height()).also { buffer = it }
                    Scenes.drawLive(canvas, frame.width().toFloat(), frame.height().toFloat(), scene, tones, scene.timeAt(progress), b)
                } else Scenes.draw(canvas, frame.width().toFloat(), frame.height().toFloat(), scene, tones, progress, f)
            }
            finally { runCatching { holder.unlockCanvasAndPost(canvas) } }
        }

        /** Tells Zpic how bright each part of the home moment is, so its text stays readable on it. */
        private fun publish() {
            scope.launch {
                // The system gives the wallpaper its new id a moment after the engine starts.
                delay(800)
                val manager = WallpaperManager.getInstance(this@MotionWallpaper)
                if (manager.wallpaperInfo?.serviceName != MotionWallpaper::class.java.name) return@launch
                val metrics = resources.displayMetrics
                val w = minOf(metrics.widthPixels, metrics.heightPixels) / 2
                val h = maxOf(metrics.widthPixels, metrics.heightPixels) / 2
                val home = withContext(Dispatchers.Default) { Scenes.render(scene, tones, 1f, w, h) }
                app.wallpaper.publish(home)
            }
        }
    }
}

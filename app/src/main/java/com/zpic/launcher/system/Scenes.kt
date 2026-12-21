package com.zpic.launcher.system

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** One of a scene's colour sets, its colours in the order the scene reads them. */
class Tones(val name: String, vararg colors: Long) {
    val c: IntArray = IntArray(colors.size) { colors[it].toInt() }
    operator fun get(i: Int) = c[i]
}

/**
 * A wallpaper at two moments: 0 is the lock screen, 1 the home screen. Set still, the lock screen shows the first
 * and home the second; set moving, the one turns into the other as the phone unlocks. [swatch] names the three
 * colours that best show a colour set at a glance.
 *
 * A lit scene is painted by the pixel ([lit] gives its shader for each moment), so its light, shadows and haze are
 * real; the two frames are rendered once, kept, and blended by [reveal] as the phone unlocks. [paint] draws what
 * moves or must stay sharp, over the frames (or, for a scene that isn't lit, all of it). [grain] is the film grain
 * laid over everything.
 */
class Scene(
    val id: String, val name: String, val about: String, val tones: List<Tones>, val swatch: IntArray,
    val lit: Lit? = null, val reveal: Reveal = Reveal.Fade, val grain: Float = .045f, val paint: Stage.() -> Unit = {},
    val kind: SceneKind = SceneKind.Unlock,
    /** For an animated scene: its picture at a time in seconds, rendered small and scaled up for each frame. */
    val live: Live? = null,
    /** For an animated scene: what's drawn sharp over it each frame (stars, orbs), at a time in seconds. */
    val overlay: (Stage.(Float) -> Unit)? = null,
    /** For an animated scene: the moment (seconds) the lock screen shows, and how much of its motion unlocking plays. */
    val liveStart: Float = 0f, val liveSpan: Float = 18f,
    /** True when the scene eases its own parts (each starts and settles at its own moment), so it's given plain progress. */
    val selfEased: Boolean = false,
) {
    /** An animated scene's moment at unlock progress [p]: its first frame locked, its last on home, eased between. */
    fun timeAt(p: Float): Float = p.coerceIn(0f, 1f).let { liveStart + (if (selfEased) it else ease(it)) * liveSpan }
}

/**
 * How a scene behaves. Unlock: its lock screen moment turns into home's as the phone unlocks (Aura). Animated: unlocking
 * plays its motion from the lock screen's frame to home's, then it rests there. Still: one picture.
 */
enum class SceneKind { Unlock, Animated, Still }

/** An animated scene's shader for one colour set at a time in seconds. [aspect] is the screen's height over its width. */
fun interface Live { fun shader(t: Tones, time: Float, aspect: Float): Raster.Shader }

/** A lit scene's shader for one colour set at one moment. [aspect] is the screen's height over its width. */
fun interface Lit { fun shader(t: Tones, home: Boolean, aspect: Float): Raster.Shader }

/** How home's frame takes over from the lock screen's as the phone unlocks. */
sealed interface Reveal {
    /** The one dissolves into the other. */
    data object Fade : Reveal
    /** Home's light spreads out from a point ([x], [y] as fractions of the screen) until it covers everything. */
    data class From(val x: Float, val y: Float) : Reveal
}

/** A lit scene's two frames, at the size they were rendered. */
class Frames(val lock: Bitmap, val home: Bitmap)

/** How long unlocking takes to turn the lock screen's frame into home's, unless set otherwise (Settings.wallUnlockMs). */
const val UNLOCK_MS = 1500L

/** The range the unlock's length can be set in, ms: from a quick flash to a slow reveal. */
val UNLOCK_RANGE = 300..4000

/** The unlock's length as set, kept within [UNLOCK_RANGE]. */
fun unlockMs(s: com.zpic.launcher.data.Settings): Long = s.wallUnlockMs.coerceIn(UNLOCK_RANGE).toLong()

/**
 * A cubic-bezier easing, solved by bisection so it needs nothing from Android and is exact enough for a frame.
 * Default: a gentle start and a long, calm settle, with no overshoot.
 */
class Ease(private val x1: Float = .32f, private val y1: Float = 0f, private val x2: Float = .12f, private val y2: Float = 1f) {
    private fun bx(t: Float) = 3 * (1 - t) * (1 - t) * t * x1 + 3 * (1 - t) * t * t * x2 + t * t * t
    private fun by(t: Float) = 3 * (1 - t) * (1 - t) * t * y1 + 3 * (1 - t) * t * t * y2 + t * t * t
    operator fun invoke(x: Float): Float {
        if (x <= 0f) return 0f
        if (x >= 1f) return 1f
        var lo = 0f; var hi = 1f; var t = x
        repeat(22) { if (bx(t) < x) lo = t else hi = t; t = (lo + hi) / 2f }
        return by(t)
    }
}

val ease = Ease()

// ---------------------------------------------------------------- Colour

private fun toLinear(c: Float) = if (c <= .04045f) c / 12.92f else ((c + .055f) / 1.055f).pow(2.4f)
private fun toSrgb(c: Float) = if (c <= .0031308f) c * 12.92f else 1.055f * c.coerceAtLeast(0f).pow(1f / 2.4f) - .055f
private fun cbrt(v: Float) = if (v < 0f) -(-v).pow(1f / 3f) else v.pow(1f / 3f)

/** A colour as OKLab: lightness, then the two opponent axes. */
internal fun oklab(color: Int): FloatArray {
    val r = toLinear(Color.red(color) / 255f); val g = toLinear(Color.green(color) / 255f); val b = toLinear(Color.blue(color) / 255f)
    val l = cbrt(.4122214708f * r + .5363325363f * g + .0514459929f * b)
    val m = cbrt(.2119034982f * r + .6806995451f * g + .1073969566f * b)
    val s = cbrt(.0883024619f * r + .2817188376f * g + .6299787005f * b)
    return floatArrayOf(
        .2104542553f * l + .7936177850f * m - .0040720468f * s,
        1.9779984951f * l - 2.4285922050f * m + .4505937099f * s,
        .0259040371f * l + .7827717662f * m - .8086757660f * s,
    )
}

internal fun fromOklab(lab: FloatArray, alpha: Int = 255): Int {
    val l = (lab[0] + .3963377774f * lab[1] + .2158037573f * lab[2]).pow(3)
    val m = (lab[0] - .1055613458f * lab[1] - .0638541728f * lab[2]).pow(3)
    val s = (lab[0] - .0894841775f * lab[1] - 1.2914855480f * lab[2]).pow(3)
    fun ch(v: Float) = (toSrgb(v) * 255f).roundToInt().coerceIn(0, 255)
    return Color.argb(
        alpha,
        ch(4.0767416621f * l - 3.3077115913f * m + .2309699292f * s),
        ch(-1.2684380046f * l + 2.6097574011f * m - .3413193965f * s),
        ch(-.0041960863f * l - .7034186147f * m + 1.7076147010f * s),
    )
}

/** Between [a] and [b] the way the eye sees it: no grey dip in the middle, as a mix of raw RGB has. */
fun mixOk(a: Int, b: Int, f: Float): Int {
    if (f <= 0f) return a
    if (f >= 1f) return b
    val x = oklab(a); val y = oklab(b)
    val alpha = (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * f).roundToInt()
    return fromOklab(FloatArray(3) { x[it] + (y[it] - x[it]) * f }, alpha)
}

private fun alpha(color: Int, a: Float) = ColorUtils.setAlphaComponent(color, (Color.alpha(color) * a.coerceIn(0f, 1f)).roundToInt())

// ---------------------------------------------------------------- Drawing

/** Fine film grain: it keeps soft gradients from banding and gives flat colour a printed, physical surface. */
private object Grain {
    val shader: BitmapShader by lazy {
        val size = 192
        val r = Random(7)
        val px = IntArray(size * size) { val v = (128 + r.nextGaussian() * 38).roundToInt().coerceIn(0, 255); Color.rgb(v, v, v) }
        BitmapShader(Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }
}

/** A scene's canvas at one moment, with the few primitives the scenes are built from. */
class Stage(val c: Canvas, val w: Float, val h: Float, val t: Tones, val p: Float) {
    /** One pixel at the size scenes are designed for, a 1080-wide phone. */
    val u = w / 1080f
    private val paint = Paint()

    fun pen(): Paint = paint.apply { reset(); isAntiAlias = true; isDither = true }

    /** The colour at index [lock] on the lock screen, [home] on home, and between while unlocking. */
    fun at(lock: Int, home: Int, f: Float = p) = mixOk(t[lock], t[home], f)

    /** How far through the part of unlocking from [from] to [to] this moment is, 0 to 1. */
    fun seg(from: Float, to: Float) = ((p - from) / (to - from)).coerceIn(0f, 1f)

    fun vertical(colors: IntArray, stops: FloatArray? = null, top: Float = 0f, bottom: Float = h) {
        pen().shader = LinearGradient(0f, top, 0f, bottom, colors, stops, Shader.TileMode.CLAMP)
        c.drawRect(0f, top, w, bottom, paint)
    }

    /** Light falling off softly from a point, shaped like real light rather than a hard-edged disc. */
    fun glow(x: Float, y: Float, r: Float, color: Int, strength: Float) {
        if (strength <= .004f || r <= 1f) return
        fun k(f: Float) = alpha(color, strength * f)
        pen().shader = RadialGradient(x, y, r, intArrayOf(k(1f), k(.6f), k(.28f), k(.09f), k(0f)), floatArrayOf(0f, .18f, .42f, .7f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, r, paint)
    }

    fun disc(x: Float, y: Float, r: Float, color: Int) { pen().color = color; c.drawCircle(x, y, r, paint) }

    /** A ball lit from ([lx], [ly]): bright on that side, falling into [dark] away from it. */
    fun sphere(x: Float, y: Float, r: Float, light: Int, mid: Int, dark: Int, lx: Float, ly: Float) {
        val d = hypot(lx - x, ly - y).coerceAtLeast(1f)
        val hx = x + (lx - x) / d * r * .45f; val hy = y + (ly - y) / d * r * .45f
        pen().shader = RadialGradient(hx, hy, r * 1.6f, intArrayOf(light, mid, dark), floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, r, paint)
    }

    fun grain(amount: Float) {
        pen().apply { shader = Grain.shader; alpha = (255 * amount * (.55f + .45f * u.coerceAtMost(1f))).roundToInt().coerceIn(0, 255); blendMode = BlendMode.OVERLAY }
        c.drawRect(0f, 0f, w, h, paint)
    }

    /** Pinpoint stars above [bottom], the same ones every frame. */
    fun stars(n: Int, seed: Long, bottom: Float, strength: Float, color: Int = Color.WHITE) {
        if (strength <= .01f) return
        val r = Random(seed)
        repeat(n) {
            val x = r.nextFloat() * w; val y = r.nextFloat().pow(1.4f) * bottom
            val big = r.nextFloat()
            val a = strength * (.25f + .75f * r.nextFloat()) * (1f - y / bottom * .6f)
            disc(x, y, u * (1.1f + big * big * 2.2f), alpha(color, a))
        }
    }

    /** Fills from a top edge given by [top] (x to y) down past the bottom of the screen. */
    fun land(color: Int, steps: Int = 96, shadow: Float = 0f, shadowY: Float = 0f, top: (Float) -> Float) {
        val path = Path().apply {
            moveTo(-4f, h + 4f)
            for (i in 0..steps) { val x = w * i / steps; lineTo(x, top(x)) }
            lineTo(w + 4f, h + 4f); close()
        }
        pen().color = color
        if (shadow > 0f) paint.setShadowLayer(shadow, 0f, shadowY, Color.argb(70, 0, 0, 0))
        c.drawPath(path, paint)
    }
}

private fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f

// ---------------------------------------------------------------- The scenes

private fun lit(c: Int) = Raster.lin(c)
private fun Tones.lit() = c.map { Raster.lin(it) }

/** Colour that pools low in the dark and, unlocked, rises and blooms: soft fields of light over a deep ground. */
private val aura = Scene(
    "aura", "Aura", "Colour pooled in the dark rises and blooms",
    listOf(
        // Ground, then five fields of colour.
        Tones("Dusk", 0xFF0B0916, 0xFF6A4CFF, 0xFFFF7A59, 0xFFFF4F8B, 0xFF2C2380, 0xFFFFC08A),
        Tones("Lagoon", 0xFF03101A, 0xFF19C2C9, 0xFF2D63FF, 0xFF0B8F9E, 0xFF113068, 0xFF8FE3FF),
        Tones("Moss", 0xFF0A100B, 0xFF93B864, 0xFF3D7A4C, 0xFFD8C176, 0xFF24492F, 0xFFF0E2AE),
    ),
    intArrayOf(0, 1, 2),
    lit = Lit { t, home, aspect ->
        val c = t.lit()
        // x, y (as a fraction of the height), radius across, radius down, strength.
        val fields = if (home) listOf(
            floatArrayOf(.18f, .74f, .62f, .30f, .95f), floatArrayOf(.86f, .64f, .55f, .26f, .9f), floatArrayOf(.52f, .93f, .7f, .24f, .9f),
            floatArrayOf(.32f, .50f, .5f, .22f, .55f), floatArrayOf(.78f, .99f, .45f, .2f, .75f),
        ) else listOf(
            floatArrayOf(.22f, .98f, .42f, .16f, .7f), floatArrayOf(.82f, 1.02f, .38f, .14f, .6f), floatArrayOf(.5f, 1.06f, .55f, .14f, .65f),
            floatArrayOf(.3f, .9f, .3f, .1f, .25f), floatArrayOf(.74f, 1.08f, .3f, .1f, .4f),
        )
        Raster.Shader { x, y, out ->
            val yn = y / aspect
            // A slow wander in where each field reaches, so the edges are organic rather than perfect ellipses.
            val wx = .05f * Raster.fbm(x * 1.4f, yn * 1.4f, 3); val wy = .04f * Raster.fbm(x * 1.4f + 7f, yn * 1.4f, 3)
            out[0] = c[0][0]; out[1] = c[0][1]; out[2] = c[0][2]
            fields.forEachIndexed { i, f ->
                val dx = (x + wx - f[0]) / f[2]; val dy = (yn + wy - f[1]) / f[3]
                val k = f[4] * kotlin.math.exp(-(dx * dx + dy * dy))
                val col = c[1 + i]
                for (j in 0..2) out[j] += (col[j] - out[j]) * k
            }
            // A soft vignette keeps the eye in the middle and the corners quiet.
            val v = 1f - .28f * Raster.smooth(.45f, 1.15f, hypot(x - .5f, (yn - .62f) * 1.3f) * 1.4f)
            for (j in 0..2) out[j] *= v
        }
    },
    reveal = Reveal.From(.5f, 1.08f), grain = .07f,
)

object Scenes {
    /** Aura first, then the twenty that move and the sixty that stay still (see Gallery). */
    val all: List<Scene> = listOf(aura) + animatedScenes + stillScenes
    val default: Scene get() = all.first()
    fun byId(id: String?): Scene = all.firstOrNull { it.id == id } ?: default

    /** Where rendered frames are kept between runs, so the lock screen has its picture the moment the phone starts. */
    @Volatile var store: java.io.File? = null

    /** The widest a lit scene's frames are rendered for the live wallpaper and previews; they're soft, so they scale up cleanly. */
    private const val LIVE_WIDTH = 720

    private val kept by lazy { android.util.LruCache<String, Frames>(4) }

    /** Lets go of the frames kept in memory; they're read back from the disk when wanted. */
    fun forget() = kept.evictAll()

    /**
     * A lit scene's two frames for a screen of [w] by [h], from memory, from the disk, or rendered now (a second or two:
     * call it off the main thread). Null for a scene that isn't lit.
     */
    fun frames(scene: Scene, tones: Tones, w: Int, h: Int, limit: Int = LIVE_WIDTH): Frames? {
        // An animated scene's two frames are its motion's first and last moments.
        val lit = scene.lit ?: scene.live?.let { live -> Lit { t, home, aspect -> live.shader(t, scene.timeAt(if (home) 1f else 0f), aspect) } } ?: return null
        val rw = minOf(w, limit).coerceAtLeast(1); val rh = (h.toLong() * rw / w.coerceAtLeast(1)).toInt().coerceAtLeast(1)
        val key = "${scene.id}-${scene.tones.indexOf(tones)}-${rw}x$rh-v3"
        kept.get(key)?.let { return it }
        val dir = store
        fun file(m: String) = dir?.let { java.io.File(it, "$key-$m.png") }
        val fromDisk = runCatching {
            // Only whole frames at the size wanted: anything else (cut short as it was written) is drawn again.
            fun whole(bm: Bitmap?) = bm?.takeIf { it.width == rw && it.height == rh }
            val a = whole(file("lock")?.takeIf { it.exists() }?.let { android.graphics.BitmapFactory.decodeFile(it.path) })
            val b = whole(file("home")?.takeIf { it.exists() }?.let { android.graphics.BitmapFactory.decodeFile(it.path) })
            if (a != null && b != null) Frames(a, b) else null
        }.getOrNull()
        val f = fromDisk ?: run {
            val aspect = rh.toFloat() / rw
            val home = Raster.paint(rw, rh, lit.shader(tones, true, aspect))
            // A still picture is the same at both moments: rendered once.
            val lock = if (scene.kind == SceneKind.Still) home else Raster.paint(rw, rh, lit.shader(tones, false, aspect))
            Frames(lock, home).also { made ->
                if (dir != null) runCatching {
                    dir.mkdirs()
                    // Written aside, then moved into place whole: a write cut short never stands as the frame.
                    fun keep(m: String, bm: Bitmap) {
                        val to = file(m)!!; val tmp = java.io.File(to.path + ".tmp")
                        tmp.outputStream().use { bm.compress(Bitmap.CompressFormat.PNG, 100, it) }
                        if (!tmp.renameTo(to)) tmp.delete()
                    }
                    keep("lock", made.lock); keep("home", made.home)
                }
            }
        }
        kept.put(key, f)
        return f
    }

    /**
     * Draws [scene] at unlock progress [p]. A lit scene needs its [frames]; until they're ready its ground colour shows
     * instead, so nothing is ever blank.
     */
    fun draw(canvas: Canvas, w: Float, h: Float, scene: Scene, tones: Tones, p: Float, frames: Frames? = null) {
        val stage = Stage(canvas, w, h, tones, p.coerceIn(0f, 1f))
        scene.live?.let { live ->
            // An animated scene at rest: its lock or home frame, ready-made when there are frames, else rendered at full
            // size (for pictures, never for each frame of an unlock: see drawLive).
            val time = scene.timeAt(p)
            val image = frames?.let { if (p >= .5f) it.home else it.lock } ?: run {
                val wi = w.roundToInt().coerceAtLeast(1); val hi = h.roundToInt().coerceAtLeast(1)
                Raster.paint(wi, hi, live.shader(tones, time, hi.toFloat() / wi))
            }
            canvas.drawBitmap(image, null, android.graphics.RectF(0f, 0f, w, h), Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG))
            scene.overlay?.invoke(stage, time)
        }
        if (scene.lit != null) {
            if (frames == null) canvas.drawColor(tones[0]) else composite(canvas, w, h, frames, scene.reveal, ease(stage.p))
        }
        stage.apply(scene.paint)
        if (scene.grain > 0f) stage.grain(scene.grain)
    }

    /** How wide an animated scene is rendered for each frame before it's scaled up: its light is soft, so it scales cleanly. */
    private const val FRAME_WIDTH = 128

    /** The small picture an animated scene is rendered into for each frame, kept from one frame to the next. */
    class LiveBuffer(val screenW: Int, val screenH: Int) {
        val w = FRAME_WIDTH
        val h = (screenH.toLong() * FRAME_WIDTH / screenW.coerceAtLeast(1)).toInt().coerceAtLeast(1)
        val px = IntArray(w * h)
        val bitmap: Bitmap = createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    }

    /** One frame of an animated scene's unlock at [time] seconds: rendered small into [buffer], scaled up, then its sharp details and grain. */
    fun drawLive(canvas: Canvas, w: Float, h: Float, scene: Scene, tones: Tones, time: Float, buffer: LiveBuffer) {
        val live = scene.live ?: return draw(canvas, w, h, scene, tones, 1f)
        Raster.paintInto(buffer.px, buffer.w, buffer.h, live.shader(tones, time, buffer.h.toFloat() / buffer.w))
        buffer.bitmap.setPixels(buffer.px, 0, buffer.w, 0, 0, buffer.w, buffer.h)
        canvas.drawBitmap(buffer.bitmap, null, android.graphics.RectF(0f, 0f, w, h), buffer.paint)
        val stage = Stage(canvas, w, h, tones, 1f)
        scene.overlay?.invoke(stage, time)
        if (scene.grain > 0f) stage.grain(scene.grain)
    }

    private fun composite(c: Canvas, w: Float, h: Float, f: Frames, reveal: Reveal, q: Float) {
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        val dst = android.graphics.RectF(0f, 0f, w, h)
        if (q < 1f) c.drawBitmap(f.lock, null, dst, paint)
        if (q <= 0f) return
        if (q >= 1f) { c.drawBitmap(f.home, null, dst, paint); return }
        when (reveal) {
            Reveal.Fade -> { paint.alpha = (255 * q).roundToInt(); c.drawBitmap(f.home, null, dst, paint) }
            is Reveal.From -> {
                // A soft-edged circle of home's light grows from the source until even the farthest corner is inside it.
                val cx = reveal.x * w; val cy = reveal.y * h
                val far = maxOf(hypot(cx, cy), hypot(w - cx, cy), hypot(cx, h - cy), hypot(w - cx, h - cy))
                val feather = far * .55f
                val r = (q * (far + feather)).coerceAtLeast(1f)
                val image = BitmapShader(f.home, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                    setLocalMatrix(android.graphics.Matrix().apply { setScale(w / f.home.width, h / f.home.height) })
                }
                val mask = RadialGradient(cx, cy, r, intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT), floatArrayOf(0f, ((r - feather) / r).coerceIn(0f, .999f), 1f), Shader.TileMode.CLAMP)
                paint.shader = android.graphics.ComposeShader(image, mask, android.graphics.PorterDuff.Mode.DST_IN)
                c.drawRect(dst, paint)
            }
        }
    }

    /**
     * [scene] at the lock screen's moment (0) or home's (1) as a picture of [w] by [h], kept on disk: lit scenes take a
     * moment to render, and the picker shows two dozen of them.
     */
    fun picture(scene: Scene, tones: Tones, p: Float, w: Int, h: Int): Bitmap {
        val f = store?.let { java.io.File(it, "pic-${scene.id}-${scene.tones.indexOf(tones)}-${(p * 10).roundToInt()}-${w}x$h-v3.png") }
        f?.takeIf { it.exists() }?.let { file -> runCatching { android.graphics.BitmapFactory.decodeFile(file.path) }.getOrNull()?.takeIf { it.width == w && it.height == h }?.let { return it } }
        return render(scene, tones, p, w, h).also { b ->
            if (f != null && (scene.lit != null || scene.live != null)) runCatching {
                f.parentFile?.mkdirs()
                // Moved into place whole, as the frames are (see frames).
                val tmp = java.io.File(f.path + ".tmp")
                tmp.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
                if (!tmp.renameTo(f)) tmp.delete()
            }
        }
    }

    /** [scene] at progress [p] as a picture of [w] by [h], rendering what it needs at that size (off the main thread). */
    fun render(scene: Scene, tones: Tones, p: Float, w: Int, h: Int): Bitmap {
        val out = createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val frames = scene.lit?.let { lit ->
            val aspect = h.toFloat() / w
            // Only the moments this picture shows; a still picture has only one.
            val lock = if (p < 1f && scene.kind != SceneKind.Still) Raster.paint(w, h, lit.shader(tones, false, aspect)) else null
            val home = if (p > 0f || scene.kind == SceneKind.Still) Raster.paint(w, h, lit.shader(tones, true, aspect)) else null
            Frames(lock ?: home!!, home ?: lock!!)
        }
        draw(Canvas(out), w.toFloat(), h.toFloat(), scene, tones, p, frames)
        return out
    }
}

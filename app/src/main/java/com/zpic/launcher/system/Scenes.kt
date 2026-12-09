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
)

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

/** A desert from just above the sand: dunes running to the horizon, by moonlight, then in low golden sun. */
private val dunes = Scene(
    "dunes", "Dunes", "Moonlit dunes warm into golden hour",
    listOf(
        // Night sky top and low, moonlight; day sky top and low, sunlight; the sand.
        Tones("Sahara", 0xFF040714, 0xFF1A2140, 0xFF8EA6E0, 0xFF3A6EA8, 0xFFF3C79B, 0xFFFFD6A0, 0xFFD69A5E),
        Tones("Gypsum", 0xFF05070C, 0xFF1A1E28, 0xFFA8B8D8, 0xFF7FA8D0, 0xFFEEF1F2, 0xFFFFF2DE, 0xFFE6E0D4),
        Tones("Rose", 0xFF090611, 0xFF2A1F38, 0xFFB4A2E0, 0xFF8A6FA8, 0xFFF6C4B0, 0xFFFFCDB4, 0xFFD49080),
    ),
    intArrayOf(3, 4, 6),
    lit = Lit { t, home, aspect ->
        val c = t.lit()
        val top = c[if (home) 3 else 0]; val low = c[if (home) 4 else 1]; val light = c[if (home) 5 else 2]; val sand = c[6]
        // A low sun from the right and ahead; the moon higher, from the left.
        val (lx, ly, lz) = (if (home) floatArrayOf(.36f, .13f, .92f) else floatArrayOf(-.34f, .15f, .93f)).let { v -> val l = Raster.length(v[0], v[1], v[2]); floatArrayOf(v[0] / l, v[1] / l, v[2] / l) }
        val intensity = if (home) 1.35f else .32f
        val ambient = if (home) .3f else .09f
        // Camera: just above the sand, looking a little down toward the horizon.
        val ey = 2.4f; val pitch = -.07f
        val cp = kotlin.math.cos(pitch); val sp = kotlin.math.sin(pitch)
        val focal = 2.2f
        fun dune(v: Float) = .5f + .5f * sin(v + .9f * sin(v))
        fun height(x: Float, z: Float): Float {
            val w = Raster.fbm(x * .05f, z * .05f, 2) * 2.2f
            return 1.25f * dune((x * .86f + z * .5f) * .42f + w) + .45f * dune((x * -.3f + z * .95f) * .9f + w * 1.4f)
        }
        // The sun's place in the sky, for the glow, as it would appear on screen.
        val sunU = lx / lz * focal; val sunV = (ly - sp * lz) / lz * focal
        Raster.Shader { x, y, out ->
            val u = (x - .5f) * 2f; val v = (aspect * .5f - y) * 2f + .25f * aspect
            // Ray from the camera: forward is +z, pitched down a little.
            var dx = u; var dy = v * cp + focal * sp; var dz = focal * cp - v * sp
            val dl = Raster.length(dx, dy, dz); dx /= dl; dy /= dl; dz /= dl
            fun sky(out: FloatArray) {
                val k = (dy * 3f + .1f).coerceIn(0f, 1f)
                Raster.mix(low, top, k.pow(.7f), out)
                val g = hypot(u - sunU, v - sunV)
                if (home) {
                    val glow = .7f * kotlin.math.exp(-g / .9f) + .9f * kotlin.math.exp(-g / .14f)
                    for (j in 0..2) out[j] += light[j] * glow * .6f
                    if (g < .07f) Raster.mix(out, floatArrayOf(light[0] * 1.6f, light[1] * 1.6f, light[2] * 1.6f), Raster.smooth(.07f, .06f, g), out)
                } else {
                    for (j in 0..2) out[j] += light[j] * .2f * kotlin.math.exp(-g / .45f)
                    if (g < .045f) Raster.mix(out, floatArrayOf(.85f, .88f, .96f), Raster.smooth(.045f, .038f, g), out)
                    val gx = (x * 170f).toInt(); val gy = (y * 170f).toInt()
                    if (Raster.hash(gx, gy) < .005f) { val b = (.3f + .6f * Raster.hash(gy, gx)) * k; for (j in 0..2) out[j] += b }
                }
            }
            if (dy > .02f) { sky(out); return@Shader }
            var tt = .3f; var hit = false; var px = 0f; var py = 0f; var pz = 0f
            for (i in 0 until 140) {
                px = dx * tt; py = ey + dy * tt; pz = dz * tt
                val gap = py - height(px, pz)
                if (gap < .004f * tt) { hit = true; break }
                tt += (gap * .55f).coerceIn(.02f, 2.5f)
                if (tt > 140f) break
            }
            if (!hit) { sky(out); return@Shader }
            val e = .03f
            val h0 = height(px, pz)
            var nx = -(height(px + e, pz) - h0) / e; var nz = -(height(px, pz + e) - h0) / e
            // Wind ripples, felt in the light but too fine to change the shape: long lines across the slope.
            val rip = kotlin.math.cos((px * .8f + pz * .6f) * 9f + Raster.noise(px * .3f, pz * .3f) * 3f) * .09f * kotlin.math.exp(-tt * .03f)
            nx += rip * .8f; nz += rip * .6f
            val nl = Raster.length(nx, 1f, nz); val sx = nx / nl; val sy = 1f / nl; val sz = nz / nl
            val diff = (sx * lx + sy * ly + sz * lz).coerceIn(0f, 1f)
            // Soft shadow: march toward the light over the sand.
            var shadow = 1f; var st = .15f
            for (i in 0 until 24) {
                val qx = px + lx * st; val qy = h0 + .02f + ly * st; val qz = pz + lz * st
                val gap = qy - height(qx, qz)
                shadow = minOf(shadow, 10f * gap / st)
                if (shadow < .01f) break
                st += (.18f + st * .12f)
                if (st > 18f) break
            }
            shadow = shadow.coerceIn(0f, 1f)
            for (j in 0..2) out[j] = sand[j] * (light[j] * intensity * diff * shadow + (low[j] * .6f + top[j] * .4f) * ambient * (.6f + .4f * sy))
            // Distance fills with the air's colour.
            // Into the sky's own colour in that direction, sun glow and all, so the far sand meets the horizon without a seam.
            val air = FloatArray(3); sky(air)
            Raster.mix(out, air, 1f - kotlin.math.exp(-tt * (if (home) .022f else .026f)), out)
        }
    },
    reveal = Reveal.From(.85f, .45f), grain = .05f,
)

/** Mountains in layers with real distance in the air between them: night over the range, then dawn. */
private val daybreak = Scene(
    "daybreak", "Daybreak", "Night lifts over the range and the sun clears the peaks",
    listOf(
        // Sky top and horizon at night, then by day; sun; far and near ridge at night, then by day; haze at night, then by day.
        Tones("Coast", 0xFF060A1C, 0xFF25284E, 0xFF2B5A8C, 0xFFF3C6A0, 0xFFFFF1D6, 0xFF2A2C57, 0xFF070917, 0xFF7E96B9, 0xFF18263F, 0xFF33355F, 0xFFE8B99C),
        Tones("Desert", 0xFF0D0716, 0xFF472140, 0xFF5E3C70, 0xFFF8BF8C, 0xFFFFE6B8, 0xFF3C1B36, 0xFF100711, 0xFFA95F6A, 0xFF371B2C, 0xFF542846, 0xFFECA68A),
        Tones("Alpine", 0xFF04101A, 0xFF1D3846, 0xFF3F7696, 0xFFF3DFC9, 0xFFFFF6E6, 0xFF183441, 0xFF051118, 0xFF85A4B4, 0xFF1D3D4A, 0xFF29485A, 0xFFDAD4C9),
    ),
    intArrayOf(2, 3, 8),
    lit = Lit { t, home, aspect ->
        val c = t.lit()
        val top = c[if (home) 2 else 0]; val hor = c[if (home) 3 else 1]; val sun = c[4]
        val far = c[if (home) 7 else 5]; val near = c[if (home) 8 else 6]; val haze = c[if (home) 10 else 9]
        val n = 5
        // Each rendering thread keeps its own: shared, the rows painted in parallel overwrote each other's ridges.
        val lines = ThreadLocal.withInitial { FloatArray(n) }
        val sunX = .66f; val sunY = .555f
        Raster.Shader { x, y, out ->
            val yn = y / aspect
            val ridges = lines.get()!!
            for (i in 0 until n) {
                val base = .56f + i * .072f
                val amp = .17f - i * .024f
                val f = i / (n - 1f)
                val k = x * (1.6f + i * .3f) + i * 13.7f
                // Far ranges peak sharply with fine detail; near ones roll, rounder and calmer, as hills do up close.
                val peak = (1f - kotlin.math.abs(Raster.noise(k, i * 5.1f))).pow(1.7f - .8f * f)
                val detail = (.3f - .18f * f) * (Raster.fbm(k * (2.7f - f), i * 3.3f, 3 - (f * 1.5f).toInt()) * .5f + .5f)
                ridges[i] = base - amp * (.75f * peak + detail)
            }
            var layer = -1
            for (i in n - 1 downTo 0) if (yn >= ridges[i]) { layer = i; break }
            if (layer < 0) {
                Raster.mix(top, hor, Raster.smooth(0f, .6f, yn).pow(1.3f), out)
                if (home) {
                    val d = hypot(x - sunX, yn - sunY)
                    val glow = .55f * kotlin.math.exp(-d / .2f) + .8f * kotlin.math.exp(-d / .045f)
                    for (j in 0..2) out[j] += sun[j] * glow
                    if (d < .03f) for (j in 0..2) out[j] = out[j] + (sun[j] * 1.6f - out[j]) * Raster.smooth(.03f, .026f, d)
                } else {
                    val gx = (x * 170f).toInt(); val gy = (yn * 380f).toInt()
                    val r = Raster.hash(gx, gy)
                    if (r < .006f) { val b = (.35f + .65f * Raster.hash(gy, gx)) * (1f - yn / .6f).coerceAtLeast(0f) * .9f; for (j in 0..2) out[j] += b }
                }
                return@Shader
            }
            val f = layer / (n - 1f)
            Raster.mix(far, near, f.pow(.8f), out)
            Raster.mix(out, haze, (1f - f).pow(1.4f) * .72f, out)
            // Lower in each range, a little darker, as the slopes turn away from the sky.
            val shadeBy = 1f - .2f * Raster.smooth(0f, .22f, yn - ridges[layer])
            for (j in 0..2) out[j] *= shadeBy
            // Haze pools at the foot of each range, in front of the next.
            // Along each range's smooth foot, not its jagged line, so the haze lies level instead of hanging in curtains.
            if (layer < n - 1) Raster.mix(out, haze, kotlin.math.exp(-((.56f + (layer + 1) * .072f - .05f) - yn).coerceAtLeast(0f) * 24f) * (if (home) .48f else .3f), out)
        }
    },
    reveal = Reveal.From(.66f, .555f), grain = .045f,
)

/** The curve of a planet from orbit: its night side edged in a thin line of air, then the sun breaking over the rim. */
private val horizon = Scene(
    "horizon", "Horizon", "Sunrise breaks over the edge of a planet",
    listOf(
        // Space; air; air near the sun; the night side; the day side; the rim.
        Tones("Earth", 0xFF020309, 0xFF3D8BFF, 0xFFFF9E5A, 0xFF02050B, 0xFF1D3D60, 0xFF9CCBFF),
        Tones("Mars", 0xFF060304, 0xFFFF7A4D, 0xFFFFC48C, 0xFF0A0505, 0xFF5B2B1F, 0xFFFFB28C),
        Tones("Aurora", 0xFF010605, 0xFF2EE6B0, 0xFFC4FF8C, 0xFF020807, 0xFF11433A, 0xFF8CFFD9),
    ),
    intArrayOf(0, 1, 2),
    lit = Lit { t, home, aspect ->
        val c = t.lit()
        val r = 1.45f
        val cx = .5f; val cy = aspect * .63f + r
        val sx = .73f
        val sy = cy - kotlin.math.sqrt(r * r - (sx - cx) * (sx - cx)) - .004f
        val lsx = sx - cx; val lsy = sy - cy; val lsz = -.32f * r
        val ll = Raster.length(lsx, lsy, lsz)
        Raster.Shader { x, y, out ->
            val dx = x - cx; val dy = y - cy
            val d = kotlin.math.sqrt(dx * dx + dy * dy)
            val alt = d - r
            val sd = hypot(x - sx, y - sy)
            val near = kotlin.math.exp(-sd / .38f)
            if (alt > 0f) {
                out[0] = c[0][0]; out[1] = c[0][1]; out[2] = c[0][2]
                val gx = (x * 220f).toInt(); val gy = (y * 220f).toInt()
                if (Raster.hash(gx, gy) < .0045f) { val b = .25f + .6f * Raster.hash(gy, gx); for (j in 0..2) out[j] += b * (if (home) .5f else 1f) }
                val glow = .95f * kotlin.math.exp(-alt / .022f) + .28f * kotlin.math.exp(-alt / .11f)
                val air = FloatArray(3); Raster.mix(c[1], c[2], if (home) near * .85f else 0f, air)
                val strength = if (home) .55f + 1.5f * near else .32f
                for (j in 0..2) out[j] += air[j] * glow * strength
                if (home) for (j in 0..2) out[j] += c[2][j] * (.9f * kotlin.math.exp(-sd / .06f) + .3f * kotlin.math.exp(-sd / .28f))
            } else {
                val nz = kotlin.math.sqrt((1f - (d / r) * (d / r)).coerceAtLeast(0f))
                val lambert = ((dx / r * lsx + dy / r * lsy + nz * lsz) / ll).coerceIn(0f, 1f)
                Raster.mix(c[3], c[4], if (home) lambert.pow(1.4f) else 0f, out)
                val rim = kotlin.math.exp(alt / .01f) * (if (home) .45f + 1.2f * near else .35f)
                for (j in 0..2) out[j] += c[5][j] * rim
            }
            if (home && sd < .016f) for (j in 0..2) out[j] = out[j] + (2.4f - out[j]) * Raster.smooth(.016f, .008f, sd)
        }
    },
    reveal = Reveal.From(.73f, .63f), grain = .04f,
)

/** A sheet of paper folded into crisp creases: in cool dim light when locked, then warm light raking across it. */
private val fold = Scene(
    "fold", "Fold", "Folded paper turns to the morning light",
    listOf(
        // Paper; its shade; light at night, light by day.
        Tones("Paper", 0xFFEFE9DF, 0xFF6F6A63, 0xFF7E93C4, 0xFFFFE7C4),
        Tones("Slate", 0xFFC9D2DC, 0xFF3C4654, 0xFF6F86C0, 0xFFFFF0DC),
        Tones("Clay", 0xFFE3B49A, 0xFF6B3A2C, 0xFF8A86C4, 0xFFFFE2C0),
    ),
    intArrayOf(0, 1, 3),
    lit = Lit { t, home, aspect ->
        val c = t.lit()
        val paper = c[0]; val shade = c[1]; val light = c[if (home) 3 else 2]
        val (lx, ly, lz) = (if (home) floatArrayOf(.62f, -.5f, .6f) else floatArrayOf(-.55f, -.35f, .76f)).let { v -> val l = Raster.length(v[0], v[1], v[2]); floatArrayOf(v[0] / l, v[1] / l, v[2] / l) }
        val power = if (home) 1.15f else .3f
        val amb = if (home) .34f else .1f
        // A few creases, each a straight line across the sheet with a flat facet either side: x, y (in heights), angle,
        // depth, and whether it folds up or down. Placed low, so the sheet lies flat behind the clock.
        val creases = listOf(
            floatArrayOf(.52f, .7f, 33f, .5f, 1f), floatArrayOf(.18f, .86f, -58f, .38f, -1f),
            floatArrayOf(.84f, .8f, 74f, .32f, 1f), floatArrayOf(.46f, .96f, 8f, .24f, -1f),
        ).map { cr -> val a = Math.toRadians(cr[2].toDouble()); floatArrayOf(cr[0], cr[1] * aspect, kotlin.math.cos(a).toFloat(), kotlin.math.sin(a).toFloat(), cr[3], cr[4]) }
        // A smooth |v|, so a crease is sharp to the eye but never aliased.
        fun height(px: Float, py: Float, calm: Float): Float {
            var h = .05f * (px + py * .3f)
            for (cr in creases) { val d = (px - cr[0]) * cr[3] - (py - cr[1]) * cr[2]; h += cr[5] * cr[4] * kotlin.math.sqrt(d * d + .00012f) }
            return h * calm
        }
        Raster.Shader { x, y, out ->
            val px = x; val py = y
            val calm = .35f + .65f * Raster.smooth(.05f, .55f, y / aspect)
            val h = height(px, py, calm)
            val e = .0015f
            val hx = height(px + e, py, calm); val hy = height(px, py + e, calm)
            val k = 1f
            val nx = -(hx - h) / e * k; val ny = -(hy - h) / e * k; val nl = Raster.length(nx, ny, 1f)
            val diff = ((nx * lx + ny * ly + lz) / nl).coerceIn(0f, 1f)
            // Valleys hold a little shadow; the fine tooth of the paper shows in the light.
            val lap = height(px - e, py, calm) + hx + height(px, py - e, calm) + hy - 4f * h
            val valley = (lap / (e * e) * .00025f).coerceIn(0f, .45f)
            val tooth = 1f + .035f * Raster.fbm(x * 70f, y * 70f, 2)
            val g = diff * (1f - valley)
            for (j in 0..2) out[j] = (shade[j] * (1f - g) * amb * 1.6f + paper[j] * light[j] * g * power + paper[j] * amb * .35f) * tooth
        }
    },
    reveal = Reveal.From(1.05f, -.05f), grain = .04f,
)

/** Soft clay forms on a seamless backdrop, in the near dark and then in daylight, with real soft shadows. */
private val forms = Scene(
    "forms", "Forms", "Clay shapes in the dark, then in soft daylight",
    listOf(
        // Backdrop; sphere; arch; pill; key light; sky light.
        Tones("Clay", 0xFFE9E1D6, 0xFFE07A5F, 0xFF3D405B, 0xFFF2CC8F, 0xFFFFF1DD, 0xFFD6E2F0),
        Tones("Sage", 0xFFDDE3D6, 0xFF8BA888, 0xFFF1E3C8, 0xFFC47F5B, 0xFFFFF6E5, 0xFFDDE6EE),
        Tones("Indigo", 0xFF1C1F2A, 0xFF6C7BFF, 0xFFFF8F70, 0xFFE8E3D9, 0xFFFFE3C4, 0xFF3A4458),
    ),
    intArrayOf(0, 1, 2),
    lit = Lit { t, home, aspect ->
        val c = t.lit()
        // Camera.
        val ex = 0f; val ey = 1.45f; val ez = -4.8f
        var fx = 0f - ex; var fy = 1.55f - ey; var fz = 0f - ez
        val fl0 = Raster.length(fx, fy, fz); fx /= fl0; fy /= fl0; fz /= fl0
        var rx = fz; var rz = -fx; val rl = Raster.length(rx, 0f, rz); rx /= rl; rz /= rl
        val ux = -fy * rz; val uy = fz * rx - fx * rz; val uz = fy * rx
        val focal = 3.1f
        // Light.
        val lx: Float; val ly: Float; val lz: Float
        if (home) { val l = Raster.length(.62f, .95f, -.5f); lx = .62f / l; ly = .95f / l; lz = -.5f / l }
        else { val l = Raster.length(-.75f, .55f, -.35f); lx = -.75f / l; ly = .55f / l; lz = -.35f / l }
        val key = if (home) floatArrayOf(c[4][0] * 1.25f, c[4][1] * 1.25f, c[4][2] * 1.25f) else floatArrayOf(.035f, .045f, .075f)
        val skyK = if (home) .55f else .05f
        fun smin(a: Float, b: Float, k: Float): Float { val h = (.5f + .5f * (b - a) / k).coerceIn(0f, 1f); return b + (a - b) * h - k * h * (1f - h) }
        fun sphere(x: Float, y: Float, z: Float) = Raster.length(x + .62f, y - .52f, z - .25f) - .52f
        fun arch(x: Float, y: Float, z: Float): Float { val q = kotlin.math.sqrt((x - .66f) * (x - .66f) + y * y) - .47f; return kotlin.math.sqrt(q * q + (z - .62f) * (z - .62f)) - .16f }
        fun pill(x: Float, y: Float, z: Float): Float {
            val ax = -.1f; val ay = .2f; val az = -.62f; val bx = .55f; val by = .2f; val bz = -.92f
            val pax = x - ax; val pay = y - ay; val paz = z - az; val bax = bx - ax; val bay = by - ay; val baz = bz - az
            val h = ((pax * bax + pay * bay + paz * baz) / (bax * bax + bay * bay + baz * baz)).coerceIn(0f, 1f)
            return Raster.length(pax - bax * h, pay - bay * h, paz - baz * h) - .2f
        }
        fun backdrop(y: Float, z: Float) = smin(y, 3.4f - z, 1.1f)
        fun scene(x: Float, y: Float, z: Float) = minOf(minOf(sphere(x, y, z), arch(x, y, z)), minOf(pill(x, y, z), backdrop(y, z)))
        Raster.Shader { x, y, out ->
            val u = (x - .5f) * 2f; val v = (aspect * .5f - y) * 2f
            var dx = fx * focal + rx * u + ux * v; var dy = fy * focal + uy * v; var dz = fz * focal + rz * u + uz * v
            val dl = Raster.length(dx, dy, dz); dx /= dl; dy /= dl; dz /= dl
            var t = 0f; var hit = false
            for (i in 0 until 90) {
                val d = scene(ex + dx * t, ey + dy * t, ez + dz * t)
                if (d < .0009f * (1f + t)) { hit = true; break }
                t += d; if (t > 16f) break
            }
            if (!hit) { for (j in 0..2) out[j] = c[0][j] * skyK * 1.3f; return@Shader }
            val px = ex + dx * t; val py = ey + dy * t; val pz = ez + dz * t
            val e = .0015f
            val nx = scene(px + e, py, pz) - scene(px - e, py, pz)
            val ny = scene(px, py + e, pz) - scene(px, py - e, pz)
            val nz = scene(px, py, pz + e) - scene(px, py, pz - e)
            val nl = Raster.length(nx, ny, nz)
            val sx = nx / nl; val sy = ny / nl; val sz = nz / nl
            val ds = sphere(px, py, pz); val da = arch(px, py, pz); val dp = pill(px, py, pz)
            // Whichever surface is nearest: a hit lands a hair short of the surface, and a fixed threshold let the backdrop's
            // colour show through in contour lines.
            val db = backdrop(py, pz)
            val albedo = when (minOf(minOf(ds, da), minOf(dp, db))) { ds -> c[1]; da -> c[2]; dp -> c[3]; else -> c[0] }
            // Soft shadow toward the light.
            // Started a hair off the surface, so a shape doesn't shadow itself in rings.
            val ox = px + sx * .012f; val oy = py + sy * .012f; val oz = pz + sz * .012f
            var shadow = 1f; var st = .03f
            for (i in 0 until 36) {
                val h = scene(ox + lx * st, oy + ly * st, oz + lz * st)
                shadow = minOf(shadow, 9f * h / st)
                st += h.coerceIn(.015f, .22f)
                if (shadow < .002f || st > 6f) break
            }
            shadow = shadow.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
            // Ambient occlusion from a few steps out along the normal.
            var ao = 0f; var w = 1f
            for (i in 1..5) { val hh = .04f * i; ao += w * (hh - scene(px + sx * hh, py + sy * hh, pz + sz * hh)); w *= .6f }
            ao = (1f - 3.2f * ao).coerceIn(0f, 1f)
            val diff = (sx * lx + sy * ly + sz * lz).coerceIn(0f, 1f)
            val sky = (.55f + .45f * sy) * ao * skyK
            for (j in 0..2) out[j] = albedo[j] * (key[j] * diff * shadow + c[5][j] * sky + .015f)
            // The backdrop fades into one tone far away, so it reads as an endless studio sweep.
            Raster.mix(out, floatArrayOf(c[0][0] * skyK * 1.3f, c[0][1] * skyK * 1.3f, c[0][2] * skyK * 1.3f), (1f - kotlin.math.exp(-.012f * t * t)), out)
        }
    },
    reveal = Reveal.From(.95f, .15f), grain = .035f,
)

/** A total eclipse: the corona's streamers around the black moon, then the moon sliding off and day returning. */
private val eclipse = Scene(
    "eclipse", "Eclipse", "The moon slides off the sun and the sky fills with light",
    listOf(
        // Sky top and bottom locked, then on home; corona; sun; moon.
        Tones("Gold", 0xFF020309, 0xFF090A17, 0xFF0C1631, 0xFF2C3D62, 0xFFFFD69C, 0xFFFFF7EA, 0xFF06070D),
        Tones("Ice", 0xFF010409, 0xFF06101A, 0xFF0B2232, 0xFF2F586C, 0xFFBDE4FF, 0xFFF4FBFF, 0xFF050A10),
        Tones("Ember", 0xFF060203, 0xFF140608, 0xFF210B12, 0xFF5E2632, 0xFFFF9D7C, 0xFFFFEEE4, 0xFF0B0506),
    ),
    intArrayOf(3, 4, 5),
    lit = Lit { t, home, aspect ->
        val c = t.lit()
        val cx = .5f; val cy = aspect * .6f; val r = .135f
        Raster.Shader { x, y, out ->
            val yn = y / aspect
            Raster.mix(c[if (home) 2 else 0], c[if (home) 3 else 1], yn, out)
            val dx = x - cx; val dy = y - cy; val d = kotlin.math.sqrt(dx * dx + dy * dy); val rr = d / r
            if (!home) {
                if (rr > .98f) {
                    val a = kotlin.math.atan2(dy, dx)
                    val s = Raster.fbm(kotlin.math.cos(a) * 2.4f + 9f, kotlin.math.sin(a) * 2.4f + rr * 1.1f, 4) * .5f + .5f
                    val streak = s.pow(2.3f)
                    val corona = kotlin.math.exp(-(rr - 1f) * 2.2f) * (.18f + 1.5f * streak) + kotlin.math.exp(-(rr - 1f) * 11f) * 1.5f + kotlin.math.exp(-(rr - 1f) * .6f) * .06f
                    for (j in 0..2) out[j] += c[4][j] * corona * .85f
                }
            } else {
                val glow = kotlin.math.exp(-d / .26f) * .4f + kotlin.math.exp(-d / .075f) * .55f
                for (j in 0..2) out[j] += c[5][j] * glow
            }
        }
    },
    reveal = Reveal.Fade, grain = .04f,
    paint = {
        val m = ease(seg(.03f, 1f))
        val cx = w * .5f; val cy = h * .6f; val r = w * .135f
        // The sun itself, crisp, and the bead of light where it first shows past the moon's edge.
        c.drawCircle(cx, cy, r, pen().apply { shader = RadialGradient(cx, cy, r, intArrayOf(Color.WHITE, t[5], mixOk(t[5], t[4], .35f)), floatArrayOf(0f, .7f, 1f), Shader.TileMode.CLAMP) })
        glow(cx + r * .62f, cy - r * .78f, r * .9f, Color.WHITE, sin(PI.toFloat() * seg(0f, .32f)) * .9f)
        val mx = cx - r * 2.35f * m; val my = cy + r * 1.3f * m
        c.drawCircle(mx, my, r * 1.015f, pen().apply { shader = RadialGradient(mx + (cx - mx) * .25f, my + (cy - my) * .25f, r * 1.3f, intArrayOf(mixOk(t[6], t[3], .1f + .14f * m), t[6]), null, Shader.TileMode.CLAMP) })
        glow(cx, cy, r * 1.3f, t[5], .5f * ease(p))
    },
)

private val signal = Scene(
    "signal", "Signal", "A single dot swells into a lit sphere of dots",
    listOf(
        // Background; dots; the one accent dot.
        Tones("Night", 0xFF000000, 0xFFEDEDED, 0xFFE5322D),
        Tones("Paper", 0xFFECEAE4, 0xFF161616, 0xFFE5322D),
        Tones("Graphite", 0xFF1B1D21, 0xFFC9CDD3, 0xFFFF7A1A),
    ),
    intArrayOf(0, 1, 2), grain = 0f,
) {
    c.drawColor(t[0])
    val cols = 27
    val s = w / cols
    val rows = (h / s).toInt() + 1
    val q = ease(p)
    val cxCell = cols / 2; val cyCell = (h * .68f / s).toInt()
    val cx = (cxCell + .5f) * s; val cy = (cyCell + .5f) * s
    val radius = w * (.055f + .285f * q)
    // Lit from the upper left, as a desk lamp would.
    val lx = -.52f; val ly = -.62f; val lz = .59f
    val ink = pen().apply { color = t[1] }
    for (row in 0 until rows) for (col in 0 until cols) {
        val x = (col + .5f) * s; val y = (row + .5f) * s
        val d = hypot(x - cx, y - cy) / radius
        if (d < 1f) {
            val nx = (x - cx) / radius; val ny = (y - cy) / radius; val nz = sqrt((1f - d * d).coerceAtLeast(0f))
            val lit = (nx * lx + ny * ly + nz * lz).coerceIn(0f, 1f)
            ink.alpha = 255
            c.drawCircle(x, y, s * .44f * (.16f + .84f * lit), ink)
        } else {
            ink.alpha = 70
            c.drawCircle(x, y, s * .075f, ink)
        }
    }
    val ax = (cols - 5 + .5f) * s; val ay = ((h * .53f / s).toInt() + .5f) * s
    disc(ax, ay, s * .42f, t[2])
}

object Scenes {
    val all: List<Scene> = listOf(aura, dunes, daybreak, horizon, fold, forms, eclipse, signal)
    val default: Scene get() = all.first()
    fun byId(id: String?): Scene = all.firstOrNull { it.id == id } ?: default

    /** Where rendered frames are kept between runs, so the lock screen has its picture the moment the phone starts. */
    @Volatile var store: java.io.File? = null

    /** The widest a lit scene's frames are rendered for the live wallpaper and previews; they're soft, so they scale up cleanly. */
    private const val LIVE_WIDTH = 720

    private val kept by lazy { android.util.LruCache<String, Frames>(4) }

    /**
     * A lit scene's two frames for a screen of [w] by [h], from memory, from the disk, or rendered now (a second or two:
     * call it off the main thread). Null for a scene that isn't lit.
     */
    fun frames(scene: Scene, tones: Tones, w: Int, h: Int, limit: Int = LIVE_WIDTH): Frames? {
        val lit = scene.lit ?: return null
        val rw = minOf(w, limit).coerceAtLeast(1); val rh = (h.toLong() * rw / w.coerceAtLeast(1)).toInt().coerceAtLeast(1)
        val key = "${scene.id}-${scene.tones.indexOf(tones)}-${rw}x$rh-v1"
        kept.get(key)?.let { return it }
        val dir = store
        fun file(m: String) = dir?.let { java.io.File(it, "$key-$m.png") }
        val fromDisk = runCatching {
            val a = file("lock")?.takeIf { it.exists() }?.let { android.graphics.BitmapFactory.decodeFile(it.path) }
            val b = file("home")?.takeIf { it.exists() }?.let { android.graphics.BitmapFactory.decodeFile(it.path) }
            if (a != null && b != null) Frames(a, b) else null
        }.getOrNull()
        val f = fromDisk ?: run {
            val aspect = rh.toFloat() / rw
            Frames(Raster.paint(rw, rh, lit.shader(tones, false, aspect)), Raster.paint(rw, rh, lit.shader(tones, true, aspect))).also { made ->
                if (dir != null) runCatching {
                    dir.mkdirs()
                    file("lock")!!.outputStream().use { made.lock.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    file("home")!!.outputStream().use { made.home.compress(Bitmap.CompressFormat.PNG, 100, it) }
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
        if (scene.lit != null) {
            if (frames == null) canvas.drawColor(tones[0]) else composite(canvas, w, h, frames, scene.reveal, ease(stage.p))
        }
        stage.apply(scene.paint)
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
        val f = store?.let { java.io.File(it, "pic-${scene.id}-${scene.tones.indexOf(tones)}-${(p * 10).roundToInt()}-${w}x$h-v1.png") }
        f?.takeIf { it.exists() }?.let { file -> runCatching { android.graphics.BitmapFactory.decodeFile(file.path) }.getOrNull()?.let { return it } }
        return render(scene, tones, p, w, h).also { b ->
            if (f != null && scene.lit != null) runCatching { f.parentFile?.mkdirs(); f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        }
    }

    /** [scene] at progress [p] as a picture of [w] by [h], rendering what it needs at that size (off the main thread). */
    fun render(scene: Scene, tones: Tones, p: Float, w: Int, h: Int): Bitmap {
        val out = createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val frames = scene.lit?.let { lit ->
            val aspect = h.toFloat() / w
            // Only the moments this picture shows.
            val lock = if (p < 1f) Raster.paint(w, h, lit.shader(tones, false, aspect)) else null
            val home = if (p > 0f) Raster.paint(w, h, lit.shader(tones, true, aspect)) else null
            Frames(lock ?: home!!, home ?: lock!!)
        }
        draw(Canvas(out), w.toFloat(), h.toFloat(), scene, tones, p, frames)
        return out
    }
}

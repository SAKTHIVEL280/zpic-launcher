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
 * A wallpaper drawn at two moments: [Stage.p] 0 is the lock screen, 1 the home screen. Set still, the lock screen
 * shows the first and home the last; set moving, the one turns into the other as the phone unlocks.
 * [swatch] names the three colours that best show a colour set at a glance.
 */
class Scene(val id: String, val name: String, val about: String, val tones: List<Tones>, val swatch: IntArray, val paint: Stage.() -> Unit)

/** How long unlocking takes to turn the lock screen's frame into home's. */
const val UNLOCK_MS = 1500L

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

private val daybreak = Scene(
    "daybreak", "Daybreak", "Night lifts and the sun clears the hills",
    listOf(
        // Night sky top, middle, horizon; day sky top, middle, horizon; sun; far hill and near hill at night, then by day.
        Tones("Coast", 0xFF060A1C, 0xFF121A3A, 0xFF2E2C55, 0xFF2A5482, 0xFF86A4C6, 0xFFF4C7A0, 0xFFFFEDCB, 0xFF262852, 0xFF070A1A, 0xFF7088AC, 0xFF1C2B46),
        Tones("Desert", 0xFF0D0716, 0xFF2A1430, 0xFF4E2340, 0xFF5E3C70, 0xFFD5827A, 0xFFF8C38F, 0xFFFFE6B6, 0xFF3C1C36, 0xFF120812, 0xFFA65E69, 0xFF3D1E30),
        Tones("Alpine", 0xFF04101A, 0xFF0C2433, 0xFF1F3A48, 0xFF3F7696, 0xFFADC9D5, 0xFFF4DFC8, 0xFFFFF5E4, 0xFF183442, 0xFF061219, 0xFF809FB0, 0xFF21424F),
    ),
    intArrayOf(3, 5, 10),
) {
    val q = ease(p)
    val horizon = h * .7f
    vertical(intArrayOf(at(0, 3), at(1, 4), at(2, 5)), floatArrayOf(0f, .6f, 1f), 0f, horizon + h * .06f)
    stars(110, 11, horizon * .9f, 1f - seg(0f, .55f))
    val sunR = w * .068f
    val sx = w * .66f
    val sy = lerp(horizon + sunR * 1.8f, horizon - h * .11f, q)
    // The glow along the horizon comes up before the sun does.
    c.save(); c.scale(1f, .34f, sx, horizon)
    glow(sx, horizon, w * 1.15f, t[5], .16f + .5f * ease(seg(0f, .7f)))
    c.restore()
    glow(sx, sy, w * .6f, t[6], .08f + .55f * q)
    disc(sx, sy, sunR, mixOk(t[5], t[6], q))
    for (i in 0..3) {
        val f = i / 3f
        val base = horizon - h * .03f + i * h * .042f
        val amp = h * (.075f - i * .013f)
        val color = mixOk(at(7, 9), at(8, 10), f)
        val a = i * 1.9f + .4f
        land(color) { x ->
            val v = x / w
            // Far ridges are peaked like mountains, the near ones round like hills.
            val peaked = .6f * (1f - abs(sin(v * 3.4f + a))) + .28f * (1f - abs(sin(v * 7.9f + a * 1.3f))) + .12f * (.5f + .5f * sin(v * 19f + a))
            val round = .55f * (.5f + .5f * sin(v * 4.1f + a)) + .3f * (.5f + .5f * sin(v * 9.7f + a * 2.3f)) + .15f * (.5f + .5f * sin(v * 21f + a * .7f))
            base - amp * lerp(peaked, round, f).pow(1.35f)
        }
        // Haze settles in the valley in front of each far ridge, which is what makes the distance read.
        if (i < 3) vertical(intArrayOf(alpha(at(2, 5), 0f), alpha(at(2, 5), .2f - i * .05f)), null, base - amp * .4f, base + h * .05f)
    }
    grain(.05f)
}

private val eclipse = Scene(
    "eclipse", "Eclipse", "The moon slides off the sun and the sky fills with light",
    listOf(
        // Sky top and bottom locked, then on home; corona; sun; moon.
        Tones("Gold", 0xFF020309, 0xFF090A17, 0xFF0C1631, 0xFF2C3D62, 0xFFFFD69C, 0xFFFFF7EA, 0xFF06070D),
        Tones("Ice", 0xFF010409, 0xFF06101A, 0xFF0B2232, 0xFF2F586C, 0xFFBDE4FF, 0xFFF4FBFF, 0xFF050A10),
        Tones("Ember", 0xFF060203, 0xFF140608, 0xFF210B12, 0xFF5E2632, 0xFFFF9D7C, 0xFFFFEEE4, 0xFF0B0506),
    ),
    intArrayOf(3, 4, 5),
) {
    val q = ease(p)
    val m = ease(seg(.03f, 1f))
    val cx = w * .5f; val cy = h * .6f; val r = w * .135f
    vertical(intArrayOf(at(0, 2), at(1, 3)))
    glow(cx, cy, w * 1.3f, t[4], .05f + .3f * q)
    // The corona: brightest while the sun is covered, a ring of light around a black disc.
    glow(cx, cy, r * 3.3f, t[4], .62f - .22f * q)
    glow(cx, cy, r * 1.75f, t[5], .75f)
    c.drawCircle(cx, cy, r, pen().apply { shader = RadialGradient(cx, cy, r, intArrayOf(Color.WHITE, t[5], mixOk(t[5], t[4], .35f)), floatArrayOf(0f, .7f, 1f), Shader.TileMode.CLAMP) })
    // A bead of light where the sun first shows past the moon's edge.
    val bead = sin(PI.toFloat() * seg(0f, .32f))
    glow(cx + r * .62f, cy - r * .78f, r * .9f, Color.WHITE, bead * .9f)
    val mx = cx - r * 2.35f * m; val my = cy + r * 1.3f * m
    val mr = r * 1.015f
    // Faintly lit on the side the sun is, as it pulls away.
    c.drawCircle(mx, my, mr, pen().apply { shader = RadialGradient(mx + (cx - mx) * .25f, my + (cy - my) * .25f, mr * 1.3f, intArrayOf(mixOk(t[6], t[3], .1f + .14f * m), t[6]), null, Shader.TileMode.CLAMP) })
    // The sun, uncovered, blooms a little past its own edge.
    glow(cx, cy, r * 1.3f, t[5], .55f * q)
    grain(.045f)
}

private val bloom = Scene(
    "bloom", "Bloom", "A closed bud opens, ring by ring",
    listOf(
        // Background top and bottom; light behind; outer petal base and tip; inner petal base and tip; centre; stamens.
        Tones("Peony", 0xFF1A0E1A, 0xFF2D1528, 0xFFE67AA0, 0xFF8C2D59, 0xFFF5ABC6, 0xFFB43F6C, 0xFFFFD3E0, 0xFFF4BF58, 0xFFFFE8AC),
        Tones("Lotus", 0xFF06161A, 0xFF0C282D, 0xFF9FD8D0, 0xFF6E9D9A, 0xFFF5F2EA, 0xFF9CBCB7, 0xFFFFFFFF, 0xFFE7C36A, 0xFFFFF1C4),
        Tones("Marigold", 0xFF190E05, 0xFF2B1708, 0xFFFFB347, 0xFFB2531A, 0xFFFFB849, 0xFFD86F1D, 0xFFFFD580, 0xFF7A3B10, 0xFFFFE2A4),
    ),
    intArrayOf(1, 3, 4),
) {
    val q = ease(p)
    val cx = w * .5f; val cy = h * .69f
    vertical(intArrayOf(t[0], t[1]))
    glow(cx, cy, w * .95f, t[2], .07f + .22f * q)
    data class Ring(val n: Int, val len: Float, val wide: Float, val turn: Float, val from: Float, val to: Float, val base: Int, val tip: Int)
    val rings = listOf(
        Ring(9, w * .37f, .42f, 0f, 0f, .78f, t[3], t[4]),
        Ring(7, w * .27f, .46f, 22f, .1f, .9f, t[5], t[6]),
        Ring(5, w * .135f, .56f, 8f, .22f, 1f, t[6], mixOk(t[6], Color.WHITE, .4f)),
    )
    val petal = Path()
    // A bud's outer petals wrap round the inner ones; an open flower's inner petals lie on top of the outer.
    for (ring in if (q < .45f) rings.reversed() else rings) {
        val o = ease(seg(ring.from, ring.to))
        val mid = (ring.n - 1) / 2f
        // Side petals in front of the middle ones, so the closed bud wraps like a cup.
        (0 until ring.n).sortedBy { abs(it - mid) }.forEach { i ->
            val rel = i - mid
            // Shut, the petals stand close together, a tall bud; open, they spread all the way round.
            val angle = lerp(rel * 3.2f, rel * 360f / ring.n, o) + ring.turn * o
            val len = ring.len * (.68f + .32f * o)
            val wide = len * ring.wide * (.9f + .1f * o)
            petal.reset()
            petal.moveTo(0f, 0f)
            petal.cubicTo(wide * .95f, -len * .2f, wide * .78f, -len * .84f, 0f, -len)
            petal.cubicTo(-wide * .78f, -len * .84f, -wide * .95f, -len * .2f, 0f, 0f)
            c.save(); c.translate(cx, cy); c.rotate(angle)
            c.drawPath(petal, pen().apply {
                shader = LinearGradient(0f, 0f, 0f, -len, ring.base, ring.tip, Shader.TileMode.CLAMP)
                setShadowLayer(len * .07f, 0f, len * .025f, Color.argb(95, 0, 0, 0))
            })
            // A faint crease down the middle of each petal.
            c.drawLine(0f, -len * .14f, 0f, -len * .72f, pen().apply { style = Paint.Style.STROKE; strokeWidth = 2.2f * u; strokeCap = Paint.Cap.ROUND; color = alpha(ring.tip, .28f) })
            c.restore()
        }
    }
    // The heart shows only as the flower opens.
    disc(cx, cy, w * .042f * q, t[7])
    val st = Random(5)
    repeat(16) { i ->
        val a = i / 16f * 2f * PI.toFloat() + st.nextFloat() * .3f
        val d = w * (.022f + .03f * q) * (.75f + .25f * st.nextFloat())
        disc(cx + cos(a) * d, cy + sin(a) * d, u * 4.2f * q, t[8])
    }
    grain(.05f)
}

private val aperture = Scene(
    "aperture", "Aperture", "The blades turn and the iris opens onto light",
    listOf(
        // Background top and bottom; the light at its brightest and at its edge; blade highlight and shade; bezel light and dark.
        Tones("Graphite", 0xFF131416, 0xFF060607, 0xFFFFE4B4, 0xFFC0662C, 0xFF4D4F55, 0xFF18191C, 0xFF8F929A, 0xFF2A2C31),
        Tones("Steel", 0xFF0D131A, 0xFF04070A, 0xFFDAF1FF, 0xFF2D6B98, 0xFF48545F, 0xFF151B21, 0xFF94A4B4, 0xFF26303A),
        Tones("Brass", 0xFF16110A, 0xFF070503, 0xFFFFF2D2, 0xFF7C4C1C, 0xFF6D5B3D, 0xFF221A0F, 0xFFCBAA6B, 0xFF3D2F18),
    ),
    intArrayOf(1, 6, 2),
) {
    val q = ease(p)
    val cx = w * .5f; val cy = h * .6f; val r = w * .4f
    vertical(intArrayOf(t[0], t[1]))
    glow(cx, cy, w * 1.05f, t[3], .04f + .16f * q)
    // The barrel: a brushed ring, then a dark lip just outside the blades.
    c.drawCircle(cx, cy, r * 1.15f, pen().apply { shader = SweepGradient(cx, cy, intArrayOf(t[6], t[7], mixOk(t[6], t[7], .3f), t[7], t[6]), null) })
    disc(cx, cy, r * 1.035f, mixOk(t[7], Color.BLACK, .5f))
    c.save()
    val lens = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
    c.clipPath(lens)
    // The light behind the blades: barely there while shut, full once open.
    c.drawCircle(cx, cy, r, pen().apply { shader = RadialGradient(cx, cy - r * .12f, r * 1.05f, intArrayOf(mixOk(t[5], t[2], .2f + .8f * q), mixOk(t[5], t[3], .25f + .75f * q), mixOk(t[5], Color.BLACK, .3f)), floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP) })
    val n = 7
    val hole = r * .84f * q
    val twist = (1f - q) * 52f
    val far = r * 2.4f
    val blade = Path()
    for (k in 0 until n) {
        val a0 = Math.toRadians((360.0 * k / n) + twist).toFloat()
        val a1 = Math.toRadians((360.0 * (k + 1) / n) + twist).toFloat()
        val v0x = cx + cos(a0) * hole; val v0y = cy + sin(a0) * hole
        val v1x = cx + cos(a1) * hole; val v1y = cy + sin(a1) * hole
        val mid = (a0 + a1) / 2f
        // Along the aperture's edge (from the next corner back to this one), and straight out from it.
        val ex = cos(mid - PI.toFloat() / 2f); val ey = sin(mid - PI.toFloat() / 2f)
        val nx = cos(mid); val ny = sin(mid)
        blade.reset()
        blade.moveTo(v1x, v1y)
        blade.lineTo(v0x, v0y)
        blade.lineTo(v0x + ex * far, v0y + ey * far)
        blade.lineTo(v0x + ex * far + nx * far, v0y + ey * far + ny * far)
        blade.lineTo(v1x + nx * far, v1y + ny * far)
        blade.close()
        val mx = (v0x + v1x) / 2f; val my = (v0y + v1y) / 2f
        c.drawPath(blade, pen().apply {
            shader = LinearGradient(mx, my, mx + nx * r * .9f, my + ny * r * .9f, t[4], t[5], Shader.TileMode.CLAMP)
            setShadowLayer(r * .045f, 0f, 0f, Color.argb(150, 0, 0, 0))
        })
        // The blade's leading edge catches the light.
        c.drawLine(v1x, v1y, v0x + ex * far, v0y + ey * far, pen().apply { style = Paint.Style.STROKE; strokeWidth = 1.6f * u; color = Color.argb(34, 255, 255, 255) })
    }
    c.restore()
    // A highlight on the barrel's upper left, where a lamp would catch it.
    c.drawArc(cx - r * 1.1f, cy - r * 1.1f, cx + r * 1.1f, cy + r * 1.1f, 200f, 55f, false, pen().apply { style = Paint.Style.STROKE; strokeWidth = r * .022f; strokeCap = Paint.Cap.ROUND; color = Color.argb(70, 255, 255, 255) })
    grain(.05f)
}

private val orbit = Scene(
    "orbit", "Orbit", "Planets in a line swing out to their own orbits",
    listOf(
        // Background top and bottom; star; starlight; orbit lines; four planets.
        Tones("Midnight", 0xFF03050C, 0xFF0B1024, 0xFFFFF4DC, 0xFFFFC27A, 0xFF8EA2D8, 0xFF9FB4FF, 0xFFE8B07C, 0xFF7FD1C3, 0xFFD58FB0),
        Tones("Dusk", 0xFF0E0712, 0xFF28122C, 0xFFFFF0E0, 0xFFFF9A6E, 0xFFE3A6C4, 0xFFF2C6A0, 0xFF9A86D9, 0xFFFFB4A0, 0xFF7AB8D8),
        Tones("Mono", 0xFF060606, 0xFF131313, 0xFFFFFFFF, 0xFFD9D9D9, 0xFFBDBDBD, 0xFFEDEDED, 0xFF9E9E9E, 0xFFCFCFCF, 0xFF7A7A7A),
    ),
    intArrayOf(1, 3, 5),
) {
    val q = ease(p)
    val cx = w * .5f; val cy = h * .64f
    vertical(intArrayOf(t[0], t[1]))
    stars(70, 23, h, .5f)
    val tilt = Math.toRadians(-14.0).toFloat()
    val radii = floatArrayOf(.17f, .27f, .375f, .49f)
    val sizes = floatArrayOf(.024f, .038f, .031f, .05f)
    val home = floatArrayOf(250f, 20f, 150f, 300f)
    val lock = 200f
    c.save(); c.rotate(Math.toDegrees(tilt.toDouble()).toFloat(), cx, cy)
    radii.forEach { a -> c.drawOval(cx - a * w, cy - a * w * .34f, cx + a * w, cy + a * w * .34f, pen().apply { style = Paint.Style.STROKE; strokeWidth = 2f * u; color = alpha(t[4], .1f + .14f * q) }) }
    c.restore()
    data class Body(val x: Float, val y: Float, val r: Float, val color: Int, val behind: Boolean)
    val bodies = radii.indices.map { i ->
        val o = ease(seg(i * .07f, .62f + i * .12f))
        val delta = (home[i] - lock + 360f) % 360f
        val th = Math.toRadians((lock + delta * o).toDouble()).toFloat()
        val ex = cos(th) * radii[i] * w; val ey = sin(th) * radii[i] * w * .34f
        Body(cx + ex * cos(tilt) - ey * sin(tilt), cy + ex * sin(tilt) + ey * cos(tilt), sizes[i] * w, t[5 + i], sin(th) < 0f)
    }
    fun drawBody(b: Body) = sphere(b.x, b.y, b.r, mixOk(b.color, Color.WHITE, .35f), b.color, mixOk(b.color, t[0], .82f), cx, cy)
    bodies.filter { it.behind }.forEach(::drawBody)
    glow(cx, cy, w * .75f, t[3], .22f + .22f * q)
    glow(cx, cy, w * .13f, t[2], .95f)
    disc(cx, cy, w * .03f, t[2])
    bodies.filterNot { it.behind }.forEach(::drawBody)
    grain(.04f)
}

private val paper = Scene(
    "paper", "Paper", "Cut-paper hills rise and a paper sun comes up",
    listOf(
        // Sky; sun; six layers from the back to the front.
        Tones("Sage", 0xFFEDE6D6, 0xFFE9B872, 0xFFCAD2B9, 0xFFAFBF9C, 0xFF8FA581, 0xFF6E8766, 0xFF4F6A4E, 0xFF34493A),
        Tones("Terracotta", 0xFFF2E4D6, 0xFFF2A65A, 0xFFE8C2A6, 0xFFD9A07F, 0xFFC27D5E, 0xFFA45E44, 0xFF7E4433, 0xFF56302A),
        Tones("Ink", 0xFFDCE3EA, 0xFFF3D9A4, 0xFFB7C5D4, 0xFF91A6BE, 0xFF6E87A6, 0xFF4F6A8C, 0xFF354E70, 0xFF1F3352),
    ),
    intArrayOf(0, 1, 5),
) {
    vertical(intArrayOf(t[0], mixOk(t[0], t[2], .35f)))
    val sun = ease(seg(.25f, 1f))
    val sy = lerp(h * .98f, h * .37f, sun)
    c.drawCircle(w * .72f, sy, w * .1f, pen().apply { color = t[1]; setShadowLayer(w * .02f, 0f, w * .006f, Color.argb(45, 0, 0, 0)) })
    val r = Random(31)
    for (i in 0..5) {
        val f1 = .55f + r.nextFloat() * .7f; val ph = r.nextFloat()
        val f2 = 1.6f + r.nextFloat() * 1.4f; val ph2 = r.nextFloat()
        val o = ease(seg(i * .055f, .6f + i * .06f))
        val base = lerp(h * (.86f + i * .022f), h * (.5f + i * .074f), o)
        val amp = h * (.05f - i * .004f)
        land(t[2 + i], shadow = w * .035f, shadowY = -h * .006f) { x ->
            val v = x / w
            base - amp * (.5f + .5f * cos(2f * PI.toFloat() * (v * f1 + ph))) * (.72f + .28f * cos(2f * PI.toFloat() * (v * f2 + ph2)))
        }
    }
    grain(.08f)
}

private val doorway = Scene(
    "doorway", "Doorway", "Light through the seam of a closed door, then the door swings open",
    listOf(
        // Wall top and bottom; floor; the light while shut and once open; the door; its frame.
        Tones("Amber", 0xFF15110F, 0xFF0C0A09, 0xFF080706, 0xFF9DB1D8, 0xFFFFC98A, 0xFF2B231D, 0xFF3B3028),
        Tones("Cool", 0xFF0F1317, 0xFF080A0D, 0xFF05070A, 0xFF8EA3C9, 0xFFDDEBFF, 0xFF1F262E, 0xFF2C3540),
        Tones("Rose", 0xFF171012, 0xFF0D090A, 0xFF090607, 0xFFB7A2CF, 0xFFFFBBA9, 0xFF2E2125, 0xFF3E2D32),
    ),
    intArrayOf(0, 6, 4),
) {
    val q = ease(p)
    // Low on the screen, so the bright doorway stays clear of the clock.
    val floorY = h * .85f
    val x0 = w * .35f; val x1 = w * .65f; val top = h * .52f
    val light = at(3, 4)
    vertical(intArrayOf(t[0], t[1]), null, 0f, floorY)
    vertical(intArrayOf(t[2], mixOk(t[2], Color.BLACK, .4f)), null, floorY, h)
    // The room catches the light as the door opens.
    glow((x0 + x1) / 2f, (top + floorY) / 2f, w * .75f, light, .04f + .18f * q)
    // The frame, a step proud of the wall.
    c.drawRect(x0 - w * .022f, top - w * .022f, x1 + w * .022f, floorY, pen().apply { color = t[6] })
    // What's beyond the door: bright, brightest low down where the light comes from.
    c.drawRect(x0, top, x1, floorY, pen().apply { shader = LinearGradient(0f, top, 0f, floorY, mixOk(light, t[1], .25f - .2f * q), mixOk(light, Color.WHITE, .25f * q), Shader.TileMode.CLAMP) })
    // The spill across the floor, widening towards you.
    val angle = q * 72f
    val open = cos(Math.toRadians(angle.toDouble())).toFloat()
    val edge = x0 + (x1 - x0) * open
    val spill = Path().apply {
        moveTo(edge, floorY); lineTo(x1, floorY)
        lineTo(x1 + (x1 - w * .5f) * 2.2f + w * .08f, h); lineTo(edge + (edge - w * .5f) * 2.2f - w * .02f, h); close()
    }
    if (q > .01f) c.drawPath(spill, pen().apply { shader = LinearGradient(0f, floorY, 0f, h, alpha(light, .55f * q), alpha(light, 0f), Shader.TileMode.CLAMP) })
    // The door itself, swinging towards you on its left hinge: its free edge grows taller as it comes closer.
    val near = (x1 - x0) * sin(Math.toRadians(angle.toDouble())).toFloat() * .16f
    val leaf = Path().apply { moveTo(x0, top); lineTo(edge, top - near); lineTo(edge, floorY + near); lineTo(x0, floorY); close() }
    // While it's shut, light shows only round its edges and under it.
    if (q < .99f) {
        val seam = 1f - q
        c.drawRect(x0, top, x1, floorY, pen().apply { style = Paint.Style.STROKE; strokeWidth = 3f * u; color = alpha(light, .55f * seam) })
        glow((x0 + x1) / 2f, floorY, (x1 - x0) * .9f, light, .35f * seam)
    }
    c.drawPath(leaf, pen().apply { shader = LinearGradient(x0, 0f, edge.coerceAtLeast(x0 + 1f), 0f, t[5], mixOk(t[5], light, .12f * q), Shader.TileMode.CLAMP) })
    c.drawLine(edge, top - near, edge, floorY + near, pen().apply { style = Paint.Style.STROKE; strokeWidth = 2.5f * u; color = alpha(light, .5f * q) })
    // A handle, catching what light there is.
    disc(x0 + (edge - x0) * .86f, (top + floorY) / 2f + h * .02f, w * .009f, mixOk(t[6], light, .35f))
    grain(.05f)
}

private val signal = Scene(
    "signal", "Signal", "A single dot swells into a lit sphere of dots",
    listOf(
        // Background; dots; the one accent dot.
        Tones("Night", 0xFF000000, 0xFFEDEDED, 0xFFE5322D),
        Tones("Paper", 0xFFECEAE4, 0xFF161616, 0xFFE5322D),
        Tones("Graphite", 0xFF1B1D21, 0xFFC9CDD3, 0xFFFF7A1A),
    ),
    intArrayOf(0, 1, 2),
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
    val all: List<Scene> = listOf(daybreak, eclipse, bloom, aperture, doorway, orbit, paper, signal)
    val default: Scene get() = all.first()
    fun byId(id: String?): Scene = all.firstOrNull { it.id == id } ?: default

    fun draw(canvas: Canvas, w: Float, h: Float, scene: Scene, tones: Tones, p: Float) {
        Stage(canvas, w, h, tones, p.coerceIn(0f, 1f)).apply(scene.paint)
    }

    fun render(scene: Scene, tones: Tones, p: Float, w: Int, h: Int): Bitmap {
        val out = createBitmap(w, h, Bitmap.Config.ARGB_8888)
        draw(Canvas(out), w.toFloat(), h.toFloat(), scene, tones, p)
        return out
    }
}

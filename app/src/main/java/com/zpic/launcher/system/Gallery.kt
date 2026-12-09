package com.zpic.launcher.system

import android.graphics.Color
import java.util.Random
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Zpic's wallpapers beyond Aura: twenty that move as the phone unlocks and sixty that stay still. Every one is painted by the pixel in linear
 * light (see Raster), dithered and finished with film grain, after what's current in phone wallpaper: grainy mesh
 * gradients, soft radial light, deep grounds that suit an OLED screen, lit forms. A moving one shows its first frame on
 * the lock screen, plays its motion as the phone unlocks (light drifts, orbs float, a halo turns, clouds pass) and rests
 * on its last frame on home. Nothing moves like liquid. Each comes in three colour sets, picked inside its sheet.
 */

// ---------------------------------------------------------------- Colour sets

/** Ground, four colours, then the brightest light. Every scene here reads its colours in that order. */
private val Ember = Tones("Ember", 0xFF0B0710, 0xFFFF6B3D, 0xFFFF2E63, 0xFF7A1CAC, 0xFFFFB86B, 0xFFFFE3C2)
private val Lagoon = Tones("Lagoon", 0xFF03111A, 0xFF19C2C9, 0xFF2D63FF, 0xFF0B8F9E, 0xFF8FE3FF, 0xFFE6FBFF)
private val Orchid = Tones("Orchid", 0xFF0E0716, 0xFFB14CFF, 0xFFFF5CC8, 0xFF4B2BD6, 0xFFFF9AE0, 0xFFF6E1FF)
private val Moss = Tones("Moss", 0xFF080D09, 0xFF93B864, 0xFF3D7A4C, 0xFFD8C176, 0xFF24492F, 0xFFF0E2AE)
private val Midnight = Tones("Midnight", 0xFF04060E, 0xFF3B5BFF, 0xFF7A3CFF, 0xFF1B2A6B, 0xFF7FB2FF, 0xFFE4ECFF)
private val Copper = Tones("Copper", 0xFF0F0906, 0xFFC8693A, 0xFFE8A15C, 0xFF6E2F1C, 0xFFF2C38B, 0xFFFFF0DC)
private val Polar = Tones("Polar", 0xFF02080D, 0xFF28F0B4, 0xFF2E8BFF, 0xFF9B5CFF, 0xFF7DFFDA, 0xFFE8FFF8)
private val Ruby = Tones("Ruby", 0xFF0D0406, 0xFFE0243C, 0xFFFF6A3D, 0xFF6A0F2A, 0xFFFF9C7A, 0xFFFFE5DA)
private val Glacier = Tones("Glacier", 0xFF050A11, 0xFF8FD3FF, 0xFF4F7CFF, 0xFFB9F2FF, 0xFF2B3F7A, 0xFFF2FBFF)
private val Saffron = Tones("Saffron", 0xFF110A02, 0xFFFFB000, 0xFFFF6A00, 0xFFB33F00, 0xFFFFD86B, 0xFFFFF4D6)
private val Graphite = Tones("Graphite", 0xFF08080A, 0xFF5A5F6E, 0xFF9AA0AE, 0xFF2A2D36, 0xFFD6DAE2, 0xFFFFFFFF)
private val Rosewood = Tones("Rosewood", 0xFF110A0C, 0xFFE8A39A, 0xFFC46A7A, 0xFFF3D2B8, 0xFF7A3A4E, 0xFFFFF1EA)
private val Paper = Tones("Paper", 0xFFEFE9DF, 0xFFE07A5F, 0xFF3D405B, 0xFF81B29A, 0xFFF2CC8F, 0xFFFFFFFF)
private val Mist = Tones("Mist", 0xFFE6ECF2, 0xFF8EA8C3, 0xFFC7B8EA, 0xFFA7D3C8, 0xFF5C6F8A, 0xFFFFFFFF)
private val Blush = Tones("Blush", 0xFFF6E7E4, 0xFFF4A6B0, 0xFFE86F8A, 0xFFFFD2B3, 0xFFB34A6A, 0xFFFFFFFF)
private val Sand = Tones("Sand", 0xFFEEE3D0, 0xFFD9A066, 0xFFB5653E, 0xFFF2CFA0, 0xFF7D4A2E, 0xFFFFFFFF)
private val Lilac = Tones("Lilac", 0xFFEBE5F6, 0xFFB39DFF, 0xFF7D6BFF, 0xFFF2B8E6, 0xFF4A3E9E, 0xFFFFFFFF)
private val Sage = Tones("Sage", 0xFFE6EBE0, 0xFF9DB58C, 0xFF5E7F5B, 0xFFD9D4A6, 0xFF34503A, 0xFFFFFFFF)

/** Colour sets with a deep ground, for scenes that are light in the dark: stars, halos, planets. */
private val darks = listOf(Ember, Lagoon, Orchid, Moss, Midnight, Copper, Polar, Ruby, Glacier, Saffron, Graphite, Rosewood)
/** Colour sets bright enough to lead, deep grounds first among them. */
private val vivid = listOf(Ember, Orchid, Lagoon, Polar, Ruby, Saffron, Midnight, Blush, Lilac, Copper, Glacier, Rosewood)
/** Every colour set, deep and pale grounds alike. */
private val anyGround = listOf(Ember, Paper, Lagoon, Mist, Orchid, Blush, Copper, Sand, Midnight, Lilac, Moss, Sage, Polar, Ruby, Glacier, Saffron, Rosewood, Graphite)

/** Three sets for the [i]th scene of a family, spread over [from] so neighbouring scenes don't look alike. */
private fun pick(from: List<Tones>, i: Int, stride: Int = 5): List<Tones> = listOf(from[(i * stride) % from.size], from[(i * stride + 2) % from.size], from[(i * stride + 7) % from.size])

// ---------------------------------------------------------------- Helpers

private const val TAU = 6.2831855f
private typealias Pal = Array<FloatArray>
private fun Tones.lin(): Pal = Array(c.size) { Raster.lin(c[it]) }
private fun put(out: FloatArray, c: FloatArray) { out[0] = c[0]; out[1] = c[1]; out[2] = c[2] }
private fun blend(out: FloatArray, c: FloatArray, k: Float) { val q = k.coerceIn(0f, 1f); for (j in 0..2) out[j] += (c[j] - out[j]) * q }
private fun add(out: FloatArray, c: FloatArray, k: Float) { for (j in 0..2) out[j] += c[j] * k }
private fun scale(out: FloatArray, k: Float) { for (j in 0..2) out[j] *= k }
private fun smooth(a: Float, b: Float, x: Float) = Raster.smooth(a, b, x)
private fun fract(x: Float) = x - floor(x)

/** Part [a] to [b] of an unlock [q] (0 to 1), eased in and out: the parts of a scene start and finish at their own moments. */
private fun beat(q: Float, a: Float = 0f, b: Float = 1f): Float { val k = ((q - a) / (b - a)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
private fun lerp(a: Float, b: Float, k: Float) = a + (b - a) * k

/** A scratch colour per thread: rows are rendered on every core at once, and one shared array raced (speckled pictures). */
private class Scratch { private val local = ThreadLocal.withInitial { FloatArray(3) }; fun get(): FloatArray = local.get()!! }

/** Colours [a] to [d] around a circle, [f] of the way round (0 to 1, wrapping), blended smoothly between neighbours. */
private fun around(p: Pal, f: Float, out: FloatArray) {
    val v = fract(f) * 4f
    val i = v.toInt().coerceIn(0, 3)
    val t = smooth(0f, 1f, v - i)
    val a = p[1 + i]; val b = p[1 + (i + 1) % 4]
    for (j in 0..2) out[j] = a[j] + (b[j] - a[j]) * t
}

/** A soft darkening toward the corners, keeping the eye in the middle. */
private fun vignette(out: FloatArray, x: Float, yn: Float, k: Float) {
    if (k <= 0f) return
    scale(out, 1f - k * smooth(.45f, 1.2f, hypot(x - .5f, (yn - .55f) * 1.25f) * 1.4f))
}

/** Pinpoint stars from a hashed grid, sharp at any size: [density] of the cells hold one. */
private fun stars(x: Float, y: Float, out: FloatArray, density: Float, k: Float, cells: Float = 160f) {
    val gx = x * cells; val gy = y * cells
    val ix = floor(gx).toInt(); val iy = floor(gy).toInt()
    val h = Raster.hash(ix, iy)
    if (h > 1f - density) {
        val sx = ix + .2f + .6f * Raster.hash(ix + 31, iy); val sy = iy + .2f + .6f * Raster.hash(ix, iy + 57)
        val d = hypot(gx - sx, gy - sy)
        val b = (h - (1f - density)) / density
        val s = exp(-d * d * 18f) * k * (.35f + .65f * b)
        for (j in 0..2) out[j] += s
    }
}

// ---------------------------------------------------------------- Families

/** A point of colour in a mesh, or a field of light: where (x across, y down, both 0 to 1), how far it reaches, which colour. */
private class Spot(
    val x: Float, val y: Float, val rx: Float, val ry: Float, val col: Int, val k: Float = .9f,
    /** How far it wanders when the scene moves, and how long one round takes, in seconds. */
    val ax: Float = 0f, val ay: Float = 0f, val period: Float = 60f, val phase: Float = 0f,
) {
    fun px(t: Float) = x + ax * sin(TAU * t / period + phase)
    fun py(t: Float) = y + ay * cos(TAU * t / (period * 1.27f) + phase * 1.7f)
}

/** Fields of colour over a ground, their edges softly irregular: a grainy mesh gradient. */
private fun mesh(p: Pal, aspect: Float, t: Float, spots: List<Spot>, warp: Float = .05f, vig: Float = .22f, octaves: Int = 3): Raster.Shader {
    val n = spots.size
    val sx = FloatArray(n) { spots[it].px(t) }; val sy = FloatArray(n) { spots[it].py(t) }
    val drift = t * .004f
    return Raster.Shader { x, y, out ->
        val yn = y / aspect
        val wx = warp * Raster.fbm(x * 1.3f + 3.1f + drift, yn * 1.3f, octaves); val wy = warp * Raster.fbm(x * 1.3f + 9.7f, yn * 1.3f + 2f - drift, octaves)
        put(out, p[0])
        for (i in 0 until n) {
            val s = spots[i]
            val dx = (x + wx - sx[i]) / s.rx; val dy = (yn + wy - sy[i]) / s.ry
            blend(out, p[s.col], s.k * exp(-(dx * dx + dy * dy)))
        }
        vignette(out, x, yn, vig)
    }
}

/** Light pouring in from off the edge, added rather than mixed, as a lens flare or a sunlit window is. */
private fun leaks(p: Pal, aspect: Float, t: Float, spots: List<Spot>, lift: Float = .03f): Raster.Shader {
    val n = spots.size
    val sx = FloatArray(n) { spots[it].px(t) }; val sy = FloatArray(n) { spots[it].py(t) }
    return Raster.Shader { x, y, out ->
        val yn = y / aspect
        put(out, p[0])
        add(out, p[4], lift * (1f - yn))
        for (i in 0 until n) {
            val s = spots[i]
            val dx = (x - sx[i]) / s.rx; val dy = (yn - sy[i]) / s.ry
            val d2 = dx * dx + dy * dy
            add(out, p[s.col], s.k * (exp(-d2) * .62f + exp(-d2 * .3f) * .12f))
        }
        vignette(out, x, yn, .18f)
    }
}

/** A ball: where (x across, y down, 0 to 1), its radius across the screen, its colour and rim light. */
private class Ball(
    val x: Float, val y: Float, val r: Float, val col: Int, val rim: Int,
    val ax: Float = 0f, val ay: Float = 0f, val period: Float = 50f, val phase: Float = 0f,
) {
    fun px(t: Float) = x + ax * sin(TAU * t / period + phase)
    fun py(t: Float) = y + ay * sin(TAU * t / (period * 1.31f) + phase * 2.1f)
}

/** Lit spheres over a soft ground: light from the upper left, a rim of a second colour, a glow around each. */
private fun balls(p: Pal, aspect: Float, t: Float, list: List<Ball>, glow: Float = .22f, edge: Float = .01f, bodies: Boolean = true): Raster.Shader {
    val n = list.size
    val bx = FloatArray(n) { list[it].px(t) }; val by = FloatArray(n) { list[it].py(t) * aspect }
    val lx = -.45f; val ly = -.6f; val lz = .66f
    val hx = lx; val hy = ly; val hz = lz + 1f
    val hl = sqrt(hx * hx + hy * hy + hz * hz)
    return Raster.Shader { x, y, out ->
        val yn = y / aspect
        put(out, p[0]); blend(out, p[4], .16f * yn * yn)
        for (i in 0 until n) {
            val b = list[i]
            val dx = (x - bx[i]) / b.r; val dy = (y - by[i]) / b.r
            val d = sqrt(dx * dx + dy * dy)
            if (d > 1f) {
                add(out, p[b.col], glow * exp(-(d - 1f) * 3.2f))
                // A soft shadow cast down and right.
                val sdx = dx - .18f; val sdy = dy - .32f
                scale(out, 1f - .22f * exp(-(sdx * sdx + sdy * sdy - 1f).coerceAtLeast(0f) * 2.5f))
            } else if (bodies) {
                val nz = sqrt(1f - d * d)
                val diff = (dx * lx + dy * ly + nz * lz).coerceAtLeast(0f)
                val spec = ((dx * hx + dy * hy + nz * hz) / hl).coerceAtLeast(0f).pow(46f)
                val rim = (1f - nz).pow(2.4f)
                val c = p[b.col]; val r = p[b.rim]; val hi = p[5]
                val col0 = c[0] * (.08f + .95f * diff) + r[0] * rim * .6f + hi[0] * spec * .7f
                val col1 = c[1] * (.08f + .95f * diff) + r[1] * rim * .6f + hi[1] * spec * .7f
                val col2 = c[2] * (.08f + .95f * diff) + r[2] * rim * .6f + hi[2] * spec * .7f
                val a = smooth(1f, 1f - edge / b.r, d)
                out[0] += (col0 - out[0]) * a; out[1] += (col1 - out[1]) * a; out[2] += (col2 - out[2]) * a
            }
        }
        vignette(out, x, yn, .2f)
    }
}

/** A sky to a horizon with the sun (or moon) in it, over still water or dark land. */
private fun horizon(p: Pal, aspect: Float, sunX: Float, sunY: Float, sunR: Float, line: Float, sea: Boolean): Raster.Shader = Raster.Shader { x, y, out ->
    val yn = y / aspect
    val sy = sunY * aspect
    val d = hypot(x - sunX, y - sy) / sunR
    if (yn < line) {
        val f = yn / line
        put(out, p[0]); blend(out, p[3], smooth(0f, .75f, f) * .7f); blend(out, p[1], smooth(.45f, 1f, f).pow(1.4f) * .85f)
        add(out, p[4], exp(-d * .55f) * .22f); add(out, p[5], exp(-d * 2.4f) * .5f)
        val disc = smooth(1.03f, .97f, d)
        blend(out, p[5], disc)
    } else {
        val depth = (yn - line) / (1f - line)
        put(out, p[0]); blend(out, p[3], .25f * (1f - depth))
        if (sea) {
            // The sun's path on the water: a column under it, broken into glints that shrink toward the shore.
            val col = exp(-((x - sunX) / (sunR * (1.3f + depth * 2.2f))).pow(2))
            val glint = (.5f + .5f * Raster.noise(x * 9f, yn * (70f + depth * 40f))).pow(3f)
            add(out, p[1], col * glint * 1.1f * (1f - depth * .7f))
            add(out, p[4], col * .12f)
        } else {
            scale(out, .55f - .25f * depth)
        }
    }
    // Haze along the horizon.
    add(out, p[1], exp(-abs(yn - line) * 38f) * .22f)
    vignette(out, x, yn, .16f)
}

/** Draped satin, lit from the upper left: a few broad folds that bend gently, their crests catching a sheen. */
private fun silk(p: Pal, aspect: Float, seed: Int, angle: Float, freq: Float): Raster.Shader {
    val ca = cos(angle); val sa = sin(angle); val s = seed.toFloat()
    fun h(x: Float, y: Float): Float {
        val u = x * ca + y * sa; val v = -x * sa + y * ca
        val f = u * freq + 1.3f * Raster.fbm(v * .7f + s, u * .35f, 2)
        return sin(f) * (.65f + .35f * sin(v * 1.4f + s))
    }
    val lx = -.48f; val ly = -.62f; val lz = .62f
    return Raster.Shader { x, y, out ->
        val e = .003f
        val gx = (h(x + e, y) - h(x - e, y)) / (2 * e); val gy = (h(x, y + e) - h(x, y - e)) / (2 * e)
        val k = .085f
        var nx = -gx * k; var ny = -gy * k; var nz = 1f
        val nl = sqrt(nx * nx + ny * ny + nz * nz); nx /= nl; ny /= nl; nz /= nl
        val diff = (nx * lx + ny * ly + nz * lz).coerceAtLeast(0f)
        val hz = nz * (lz + 1f) + nx * lx + ny * ly
        val spec = (hz / sqrt(lx * lx + ly * ly + (lz + 1f) * (lz + 1f))).coerceAtLeast(0f).pow(36f)
        val depth = h(x, y) * .5f + .5f
        put(out, p[1]); blend(out, p[4], (1f - depth) * .45f)
        scale(out, .1f + 1.05f * diff.pow(1.3f))
        add(out, p[2], spec * .18f); add(out, p[5], spec * .3f)
        vignette(out, x, y / aspect, .22f)
    }
}

/** Two or three colours fading into each other along [angle], with a soft light and heavy grain: a grainy gradient. */
private fun gradient(p: Pal, aspect: Float, angle: Float, a: Int, b: Int, c: Int, glowX: Float, glowY: Float, glow: Float): Raster.Shader {
    val ca = cos(angle); val sa = sin(angle)
    return Raster.Shader { x, y, out ->
        val yn = y / aspect
        val f = ((x - .5f) * ca + (yn - .5f) * sa * 1.6f + .5f).coerceIn(0f, 1f)
        put(out, p[a]); blend(out, p[b], smooth(0f, .55f, f)); blend(out, p[c], smooth(.45f, 1f, f))
        val d = hypot(x - glowX, (yn - glowY) * aspect)
        add(out, p[5], exp(-d * d * 6f) * glow)
        vignette(out, x, yn, .12f)
    }
}

/** Colour turning around a point, fading into the ground with distance: a conic gradient, softly lit at its heart. */
private fun conic(p: Pal, aspect: Float, cx: Float, cy: Float, twist: Float, reach: Float, t: Float = 0f, period: Float = 90f): Raster.Shader {
    val turn = t / period
    val scratch = Scratch()
    return Raster.Shader { x, y, out ->
        val col = scratch.get()
        val dx = x - cx; val dy = y / aspect - cy
        val r = hypot(dx, dy * aspect)
        val a = atan2(dy * aspect, dx) / TAU + .5f + twist * r + turn
        around(p, a, col)
        // The colours meet in a point at the centre; there they melt into its light instead.
        blend(col, p[5], exp(-r * r * 900f))
        put(out, p[0])
        blend(out, col, .92f * exp(-(r / reach).pow(2)))
        add(out, p[5], exp(-r * r * 60f) * .35f)
        vignette(out, x, y / aspect, .2f)
    }
}

/** Curtains of light hanging over a dark sky full of stars. */
private fun aurora(p: Pal, aspect: Float, seed: Int, base: Float, height: Float, t: Float = 0f): Raster.Shader {
    val s = seed.toFloat()
    return Raster.Shader { x, y, out ->
        val yn = y / aspect
        put(out, p[0]); blend(out, p[4], .18f * yn)
        stars(x, y, out, .03f, .9f * (1f - smooth(.4f, .9f, yn)))
        for (k in 0..1) {
            val yb = base + .1f * k + .07f * Raster.fbm(x * 1.4f + s + k * 5f + t * .006f, k * 3f, 3)
            val dy = yn - yb
            val v = if (dy < 0f) exp(dy / height) else exp(-dy * 28f)
            // Rays: brightness varies across, never along, as real curtains do.
            val ray = .5f + .5f * Raster.fbm(x * 12f + s + k * 11f, k * 7f + t * .01f, 2)
            val up = (-dy / height).coerceIn(0f, 1f)
            val c0 = p[1 + k]; val c1 = p[3]
            for (j in 0..2) out[j] += (c0[j] + (c1[j] - c0[j]) * up) * v * (.55f + .45f * ray) * (.8f - .25f * k)
        }
        vignette(out, x, yn, .15f)
    }
}

/** Ranges of hills going back into haze, under a low sun. */
private fun hills(p: Pal, aspect: Float, seed: Int, sunX: Float, sunY: Float, top: Float, layers: Int = 5): Raster.Shader {
    val s = seed.toFloat()
    val scratch = Scratch()
    return Raster.Shader { x, y, out ->
        val sky = scratch.get()
        val yn = y / aspect
        val d = hypot(x - sunX, (yn - sunY) * aspect)
        put(sky, p[0]); blend(sky, p[3], smooth(0f, .6f, yn) * .7f); blend(sky, p[1], smooth(.3f, .75f, yn) * .8f)
        add(sky, p[5], exp(-d * 9f) * .55f); add(sky, p[1], exp(-d * 2.2f) * .25f)
        put(out, sky)
        for (i in layers - 1 downTo 0) {
            val near = i / (layers - 1f)
            val ridge = top + i * (1f - top) / (layers + 1) * 1.15f + (.05f + .03f * near) * Raster.fbm(x * (1.6f + i * .7f) + s + i * 9.3f, i * 4.1f, 4)
            if (yn > ridge) {
                // Far ranges sink into the sky's haze; near ones keep their own colour, darker.
                put(out, p[4]); scale(out, .35f + .25f * (1f - near)); blend(out, sky, (1f - near) * .78f)
                // Mist settling in the valley just below each crest.
                blend(out, sky, exp(-(yn - ridge) * 26f) * .35f * (1f - near * .6f))
                break
            }
        }
        vignette(out, x, yn, .15f)
    }
}

/** A flat disc: where, how big, its colour shading toward a second. */
private class Disc(val x: Float, val y: Float, val r: Float, val col: Int, val to: Int)

/** Overlapping discs on a plain ground, each shading across itself and casting a faint shadow: quiet, graphic. */
private fun discs(p: Pal, aspect: Float, list: List<Disc>): Raster.Shader = Raster.Shader { x, y, out ->
    val yn = y / aspect
    put(out, p[0]); blend(out, p[5], .2f * (1f - yn))
    for (d in list) {
        val cy = d.y * aspect
        val sd = hypot(x - d.x - .012f, y - cy - .02f) / d.r
        scale(out, 1f - .16f * smooth(1.08f, .96f, sd))
        val dd = hypot(x - d.x, y - cy) / d.r
        val a = smooth(1f, 1f - .004f / d.r, dd)
        if (a > 0f) {
            val f = (((x - d.x) * .6f + (y - cy) * .8f) / d.r * .5f + .5f).coerceIn(0f, 1f)
            val c0 = p[d.col]; val c1 = p[d.to]
            for (j in 0..2) { val c = c0[j] + (c1[j] - c0[j]) * f; out[j] += (c - out[j]) * a }
        }
    }
    vignette(out, x, yn, .1f)
}

/**
 * The balls of a moving scene drawn sharp at full size over its small frame (which keeps only their glow and shadow):
 * scaled up from the small frame their edges showed steps. Lit from the upper left like the still ones.
 */
private fun orbs(list: List<Ball>): Stage.(Float) -> Unit = { time ->
    for (b in list) {
        val x = b.px(time) * w; val y = b.py(time) * h; val r = b.r * w
        val col = t[b.col]; val rim = t[b.rim]
        sphere(x, y, r, mixOk(col, t[5], .5f), col, mixOk(col, Color.BLACK, .8f), x - r * 1.1f, y - r * 1.5f)
        // Light wrapping round the far edge in the second colour, and the highlight.
        val rimPaint = pen().apply { shader = android.graphics.RadialGradient(x, y, r, intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, androidx.core.graphics.ColorUtils.setAlphaComponent(rim, 150)), floatArrayOf(0f, .74f, 1f), android.graphics.Shader.TileMode.CLAMP) }
        c.drawCircle(x, y, r, rimPaint)
        glow(x - r * .36f, y - r * .44f, r * .42f, t[5], .6f)
    }
}

/** A planet seen from space: lit from one side, edged with a thin line of air, against the stars. */
private fun planet(p: Pal, aspect: Float, cx: Float, cy: Float, r: Float, lightAngle: Float, ring: Boolean): Raster.Shader {
    val lx = cos(lightAngle); val ly = sin(lightAngle); val lz = .35f
    val ll = sqrt(lx * lx + ly * ly + lz * lz)
    return Raster.Shader { x, y, out ->
        val yn = y / aspect
        put(out, p[0])
        stars(x, y, out, .025f, .8f)
        val dx = (x - cx) / r; val dy = (y - cy * aspect) / r
        val d = sqrt(dx * dx + dy * dy)
        val litSide = ((dx * lx + dy * ly) / (d.coerceAtLeast(.001f) * sqrt(lx * lx + ly * ly)) * .5f + .5f)
        if (ring) {
            // A thin ring seen at a slant: behind the planet above its middle, in front below.
            val rx = dx * .94f + dy * .34f; val ry = (-dx * .34f + dy * .94f) * 4.2f
            val rr = sqrt(rx * rx + ry * ry)
            if ((d > 1f || ry > 0f) && rr in 1.35f..2.15f) {
                val band = smooth(1.35f, 1.45f, rr) * smooth(2.15f, 2.02f, rr) * (.55f + .45f * sin(rr * 40f))
                add(out, p[2], band * .45f * (.35f + .65f * litSide))
            }
        }
        if (d < 1f) {
            val nz = sqrt(1f - d * d)
            val diff = ((dx * lx + dy * ly + nz * lz) / ll).coerceAtLeast(0f)
            val band = Raster.fbm(dy * 5f + .3f * Raster.fbm(dx * 3f, dy * 3f, 2), dx * .6f, 3) * .5f + .5f
            val surf = FloatArray(3); put(surf, p[4]); blend(surf, p[1], band); blend(surf, p[2], smooth(.7f, 1f, band) * .6f)
            val lit = smooth(0f, .5f, diff)
            val a = smooth(1f, 1f - .004f / r, d)
            for (j in 0..2) { val c = surf[j] * (.02f + .98f * lit) + p[3][j] * (1f - nz).pow(3f) * .8f * litSide; out[j] += (c - out[j]) * a }
        }
        // The atmosphere: a bright thin line along the edge on the lit side, fading into space.
        val air = if (d >= 1f) exp(-(d - 1f) / .02f) * .9f + exp(-(d - 1f) / .12f) * .2f else exp(-(1f - d) / .015f) * .6f
        add(out, p[3], air * (.15f + .85f * litSide.pow(2f)))
        vignette(out, x, yn, .12f)
    }
}

/** A ring of light, brightest along a travelling arc, its colours turning around it. */
private fun halo(p: Pal, aspect: Float, cx: Float, cy: Float, r: Float, w: Float, t: Float = 0f, period: Float = 40f): Raster.Shader {
    val turn = t / period
    val scratch = Scratch()
    return Raster.Shader { x, y, out ->
        val col = scratch.get()
        val yn = y / aspect
        val dx = x - cx; val dy = y - cy * aspect
        val d = hypot(dx, dy)
        val ang = atan2(dy, dx) / TAU
        put(out, p[0]); add(out, p[4], .05f * exp(-d * 2f))
        if (d < r) scale(out, .8f)
        val ring = exp(-((d - r) / w).pow(2))
        val bloom = exp(-abs(d - r) / (w * 7f)) * (if (d < r) .18f else .32f)
        val arc = (.5f + .5f * cos((ang - turn) * TAU)).pow(2f)
        val k = .35f + .65f * arc
        around(p, ang + turn * .5f, col)
        // Inside the ring its glow is one quiet colour, so no wedges of colour show there.
        if (d < r) blend(col, p[4], .7f)
        add(out, col, (ring * 1.15f + bloom) * k)
        add(out, p[5], ring * ring * ring * .45f * k)
        vignette(out, x, yn, .15f)
    }
}

/** Soft clouds of glowing gas drifting slowly across deep space. Its stars are drawn sharp on top (see [twinkle]). */
private fun nebula(p: Pal, aspect: Float, seed: Int, t: Float, dirX: Float, dirY: Float, withStars: Boolean, detail: Int = 3, zoom: Float = 1f, spin: Float = 0f): Raster.Shader {
    val s = seed.toFloat()
    val ox = t * .012f * dirX; val oy = t * .012f * dirY
    val scratch = Scratch()
    // A camera over the clouds: [zoom] in toward the middle, turned by [spin] radians.
    val cx = .5f; val cy = aspect * .5f; val cs = cos(spin); val sn = sin(spin)
    return Raster.Shader { sx, sy, out ->
        val yn = sy / aspect
        val dx = (sx - cx) / zoom; val dy = (sy - cy) / zoom
        val x = cx + dx * cs - dy * sn; val y = cy + dx * sn + dy * cs
        put(out, p[0])
        if (withStars) stars(x, y, out, .03f, .85f)
        val v = Raster.fbm(x * 1.05f + s + ox, y * 1.05f + oy, detail + 1)
        val w = Raster.fbm(x * 2.2f + 7f + ox * 1.3f, y * 2.2f + s + oy * 1.3f, detail)
        val gas = smooth(-.25f, .85f, v + .3f * w)
        val tint = scratch.get(); put(tint, p[1]); blend(tint, p[2], smooth(-.4f, .6f, w))
        add(out, tint, gas.pow(1.7f) * .5f)
        add(out, p[3], smooth(.2f, .9f, v) * .12f)
        add(out, p[5], smooth(.55f, 1f, v) * .07f)
        scale(out, 1f - .3f * smooth(.25f, .75f, w) * gas)
        vignette(out, x, yn, .15f)
    }
}

/** Stars drawn sharp over a moving scene, each slowly brightening and dimming in its own time. */
private fun twinkle(n: Int, seed: Long): Stage.(Float) -> Unit = { time ->
    val r = Random(seed)
    val pen = pen()
    repeat(n) {
        val x = r.nextFloat() * w; val y = r.nextFloat() * h
        val big = r.nextFloat(); val speed = .3f + r.nextFloat() * .9f; val phase = r.nextFloat() * TAU
        val a = (.35f + .65f * (.5f + .5f * sin(time * speed + phase))) * (.4f + .6f * r.nextFloat())
        pen.color = Color.argb((255 * a).toInt().coerceIn(0, 255), 255, 255, 255)
        c.drawCircle(x, y, u * (1f + big * big * 2.4f), pen)
    }
}

// ---------------------------------------------------------------- Unlock choreography

/**
 * A pool of colour, or a beam of light, that travels as the phone unlocks: from where it waits on the lock screen
 * ([x0], [y0], [s0] times its size) to where it rests on home ([x1], [y1], [s1]), during part [a] to [b] of the unlock.
 */
private class Flow(
    val x0: Float, val y0: Float, val x1: Float, val y1: Float, val rx: Float, val ry: Float, val col: Int, val k: Float = .9f,
    val s0: Float = 1f, val s1: Float = 1f, val a: Float = 0f, val b: Float = 1f,
) {
    fun x(q: Float) = lerp(x0, x1, beat(q, a, b))
    fun y(q: Float) = lerp(y0, y1, beat(q, a, b))
    fun size(q: Float) = lerp(s0, s1, beat(q, a, b))
}

/**
 * Pools of colour that sweep into place as the phone unlocks, the whole field turning from [spin] radians and settling
 * from [zoom] times as near: a mesh gradient that visibly comes together, then rests.
 */
private fun gathering(p: Pal, aspect: Float, q: Float, flows: List<Flow>, spin: Float, zoom: Float, warp: Float = .05f): Raster.Shader {
    val n = flows.size
    val fx = FloatArray(n) { flows[it].x(q) }; val fy = FloatArray(n) { flows[it].y(q) }; val fs = FloatArray(n) { flows[it].size(q) }
    val e = beat(q)
    val turn = spin * (1f - e); val z = lerp(zoom, 1f, e)
    val cs = cos(turn); val sn = sin(turn)
    val cy = aspect * .5f
    val drift = q * .35f
    return Raster.Shader { sx, sy, out ->
        val ynScreen = sy / aspect
        val dx = (sx - .5f) / z; val dy = (sy - cy) / z
        val x = .5f + dx * cs - dy * sn; val yn = (cy + dx * sn + dy * cs) / aspect
        val wx = warp * Raster.fbm(x * 1.3f + 3.1f + drift, yn * 1.3f, 2); val wy = warp * Raster.fbm(x * 1.3f + 9.7f, yn * 1.3f + 2f - drift, 2)
        put(out, p[0])
        for (i in 0 until n) {
            val f = flows[i]
            val ddx = (x + wx - fx[i]) / (f.rx * fs[i]); val ddy = (yn + wy - fy[i]) / (f.ry * fs[i])
            blend(out, p[f.col], f.k * exp(-(ddx * ddx + ddy * ddy)))
        }
        vignette(out, sx, ynScreen, .22f)
    }
}

/** Beams of light that cross the screen as the phone unlocks, added rather than mixed, coming to rest where home has them. */
private fun beams(p: Pal, aspect: Float, q: Float, flows: List<Flow>, lift: Float = .03f): Raster.Shader {
    val n = flows.size
    val fx = FloatArray(n) { flows[it].x(q) }; val fy = FloatArray(n) { flows[it].y(q) }; val fs = FloatArray(n) { flows[it].size(q) }
    return Raster.Shader { x, y, out ->
        val yn = y / aspect
        put(out, p[0])
        add(out, p[4], lift * (1f - yn))
        for (i in 0 until n) {
            val f = flows[i]
            val dx = (x - fx[i]) / (f.rx * fs[i]); val dy = (yn - fy[i]) / (f.ry * fs[i])
            val d2 = dx * dx + dy * dy
            add(out, p[f.col], f.k * (exp(-d2) * .62f + exp(-d2 * .3f) * .12f))
        }
        vignette(out, x, yn, .18f)
    }
}

/**
 * An orb's flight as the phone unlocks: from [x0], [y0] at radius [r0] (across the screen) to [x1], [y1] at [r1],
 * bowed [bow] to one side along the way, during part [a] to [b] of the unlock.
 */
private class Flight(
    val x0: Float, val y0: Float, val r0: Float, val x1: Float, val y1: Float, val r1: Float, val col: Int, val rim: Int,
    val bow: Float = 0f, val a: Float = 0f, val b: Float = 1f,
) {
    fun at(q: Float): Ball {
        val k = beat(q, a, b)
        val dx = x1 - x0; val dy = y1 - y0; val len = hypot(dx, dy).coerceAtLeast(1e-4f)
        val side = bow * 4f * k * (1f - k)
        return Ball(lerp(x0, x1, k) - dy / len * side, lerp(y0, y1, k) + dx / len * side, lerp(r0, r1, k), col, rim)
    }
}

/** Stars over a moving camera, matching [nebula]'s: nearer ones (brighter) move a little more, as depth would. */
private fun starfield(n: Int, seed: Long, zoom: Float, spin: Float): Stage.(Float) -> Unit = { q ->
    val e = beat(q)
    val r = Random(seed)
    val pen = pen()
    val cx = w / 2f; val cy = h / 2f
    repeat(n) {
        val wx = r.nextFloat() * w; val wy = r.nextFloat() * h
        val big = r.nextFloat(); val speed = .3f + r.nextFloat() * .9f; val phase = r.nextFloat() * TAU; val dim = .4f + .6f * r.nextFloat()
        val depth = .55f + .45f * big
        val z = 1f + (lerp(zoom, 1f, e) - 1f) * depth
        val turn = -spin * (1f - e) * depth
        val cs = cos(turn); val sn = sin(turn)
        val x = cx + ((wx - cx) * cs - (wy - cy) * sn) * z; val y = cy + ((wx - cx) * sn + (wy - cy) * cs) * z
        if (x < -4f || y < -4f || x > w + 4f || y > h + 4f) return@repeat
        val a = (.35f + .65f * (.5f + .5f * sin(q * 7f * speed + phase))) * dim
        pen.color = Color.argb((255 * a).toInt().coerceIn(0, 255), 255, 255, 255)
        c.drawCircle(x, y, u * (1f + big * big * 2.4f), pen)
    }
}

// ---------------------------------------------------------------- The wallpapers

/**
 * Keeps the clock readable. On a deep ground the clock is white, so under where it sits (the top half or so) nothing
 * is let get brighter than white text can stand out from: a bright patch there is deepened, softly. A pale ground takes
 * dark text and is left as it is.
 */
private fun legible(inner: Raster.Shader, aspect: Float, ground: FloatArray): Raster.Shader {
    val dark = .2126f * ground[0] + .7152f * ground[1] + .0722f * ground[2] < .2f
    val cap = .19f
    return Raster.Shader { x, y, out ->
        inner.shade(x, y, out)
        // All of the clock's area, fading out just below it.
        val where = smooth(.66f, .52f, y / aspect)
        if (where <= 0f) return@Shader
        val l = .2126f * out[0] + .7152f * out[1] + .0722f * out[2]
        if (l <= cap) return@Shader
        // Middling colours, which neither white nor dark text reads on, go deeper anywhere; on a deep ground, where the
        // clock is white, so does anything bright. Pale colours on a pale ground keep their dark text.
        val k = if (dark) 1f else smooth(.62f, .5f, l)
        if (k > 0f) scale(out, 1f + (cap / l - 1f) * where * k)
    }
}

private fun still(id: String, name: String, about: String, tones: List<Tones>, grain: Float = .06f, shader: (Pal, Float) -> Raster.Shader) =
    Scene(id, name, about, tones, intArrayOf(0, 1, 2), lit = Lit { t, _, aspect -> t.lin().let { p -> legible(shader(p, aspect), aspect, p[0]) } }, grain = grain, kind = SceneKind.Still)

/**
 * A scene that moves as the phone unlocks. Its shader and overlay are given the unlock's eased progress, 0 on the lock
 * screen to 1 on home (plain, not eased: each part eases itself), rather than seconds: each one is choreographed over the unlock, not a slow loop sampled.
 */
private fun moving(id: String, name: String, about: String, tones: List<Tones>, grain: Float = .06f, overlay: (Stage.(Float) -> Unit)? = null, shader: (Pal, Float, Float) -> Raster.Shader) =
    Scene(id, name, about, tones, intArrayOf(0, 1, 2), grain = grain, kind = SceneKind.Animated, live = Live { t, q, aspect -> t.lin().let { p -> legible(shader(p, q, aspect), aspect, p[0]) } }, overlay = overlay, liveStart = 0f, liveSpan = 1f, selfEased = true)

/**
 * Twenty that move as the phone unlocks, each a short piece of choreography that ends on home's picture: colour that
 * sweeps together, orbs that fly into place, a ring of light that rises and opens, a camera drawing back through a
 * nebula, beams that cross the screen.
 */
internal val animatedScenes: List<Scene> = buildList {
    // Colour gathering: pools that start small and away, sweep in at their own moments, the field turning as it comes.
    val drifts = listOf(
        Triple(listOf(
            Flow(-.05f, 1.0f, .2f, .75f, .6f, .3f, 1, .95f, .5f, 1f, 0f, .8f), Flow(1.05f, .85f, .85f, .62f, .55f, .26f, 2, .9f, .5f, 1f, .1f, .9f),
            Flow(.5f, 1.15f, .5f, .95f, .7f, .25f, 3, .9f, .6f, 1f, .05f, .85f), Flow(.4f, -.1f, .4f, .42f, .45f, .22f, 4, .55f, .3f, 1f, .25f, 1f),
        ), .9f, 1.4f),
        Triple(listOf(
            Flow(.9f, -.2f, .1f, .2f, .55f, .3f, 1, .9f, .4f, 1f, 0f, .85f), Flow(-.3f, .3f, .9f, .45f, .5f, .3f, 2, .85f, .6f, 1f, .1f, 1f),
            Flow(1.2f, 1.1f, .3f, .85f, .6f, .28f, 3, .9f, .5f, 1f, .05f, .9f), Flow(.75f, 1.3f, .75f, .9f, .4f, .2f, 4, .7f, .2f, 1f, .3f, 1f),
        ), -1.1f, 1.5f),
        Triple(listOf(
            Flow(.5f, .5f, .5f, .5f, .55f, .35f, 1, .9f, .15f, 1.1f, 0f, .75f), Flow(.5f, .55f, .15f, .9f, .5f, .25f, 2, .9f, .2f, 1f, .1f, .95f),
            Flow(.5f, .45f, .85f, .15f, .45f, .25f, 3, .85f, .2f, 1f, .15f, 1f), Flow(.5f, .5f, .8f, .8f, .35f, .2f, 4, .6f, .1f, 1f, .2f, 1f),
        ), 1.6f, 1.2f),
        Triple(listOf(
            Flow(.3f, 1.25f, .3f, 1.0f, .8f, .32f, 1, .95f, .6f, 1f, 0f, .8f), Flow(.75f, 1.2f, .75f, .78f, .5f, .25f, 2, .85f, .5f, 1f, .12f, .9f),
            Flow(-.1f, .8f, .15f, .55f, .4f, .2f, 3, .6f, .5f, 1f, .2f, 1f), Flow(1.1f, .5f, .6f, .3f, .3f, .15f, 4, .4f, .5f, 1f, .3f, 1f),
        ), -.7f, 1.3f),
    )
    val driftNames = listOf(
        "Drift" to "Colour sweeps in from the corners and settles", "Wander" to "Colour crossing the screen as it turns into place",
        "Bloom" to "Colour opening out from the middle in a slow turn", "Low light" to "Light rising from below to pool low",
    )
    drifts.forEachIndexed { i, (flows, spin, zoom) ->
        add(moving("a-drift-$i", driftNames[i].first, driftNames[i].second, pick(vivid, i, 5)) { p, q, aspect -> gathering(p, aspect, q, flows, spin, zoom) })
    }
    // Orbs that fly in: each from off the screen or far smaller, on a gentle curve, arriving one after another.
    val flights = listOf(
        listOf(Flight(-.15f, 1.0f, .32f, .32f, .6f, .2f, 1, 3, .18f, 0f, .85f), Flight(1.3f, .2f, .05f, .72f, .44f, .12f, 2, 4, -.12f, .12f, .95f), Flight(.62f, 1.25f, .03f, .62f, .78f, .07f, 4, 1, .1f, .25f, 1f)),
        listOf(Flight(.5f, 1.45f, .5f, .5f, .7f, .26f, 1, 2, .1f, 0f, .9f), Flight(.85f, .25f, .02f, .2f, .52f, .07f, 3, 4, .3f, .2f, 1f)),
        listOf(Flight(-.1f, .95f, .15f, .25f, .8f, .15f, 1, 4, .05f, 0f, .7f), Flight(-.1f, .82f, .15f, .55f, .66f, .15f, 2, 4, .05f, .12f, .85f), Flight(-.1f, .69f, .15f, .82f, .54f, .15f, 3, 4, .05f, .25f, 1f)),
        listOf(Flight(.7f, .7f, .08f, .7f, .7f, .32f, 1, 3, 0f, 0f, .9f), Flight(.7f, .7f, .02f, .22f, .4f, .1f, 2, 4, .35f, .15f, 1f), Flight(.7f, .7f, .01f, .4f, .2f, .05f, 4, 1, -.3f, .3f, 1f)),
    )
    val floatNames = listOf(
        "Float" to "Lit orbs curving in from off the screen", "Moonlet" to "A world rising from below, its moon arriving after",
        "Procession" to "Three orbs filing in from the side", "Satellites" to "A sphere swelling as its companions fly out",
    )
    flights.forEachIndexed { i, list ->
        val overlay: Stage.(Float) -> Unit = { q -> orbs(list.map { it.at(q) })(this, 0f) }
        add(moving("a-float-$i", floatNames[i].first, floatNames[i].second, pick(darks, i, 5), overlay = overlay) { p, q, aspect -> balls(p, aspect, 0f, list.map { it.at(q) }, bodies = false) })
    }
    // A ring of light: rising and opening from a point, its bright arc running round as it does.
    // Start x, y, radius; end x, y, radius; width; turns.
    val halos = listOf(
        floatArrayOf(.5f, .78f, .04f, .5f, .5f, .3f, .012f, 1.25f), floatArrayOf(.5f, 1.15f, .12f, .5f, .72f, .38f, .02f, -1f),
        floatArrayOf(.2f, .8f, .05f, .68f, .36f, .22f, .01f, 1.5f), floatArrayOf(.5f, 1.08f, .3f, .5f, .98f, .55f, .016f, .75f),
    )
    val haloNames = listOf(
        "Halo" to "A ring of light opening out from a point", "Beacon" to "A wide ring rising, its light circling",
        "Orbit" to "A small ring climbing up to the side", "Rise" to "A great arc of light lifting from below",
    )
    halos.forEachIndexed { i, h ->
        add(moving("a-halo-$i", haloNames[i].first, haloNames[i].second, pick(darks, i + 3, 5)) { p, q, aspect ->
            val k = beat(q); val g = beat(q, 0f, .85f)
            halo(p, aspect, lerp(h[0], h[3], k), lerp(h[1], h[4], k), lerp(h[2], h[5], g), h[6] * lerp(2.2f, 1f, g), t = q * h[7], period = 1f)
        })
    }
    // A camera drawing back and turning through glowing gas, the stars moving with it.
    // Seed, drift x, drift y, start zoom, start turn.
    val nebulae = listOf(floatArrayOf(11f, 1f, .3f, 2.2f, .7f), floatArrayOf(23f, -.6f, 1f, 1.8f, -.9f), floatArrayOf(37f, .8f, -.7f, 2.6f, 1.2f), floatArrayOf(53f, -1f, -.2f, 1.6f, -.5f))
    val nebulaNames = listOf(
        "Nebula" to "Drawing back through glowing gas and stars", "Deep field" to "Pulling away from faint clouds as they turn",
        "Stardust" to "Out of a bright cloud, the stars wheeling past", "Veil" to "Back from a thin veil of gas crossing the stars",
    )
    nebulae.forEachIndexed { i, n ->
        add(moving("a-nebula-$i", nebulaNames[i].first, nebulaNames[i].second, pick(darks, i + 6, 5), overlay = starfield(140, 40L + i, n[3], n[4])) { p, q, aspect ->
            val e = beat(q)
            nebula(p, aspect, n[0].toInt(), q * 20f, n[1], n[2], withStars = false, detail = 2, zoom = lerp(n[3], 1f, e), spin = n[4] * (1f - e))
        })
    }
    // Beams of light crossing in from beyond the edges and coming to rest.
    val sweeps = listOf(
        listOf(Flow(-.35f, .12f, -.05f, .25f, .32f, .3f, 1, .95f, .7f, 1f, 0f, .85f), Flow(1.35f, .92f, 1.05f, .8f, .3f, .25f, 2, .75f, .7f, 1f, .1f, 1f)),
        listOf(Flow(-.4f, -.15f, .5f, -.05f, .4f, .2f, 1, .8f, .6f, 1f, 0f, .9f), Flow(1.4f, 1.15f, .25f, 1.05f, .35f, .16f, 3, .55f, .6f, 1f, .15f, 1f)),
        listOf(Flow(1.3f, .05f, 1.02f, .4f, .25f, .35f, 4, .95f, .6f, 1f, 0f, .85f), Flow(-.3f, 1.05f, -.02f, .72f, .22f, .25f, 2, .7f, .6f, 1f, .1f, 1f)),
        listOf(
            Flow(-.5f, .4f, .15f, .1f, .3f, .22f, 2, .75f, .6f, 1f, 0f, .8f), Flow(1.5f, .2f, .85f, .55f, .22f, .18f, 1, .6f, .6f, 1f, .1f, .9f),
            Flow(.45f, 1.6f, .45f, 1.05f, .35f, .18f, 4, .55f, .6f, 1f, .2f, 1f),
        ),
    )
    val sweepNames = listOf(
        "Sweep" to "Light sweeping in from opposite corners", "Daybreak light" to "Light passing over from the top and settling",
        "Leaning light" to "Light leaning in from both sides", "Passing light" to "Lights crossing in the dark and coming to rest",
    )
    sweeps.forEachIndexed { i, flows ->
        add(moving("a-sweep-$i", sweepNames[i].first, sweepNames[i].second, pick(darks, i + 2, 5)) { p, q, aspect -> beams(p, aspect, q, flows) })
    }
}

/** Sixty that stay still: twelve kinds of picture, five of each. */
internal val stillScenes: List<Scene> = buildList {
    // Meshes.
    val meshes = listOf(
        "Rising" to listOf(Spot(.2f, .9f, .55f, .25f, 1), Spot(.8f, .95f, .5f, .22f, 2), Spot(.5f, .72f, .45f, .2f, 3, .7f), Spot(.4f, 1.05f, .5f, .2f, 4, .8f)),
        "Crossing" to listOf(Spot(.05f, .1f, .5f, .3f, 1), Spot(.95f, .9f, .55f, .32f, 2), Spot(.5f, .5f, .35f, .2f, 3, .75f), Spot(.85f, .25f, .3f, .15f, 4, .6f)),
        "Corner glow" to listOf(Spot(1f, 0f, .7f, .4f, 1), Spot(.75f, .2f, .35f, .2f, 4, .7f), Spot(.1f, 1f, .3f, .18f, 2, .5f)),
        "Centre bloom" to listOf(Spot(.5f, .55f, .45f, .28f, 1), Spot(.35f, .45f, .25f, .15f, 2, .8f), Spot(.65f, .65f, .25f, .15f, 3, .8f), Spot(.5f, .55f, .12f, .07f, 5, .6f)),
        "Two shores" to listOf(Spot(.3f, -.02f, .7f, .2f, 1), Spot(.8f, .05f, .4f, .15f, 3, .8f), Spot(.7f, 1.02f, .7f, .2f, 2), Spot(.2f, .95f, .4f, .15f, 4, .8f)),
    )
    meshes.forEachIndexed { i, (name, spots) -> add(still("s-mesh-$i", name, "A grainy mesh of soft colour", pick(vivid, i + 1, 5)) { p, a -> mesh(p, a, 0f, spots) }) }
    // Orbs.
    val orbs = listOf(
        "Single orb" to listOf(Ball(.5f, .66f, .3f, 1, 3)),
        "Pair" to listOf(Ball(.36f, .6f, .22f, 1, 4), Ball(.7f, .42f, .14f, 2, 4)),
        "Trio" to listOf(Ball(.25f, .7f, .13f, 1, 4), Ball(.5f, .55f, .13f, 2, 4), Ball(.75f, .4f, .13f, 3, 4)),
        "Cluster" to listOf(Ball(.55f, .58f, .2f, 1, 3), Ball(.32f, .45f, .1f, 2, 4), Ball(.7f, .32f, .07f, 3, 4), Ball(.38f, .75f, .06f, 4, 1)),
        "Giant" to listOf(Ball(.75f, .85f, .55f, 1, 2), Ball(.25f, .3f, .06f, 3, 4)),
    )
    orbs.forEachIndexed { i, (name, list) -> add(still("s-orb-$i", name, "Lit spheres resting in soft light", pick(anyGround, i + 1, 7)) { p, a -> balls(p, a, 0f, list) }) }
    // Horizons.
    val horizons = listOf(
        Triple("Low sun", floatArrayOf(.5f, .6f, .07f, .64f), true), Triple("High sun", floatArrayOf(.62f, .3f, .05f, .66f), true),
        Triple("Sunset sea", floatArrayOf(.42f, .66f, .1f, .68f), true), Triple("Moonrise", floatArrayOf(.7f, .45f, .045f, .7f), false),
        Triple("First light", floatArrayOf(.3f, .7f, .06f, .69f), false),
    )
    horizons.forEachIndexed { i, (name, h, sea) -> add(still("s-horizon-$i", name, "A sun or moon over a quiet horizon", pick(darks, i, 5)) { p, a -> horizon(p, a, h[0], h[1], h[2], h[3], sea) }) }
    // Silk.
    val silks = listOf("Silk" to floatArrayOf(7f, .6f, 5f), "Drape" to floatArrayOf(13f, -.4f, 4f), "Satin" to floatArrayOf(19f, 1.2f, 6.5f), "Fold" to floatArrayOf(29f, .2f, 3.2f), "Billow" to floatArrayOf(41f, -1f, 4.5f))
    silks.forEachIndexed { i, (name, v) -> add(still("s-silk-$i", name, "Satin draped in soft folds, lit from the side", pick(darks, i + 4, 5), grain = .045f) { p, a -> silk(p, a, v[0].toInt(), v[1], v[2]) }) }
    // Conic.
    val conics = listOf("Dial" to floatArrayOf(.5f, .5f, 0f, .55f), "Swirl" to floatArrayOf(.5f, .55f, .6f, .6f), "Fan" to floatArrayOf(.1f, .95f, 0f, .9f), "Spin" to floatArrayOf(.7f, .3f, -.9f, .5f), "Sunburst" to floatArrayOf(.5f, 1.02f, .2f, .85f))
    conics.forEachIndexed { i, (name, v) -> add(still("s-conic-$i", name, "Colour turning around a point of light", pick(darks, i + 1, 5)) { p, a -> conic(p, a, v[0], v[1], v[2], v[3]) }) }
    // Aurora.
    val auroras = listOf("Northern lights" to floatArrayOf(3f, .45f, .2f), "Curtain" to floatArrayOf(8f, .55f, .3f), "Polar night" to floatArrayOf(17f, .62f, .14f), "Arc of light" to floatArrayOf(26f, .4f, .25f), "Glow on snow" to floatArrayOf(33f, .7f, .2f))
    auroras.forEachIndexed { i, (name, v) -> add(still("s-aurora-$i", name, "Curtains of light over a starry sky", pick(darks, i + 2, 5)) { p, a -> aurora(p, a, v[0].toInt(), v[1], v[2]) }) }
    // Hills.
    val ranges = listOf("Blue ridges" to floatArrayOf(5f, .7f, .42f, .52f), "Morning ranges" to floatArrayOf(12f, .3f, .38f, .48f), "Dusk hills" to floatArrayOf(21f, .5f, .5f, .58f), "Valley mist" to floatArrayOf(34f, .8f, .3f, .44f), "Far peaks" to floatArrayOf(47f, .45f, .33f, .4f))
    ranges.forEachIndexed { i, (name, v) -> add(still("s-hills-$i", name, "Ranges of hills fading into haze", pick(anyGround, i + 3, 7)) { p, a -> hills(p, a, v[0].toInt(), v[1], v[2], v[3]) }) }
    // Light leaks.
    val leakSets = listOf(
        "Light leak" to listOf(Spot(-.04f, .18f, .3f, .3f, 1), Spot(.08f, .3f, .12f, .15f, 4, .5f)),
        "Window light" to listOf(Spot(1.03f, .35f, .25f, .45f, 2), Spot(.92f, .32f, .1f, .25f, 5, .4f)),
        "Flare" to listOf(Spot(.85f, .1f, .35f, .25f, 1), Spot(.55f, .4f, .1f, .07f, 4, .5f), Spot(.35f, .62f, .06f, .04f, 2, .4f)),
        "Afterglow" to listOf(Spot(.5f, 1.05f, .55f, .2f, 1), Spot(.2f, 1f, .25f, .12f, 2, .6f)),
        "Side light" to listOf(Spot(-.05f, .6f, .22f, .3f, 3), Spot(1.05f, .22f, .2f, .2f, 1, .55f)),
    )
    leakSets.forEachIndexed { i, (name, spots) -> add(still("s-leak-$i", name, "Light spilling in from the edge", pick(darks, i + 3, 5)) { p, a -> leaks(p, a, 0f, spots) }) }
    // Grainy gradients.
    val grads = listOf(
        "Gradient" to floatArrayOf(.9f, 1f, 2f, 3f, .8f, .2f, .3f), "Dusk fade" to floatArrayOf(1.57f, 4f, 3f, 1f, .5f, .95f, .25f),
        "Corner light" to floatArrayOf(.6f, 3f, 1f, 4f, .1f, .1f, .35f), "Soft split" to floatArrayOf(-1.4f, 2f, 1f, 3f, .5f, .5f, .15f),
        "Duotone" to floatArrayOf(2.3f, 1f, 4f, 2f, .75f, .7f, .25f),
    )
    grads.forEachIndexed { i, (name, v) -> add(still("s-grad-$i", name, "Colours fading into each other, finely grained", pick(vivid, i + 6, 5), grain = .085f) { p, a -> gradient(p, a, v[0], v[1].toInt(), v[2].toInt(), v[3].toInt(), v[4], v[5], v[6]) }) }
    // Discs.
    val discSets = listOf(
        "Arcs" to listOf(Disc(.2f, 1.05f, .7f, 1, 4), Disc(.85f, .95f, .55f, 2, 1), Disc(.5f, .45f, .16f, 3, 5)),
        "Moons" to listOf(Disc(.35f, .4f, .22f, 1, 3), Disc(.62f, .58f, .22f, 2, 4)),
        "Stack" to listOf(Disc(.5f, .3f, .2f, 1, 4), Disc(.5f, .52f, .26f, 2, 1), Disc(.5f, .8f, .34f, 3, 2)),
        "Overlap" to listOf(Disc(.15f, .2f, .45f, 2, 1), Disc(.9f, .62f, .5f, 1, 3), Disc(.3f, .9f, .3f, 4, 2)),
        "Sunrise arcs" to listOf(Disc(.5f, 1.2f, .9f, 4, 1), Disc(.5f, 1.2f, .7f, 1, 2), Disc(.5f, 1.2f, .5f, 2, 3), Disc(.5f, .45f, .1f, 3, 5)),
    )
    discSets.forEachIndexed { i, (name, list) -> add(still("s-disc-$i", name, "Overlapping discs, quiet and graphic", pick(anyGround, i + 5, 7), grain = .07f) { p, a -> discs(p, a, list) }) }
    // Planets.
    val planets = listOf(
        "Planetrise" to floatArrayOf(.5f, 1.25f, .75f, -1.9f, 0f), "Limb" to floatArrayOf(-.15f, .55f, .7f, -.3f, 0f), "Night side" to floatArrayOf(.6f, .62f, .32f, 2.6f, 0f),
        "Ringed" to floatArrayOf(.5f, .55f, .22f, -2.4f, 1f), "Crescent" to floatArrayOf(.55f, .48f, .3f, .2f, 0f),
    )
    planets.forEachIndexed { i, (name, v) -> add(still("s-planet-$i", name, "A world seen from space, edged with air", pick(darks, i + 5, 5), grain = .05f) { p, a -> planet(p, a, v[0], v[1], v[2], v[3], v[4] > .5f) }) }
    // Halos and rings.
    val rings = listOf("Ring of light" to floatArrayOf(.5f, .5f, .3f, .01f), "Eclipse ring" to floatArrayOf(.5f, .42f, .2f, .006f), "Wide ring" to floatArrayOf(.5f, .6f, .42f, .02f), "Low ring" to floatArrayOf(.5f, 1.0f, .5f, .014f), "Offset ring" to floatArrayOf(.3f, .35f, .26f, .012f))
    rings.forEachIndexed { i, (name, v) -> add(still("s-ring-$i", name, "A thin ring of light in the dark", pick(darks, i + 6, 5)) { p, a -> halo(p, a, v[0], v[1], v[2], v[3], t = 7f + i * 5f) }) }
}

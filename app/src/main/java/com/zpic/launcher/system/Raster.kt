package com.zpic.launcher.system

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Painting by the pixel, for the scenes that are lit rather than drawn: terrain, fabric, clay, atmospheres. A shader
 * gets a point (x across from 0 to 1, y down from 0 to the screen's height over its width) and writes linear-light
 * red, green and blue. Rows are spread over every core, and the result is dithered as it's turned into colours, so
 * the long, soft gradients these scenes are made of never band.
 */
object Raster {
    fun interface Shader { fun shade(x: Float, y: Float, out: FloatArray) }

    fun paint(w: Int, h: Int, shader: Shader): Bitmap {
        val px = IntArray(w * h)
        java.util.stream.IntStream.range(0, h).parallel().forEach { row ->
            val out = FloatArray(3)
            val y = (row + .5f) / w
            var seed = row * 7919 + 17
            for (col in 0 until w) {
                out[0] = 0f; out[1] = 0f; out[2] = 0f
                shader.shade((col + .5f) / w, y, out)
                // Half a step of noise below the 8-bit step, so a gradient over hundreds of pixels shows no bands.
                seed = seed * 1103515245 + 12345
                val d = ((seed ushr 16 and 0xFF) / 255f - .5f) / 255f
                px[row * w + col] = Color.rgb(srgb(out[0] + d), srgb(out[1] + d), srgb(out[2] + d))
            }
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    /** The same into [px] ([w] by [h]), reusing it: for a scene that moves, rendered small for every frame. */
    fun paintInto(px: IntArray, w: Int, h: Int, shader: Shader) {
        java.util.stream.IntStream.range(0, h).parallel().forEach { row ->
            val out = FloatArray(3)
            val y = (row + .5f) / w
            var seed = row * 7919 + 17
            for (col in 0 until w) {
                out[0] = 0f; out[1] = 0f; out[2] = 0f
                shader.shade((col + .5f) / w, y, out)
                seed = seed * 1103515245 + 12345
                val d = ((seed ushr 16 and 0xFF) / 255f - .5f) / 255f
                px[row * w + col] = Color.rgb(srgb(out[0] + d), srgb(out[1] + d), srgb(out[2] + d))
            }
        }
    }

    private val toSrgb = IntArray(4097) { i ->
        val v = i / 4096f
        ((if (v <= .0031308f) v * 12.92f else 1.055f * v.pow(1f / 2.4f) - .055f) * 255f).roundToInt().coerceIn(0, 255)
    }

    /** Linear light to an sRGB byte, with a gentle shoulder so the brightest light rolls off instead of clipping. */
    fun srgb(v: Float): Int {
        val t = if (v <= .8f) v else .8f + .2f * (1f - exp(-(v - .8f) / .2f))
        return toSrgb[(t.coerceIn(0f, 1f) * 4096f).toInt()]
    }

    /** An sRGB colour as linear light. */
    fun lin(c: Int): FloatArray {
        fun ch(v: Int): Float { val s = v / 255f; return if (s <= .04045f) s / 12.92f else ((s + .055f) / 1.055f).pow(2.4f) }
        return floatArrayOf(ch(Color.red(c)), ch(Color.green(c)), ch(Color.blue(c)))
    }

    // ---------------------------------------------------------------- Noise

    private val perm = IntArray(512).also { p ->
        val base = IntArray(256) { it }
        val r = java.util.Random(1987)
        for (i in 255 downTo 1) { val j = r.nextInt(i + 1); val t = base[i]; base[i] = base[j]; base[j] = t }
        for (i in 0 until 512) p[i] = base[i and 255]
    }
    private val gx = floatArrayOf(1f, -1f, 1f, -1f, 1f, -1f, 0f, 0f)
    private val gy = floatArrayOf(1f, 1f, -1f, -1f, 0f, 0f, 1f, -1f)
    private const val F2 = .36602540f
    private const val G2 = .21132487f

    /** 2D simplex noise, about -1 to 1. */
    fun noise(x: Float, y: Float): Float {
        val s = (x + y) * F2
        val i = floor(x + s).toInt(); val j = floor(y + s).toInt()
        val t = (i + j) * G2
        val x0 = x - (i - t); val y0 = y - (j - t)
        val i1 = if (x0 > y0) 1 else 0; val j1 = 1 - i1
        val x1 = x0 - i1 + G2; val y1 = y0 - j1 + G2
        val x2 = x0 - 1f + 2f * G2; val y2 = y0 - 1f + 2f * G2
        val ii = i and 255; val jj = j and 255
        fun corner(g: Int, dx: Float, dy: Float): Float {
            val k = .5f - dx * dx - dy * dy
            if (k <= 0f) return 0f
            val k2 = k * k
            return k2 * k2 * (gx[g] * dx + gy[g] * dy)
        }
        val n0 = corner(perm[ii + perm[jj]] and 7, x0, y0)
        val n1 = corner(perm[ii + i1 + perm[jj + j1]] and 7, x1, y1)
        val n2 = corner(perm[ii + 1 + perm[jj + 1]] and 7, x2, y2)
        return 70f * (n0 + n1 + n2)
    }

    /** Layered noise, about -1 to 1. */
    fun fbm(x: Float, y: Float, octaves: Int = 4): Float {
        var sum = 0f; var amp = .5f; var fx = x; var fy = y; var norm = 0f
        repeat(octaves) {
            sum += amp * noise(fx, fy); norm += amp
            fx = fx * 2.03f + 1.7f; fy = fy * 2.03f - 3.1f; amp *= .5f
        }
        return sum / norm
    }

    /** Ridged noise, 0 to 1: sharp crests like a mountain line. */
    fun ridged(x: Float, y: Float, octaves: Int = 5): Float {
        var sum = 0f; var amp = .5f; var fx = x; var fy = y; var norm = 0f; var weight = 1f
        repeat(octaves) {
            var n = 1f - kotlin.math.abs(noise(fx, fy))
            n *= n * weight
            weight = (n * 1.6f).coerceIn(0f, 1f)
            sum += amp * n; norm += amp
            fx = fx * 2.1f + 5.3f; fy = fy * 2.1f + 1.1f; amp *= .5f
        }
        return sum / norm
    }

    /** A fixed pseudo-random value in 0 to 1 for a lattice point. */
    fun hash(x: Int, y: Int): Float {
        var h = x * 374761393 + y * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        return ((h xor (h ushr 16)) and 0xFFFFFF) / 16777215f
    }

    fun smooth(a: Float, b: Float, x: Float): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f); return t * t * (3f - 2f * t) }
    fun mix(a: FloatArray, b: FloatArray, t: Float, out: FloatArray) { for (i in 0..2) out[i] = a[i] + (b[i] - a[i]) * t }
    fun length(x: Float, y: Float, z: Float) = sqrt(x * x + y * y + z * z)
}

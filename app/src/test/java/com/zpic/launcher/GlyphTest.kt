package com.zpic.launcher

import com.zpic.launcher.icons.Glyph
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlyphTest {
    private val s = 96
    private val white = 0xFFFFFFFF.toInt()
    private val ink = 0xFF0B3D91.toInt()
    private val clear = 0

    private fun img(f: (Int, Int) -> Int) = IntArray(s * s) { f(it % s, it / s) }
    private fun logo(x: Int, y: Int) = x in 34..62 && y in 30..66 && !(x in 44..52 && y in 40..56)
    private fun on(m: IntArray) = m.count { it > 128 }

    @Test fun flatPngLogoOnPlainPlate() {
        val m = Glyph.extract(img { x, y -> if (logo(x, y)) ink else white }, s)!!
        assertTrue(m[48 * s + 38] > 128)   // logo kept
        assertTrue(m[5 * s + 5] < 128)     // plate gone
    }

    @Test fun jpegNoiseOnPlateStaysClean() {
        val noisy = img { x, y ->
            val n = (x * 7 + y * 13) % 9
            val c = if (logo(x, y)) ink else white
            if (c == white) (0xFF shl 24) or ((246 + n) shl 16) or ((246 + n) shl 8) or (246 + n) else c
        }
        val m = Glyph.extract(noisy, s)!!
        assertTrue(on(m) < s * s * 0.3f)
    }

    @Test fun logoOnTransparentPlateCircle() {
        val m = Glyph.extract(img { x, y ->
            val inside = (x - 48) * (x - 48) + (y - 48) * (y - 48) < 40 * 40
            if (!inside) clear else if (logo(x, y)) ink else white
        }, s)!!
        assertTrue(m[48 * s + 38] > 128)
        assertTrue(m[48 * s + 12] < 128)
    }

    @Test fun lightLogoOnGradientPlate() {
        val m = Glyph.extract(img { x, y ->
            if (logo(x, y)) white else (0xFF shl 24) or ((20 + y) shl 16) or (10 shl 8) or (120 + x)
        }, s)
        assertNotNull(m)
        assertTrue(on(m!!) < s * s * 0.3f)
        assertTrue(m[2 * s + 2] < 40)   // no tinted box left behind
    }

    @Test fun solidFreeStandingGlyphStays() {
        val m = Glyph.extract(img { x, y -> if (logo(x, y)) ink else clear }, s)
        assertNotNull(m)
    }

    @Test fun blankPlateHasNoGlyph() {
        assertNull(Glyph.extract(img { _, _ -> white }, s))
        assertNull(Glyph.extract(img { _, _ -> clear }, s))
    }
}

class GlyphCleanupTest {
    private val s = 96
    private val on = 255

    @Test fun specksGoButSmallPartsOfTheLogoStay() {
        val m = IntArray(s * s)
        for (y in 30..66) for (x in 40..56) m[y * s + x] = on            // the logo
        for (y in 20..24) for (x in 46..50) m[y * s + x] = on            // a dot over it, like an i's
        m[5 * s + 5] = on; m[90 * s + 80] = on                           // single-pixel specks
        val out = Glyph.clean(m, s)
        assertTrue(out[48 * s + 48] > 128)
        assertTrue(out[22 * s + 48] > 128)
        assertTrue(out[5 * s + 5] == 0 && out[90 * s + 80] == 0)
    }

    @Test fun hairlineStrokesAreThickened() {
        val m = IntArray(s * s)
        for (y in 20..76) m[y * s + 48] = on                            // a one-pixel line
        val out = Glyph.clean(m, s)
        assertTrue(out[48 * s + 47] > 128 && out[48 * s + 49] > 128)
    }

    @Test fun aLogoMostlyCoveringItsPlateIsStillFound() {
        // A big dark logo over 70% of a white plate: the plate is the rim colour, not the most common one.
        val white = 0xFFFFFFFF.toInt(); val ink = 0xFF0B3D91.toInt()
        val px = IntArray(s * s) { i -> val x = i % s; val y = i / s; if (x in 10..85 && y in 10..85 && !(x in 40..56 && y in 40..56)) ink else white }
        val m = Glyph.extract(px, s)!!
        assertTrue(m[20 * s + 20] > 128)   // the logo
        assertTrue(m[3 * s + 3] < 128)     // the plate's rim
    }

    @Test fun opticalCentreLeansTowardsTheWeight() {
        // A triangle pointing right, like a play button: its weight sits left of its box's middle.
        val m = IntArray(s * s)
        for (x in 30..70) { val half = (70 - x) / 2; for (y in 48 - half..48 + half) m[y * s + x] = on }
        val (cx, _) = Glyph.opticalCenter(m, s)!!
        assertTrue(cx < 50.5f)
    }
}

class WordmarkTest {
    private val s = 96
    /** Thin white wordmark on a saturated plate: the shape behind icons like Zepto's. */
    @Test fun thinWordmarkSurvives() {
        val purple = 0xFF5A1FA8.toInt(); val white = 0xFFFFFFFF.toInt()
        val px = IntArray(s * s) { i ->
            val x = i % s; val y = i / s
            if (y in 44..52 && x in 18..78 && (x - 18) % 7 < 3) white else purple
        }
        val m = com.zpic.launcher.icons.Glyph.extract(px, s)!!
        assertTrue(m[48 * s + 18] > 128)
        assertTrue(m[10 * s + 10] < 128)
    }
}

class PictureIconTest {
    private val s = 96
    private val white = 0xFFFFFFFF.toInt()
    private val ink = 0xFF0B3D91.toInt()
    private fun img(f: (Int, Int) -> Int) = IntArray(s * s) { f(it % s, it / s) }
    private fun logo(x: Int, y: Int) = x in 34..62 && y in 30..66 && !(x in 44..52 && y in 40..56)

    private fun rgb(r: Double, g: Double, b: Double) = (0xFF shl 24) or (r.toInt().coerceIn(0, 255) shl 16) or (g.toInt().coerceIn(0, 255) shl 8) or b.toInt().coerceIn(0, 255)

    /** Game-art-like: busy detail in many colours over the whole icon. */
    private val art = img { x, y ->
        val block = ((x / 6) * 31 + (y / 6) * 17) % 7
        rgb(120 + 90 * kotlin.math.sin(x * .9) * kotlin.math.cos(y * .6) + block * 12, 110 + 100 * kotlin.math.sin(x * .35 + y * .8), 130 + 95 * kotlin.math.cos(x * 1.2 - y * .45) - block * 9)
    }

    @Test fun gameArtIsAPicture() = assertTrue(Glyph.isPicture(art, s))

    @Test fun aFlatLogoIsNotAPicture() = assertTrue(!Glyph.isPicture(img { x, y -> if (logo(x, y)) ink else white }, s))

    @Test fun aSmoothGradientWithAGlyphIsNotAPicture() {
        // Like Instagram's: a gradient plate across several hues, a white outline on it.
        val g = img { x, y ->
            val ring = kotlin.math.abs(kotlin.math.hypot(x - 48.0, y - 48.0) - 26) < 4
            if (ring) white else rgb(250 - x * 1.2, 60 + y * .9, 120 + x * 1.1)
        }
        assertTrue(!Glyph.isPicture(g, s))
    }

    @Test fun aMonochromeThatIsTheWholePictureIsBlank() {
        // An app's full-colour picture used as its one-colour icon: every pixel opaque.
        assertTrue(Glyph.isBlank(IntArray(s * s) { 255 }, s))
        assertTrue(Glyph.isBlank(IntArray(s * s) { 0 }, s))
    }

    @Test fun realOneColourShapesAreNotBlank() {
        assertTrue(!Glyph.isBlank(IntArray(s * s) { i -> if (logo(i % s, i / s)) 255 else 0 }, s))
        // A big filled disc is a shape, not a plate.
        assertTrue(!Glyph.isBlank(IntArray(s * s) { i -> if (kotlin.math.hypot(i % s - 48.0, i / s - 48.0) < 30) 255 else 0 }, s))
    }

    @Test fun aGradientIconWithAnOutlinedGlyphIsNotAPicture() {
        // Instagram's shape: a rounded-square outline, a ring and a dot, in white on a gradient.
        val g = img { x, y ->
            val sq = kotlin.math.abs(x - 48) <= 30 && kotlin.math.abs(y - 48) <= 30 && !(kotlin.math.abs(x - 48) <= 26 && kotlin.math.abs(y - 48) <= 26)
            val ring = kotlin.math.abs(kotlin.math.hypot(x - 48.0, y - 48.0) - 13) < 3
            val dot = kotlin.math.hypot(x - 66.0, y - 30.0) < 3
            if (sq || ring || dot) white else rgb(250 - x * 1.2, 60 + y * .9, 120 + x * 1.1)
        }
        assertTrue(!Glyph.isPicture(g, s))
    }

    @Test fun aCartoonWithBlackOutlinesIsAPicture() {
        // Flat regions in many colours, every one outlined in black, as cel-shaded game art is.
        val rnd = java.util.Random(3)
        val palette = IntArray(30) { rgb(rnd.nextInt(256).toDouble(), rnd.nextInt(256).toDouble(), rnd.nextInt(256).toDouble()) }
        val c = img { x, y ->
            val d = kotlin.math.hypot(x - 40.0, y - 50.0)
            if (d % 7 < 1.0) rgb(10.0, 10.0, 10.0) else palette[(((d / 7).toInt() + (x + y) / 23) * 7 + (x / 19) * 3) % 30]
        }
        assertTrue(Glyph.isPicture(c, s))
    }

    @Test fun aLogoOnABoardInsideTheIconIsFoundNotTheBoard() {
        // Classroom's layout: a yellow plate, a green board on it, a white figure on the board.
        val yellow = 0xFFF4B400.toInt(); val green = 0xFF0F9D58.toInt()
        val px = img { x, y ->
            val board = x in 14..81 && y in 18..77
            val figure = kotlin.math.hypot(x - 48.0, y - 38.0) < 8 || (x in 36..60 && y in 50..66)
            when { board && figure -> white; board -> green; else -> yellow }
        }
        val m = Glyph.extract(px, s)!!
        assertTrue(m[38 * s + 48] > 128)  // the figure
        assertTrue(m[25 * s + 20] < 128)  // the board around it
    }
}

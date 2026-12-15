package com.zpic.launcher

import com.zpic.launcher.icons.Glyph
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The tonal key, on icons built pixel by pixel: the logo comes out, the plate goes see-through, and the cases that
 * gave a blank white blob or a garbled logo before (a logo inside its own white disc, a logo only its hue sets apart,
 * a logo with a hole in it) come out as the logo.
 */
class TonalKeyTest {
    private val n = 96
    private fun icon(pixel: (x: Int, y: Int) -> Int) = IntArray(n * n) { pixel(it % n, it / n) }
    private fun disc(x: Int, y: Int, r: Float) = (x - n / 2f) * (x - n / 2f) + (y - n / 2f) * (y - n / 2f) <= r * r
    private fun plus(x: Int, y: Int) = (x in 40..55 && y in 24..71) || (y in 40..55 && x in 24..71)

    private fun on(m: IntArray, x: Int, y: Int) = m[y * n + x] > 160
    private fun off(m: IntArray, x: Int, y: Int) = m[y * n + x] < 60

    private val blue = 0xFF1E5BD8.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val red = 0xFFE0402A.toInt()

    @Test fun aLogoOnAPlateComesOutAndThePlateGoes() {
        val m = Glyph.keyedGlyph(icon { x, y -> if (plus(x, y)) white else blue }, n)
        assertNotNull(m)
        assertTrue(on(m!!, 48, 30)); assertTrue(on(m, 30, 48))
        assertTrue(off(m, 5, 5)); assertTrue(off(m, 30, 30))
    }

    @Test fun aLogoOnlyItsHueSetsApartStillShows() {
        // Red and green of about the same brightness: a key on brightness alone, as Android's is, would lose it.
        val green = 0xFF5E9E2E.toInt()
        val m = Glyph.keyedGlyph(icon { x, y -> if (plus(x, y)) 0xFFD2603C.toInt() else green }, n)
        assertNotNull(m)
        assertTrue(on(m!!, 48, 48)); assertTrue(off(m, 10, 80))
    }

    @Test fun aLogoInsideItsOwnWhiteDiscIsCutOutOfIt() {
        // A white disc on a blue plate with a red plus inside: before, the whole disc came out as a white blob, the
        // plus lost. Now the plus is cut out of the disc, as Android's own themed icons draw it.
        val m = Glyph.keyedGlyph(icon { x, y -> when { plus(x, y) && disc(x, y, 34f) -> red; disc(x, y, 38f) -> white; else -> blue } }, n)
        assertNotNull(m)
        assertTrue("the disc", on(m!!, 48 + 30, 48))
        assertTrue("the plus cut out of it", off(m, 48, 30))
        assertTrue("the plate", off(m, 3, 3))
    }

    @Test fun aRingKeepsItsHole() {
        val m = Glyph.keyedGlyph(icon { x, y -> if (disc(x, y, 30f) && !disc(x, y, 16f)) white else blue }, n)
        assertNotNull(m)
        assertTrue("the ring", on(m!!, 48 + 23, 48))
        assertTrue("its hole", off(m, 48, 48))
    }

    @Test fun anIconWithNoPlateIsItsOwnShape() {
        // A logo on nothing (a see-through PNG): the logo is its shape.
        val m = Glyph.keyedGlyph(icon { x, y -> if (plus(x, y)) red else 0 }, n)
        assertNotNull(m)
        assertTrue(on(m!!, 48, 48)); assertTrue(off(m, 10, 10))
    }

    @Test fun onAGradientPlateOnlyTheLogoComesOut() {
        // A plate fading orange to purple with a white plus: read against its own background layer, pixel by pixel,
        // the gradient goes entirely, edges and all (one colour for the background left a frame round the logo).
        fun shade(x: Int, y: Int): Int { val t = (x + y) / (2f * n); return (255 shl 24) or ((249 - (249 - 123) * t).toInt() shl 16) or ((168 - (168 - 31) * t).toInt() shl 8) or (37 + ((162 - 37) * t)).toInt() }
        val behind = icon { x, y -> shade(x, y) }
        val m = Glyph.keyedGlyph(icon { x, y -> if (plus(x, y)) white else shade(x, y) }, n, behind)
        assertNotNull(m)
        assertTrue(on(m!!, 48, 30))
        listOf(0 to 0, 95 to 0, 0 to 95, 95 to 95, 48 to 2, 2 to 48).forEach { (x, y) -> assertTrue("($x, $y) is plate", off(m, x, y)) }
    }

    @Test fun aManyColouredLogoKeepsItsParts() {
        // A square, left half red and right half blue, on white: one ink would merge them into a block; a seam where
        // the colours meet keeps two parts, as a designer draws such a logo in one colour.
        val m = Glyph.keyedGlyph(icon { x, y -> when { x in 24..47 && y in 24..71 -> red; x in 48..71 && y in 24..71 -> blue; else -> white } }, n)
        assertNotNull(m)
        assertTrue("left part", on(m!!, 34, 48)); assertTrue("right part", on(m, 62, 48))
        assertTrue("the seam between", off(m, 47, 48) || off(m, 48, 48))
    }

    @Test fun aBlankPlateHasNoLogo() {
        assertNull(Glyph.keyedGlyph(icon { _, _ -> blue }, n))
        assertNull(Glyph.keyedGlyph(icon { _, _ -> 0 }, n))
    }
}

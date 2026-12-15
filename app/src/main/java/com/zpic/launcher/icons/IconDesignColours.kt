package com.zpic.launcher.icons

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/*
 * Colour for icon design: an app's own colour read from its icon, and the plate and symbol made from it. Plain
 * arithmetic on ARGB ints (no Android calls), so it runs in unit tests as it does on the phone.
 */

private fun a(c: Int) = c ushr 24 and 0xff
private fun r(c: Int) = c shr 16 and 0xff
private fun g(c: Int) = c shr 8 and 0xff
private fun b(c: Int) = c and 0xff
private fun argb(a: Int, r: Int, g: Int, b: Int) = (a.coerceIn(0, 255) shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

/** [x] moved [t] of the way to [y], alpha included. */
internal fun mixArgb(x: Int, y: Int, t: Float): Int {
    fun m(p: Int, q: Int) = (p + (q - p) * t).toInt()
    return argb(m(a(x), a(y)), m(r(x), r(y)), m(g(x), g(y)), m(b(x), b(y)))
}

/** Relative luminance, 0 (black) to 1 (white), as WCAG reads it. */
internal fun luminanceOf(c: Int): Float {
    fun lin(v: Int): Float { val s = v / 255f; return if (s <= .03928f) s / 12.92f else Math.pow(((s + .055f) / 1.055f).toDouble(), 2.4).toFloat() }
    return .2126f * lin(r(c)) + .7152f * lin(g(c)) + .0722f * lin(b(c))
}

/** How much colour [c] has, 0 (grey) to 1, as HSV saturation. */
private fun chroma(c: Int): Float { val hi = max(r(c), max(g(c), b(c))); val lo = min(r(c), min(g(c), b(c))); return if (hi == 0) 0f else (hi - lo) / hi.toFloat() }

/**
 * The colour an icon is known by: the average of its opaque pixels, each weighted by how colourful it is, so a white
 * logo on a red plate reads red and a few grey edge pixels don't dull it. Null for an icon with next to no colour
 * (a black-and-white logo), which keeps the theme's colours rather than getting a muddy grey of its own.
 */
internal fun dominantColour(px: IntArray): Int? {
    var w = 0.0; var sr = 0.0; var sg = 0.0; var sb = 0.0; var opaque = 0
    for (p in px) {
        if (a(p) < 200) continue
        opaque++
        val k = chroma(p).let { it * it }.toDouble()
        if (k < .04) continue
        w += k; sr += r(p) * k; sg += g(p) * k; sb += b(p) * k
    }
    // Colour in at least a tenth of the icon, weighted: otherwise it's a grey icon with a little accent.
    if (opaque == 0 || w < opaque * .1 * .25) return null
    return argb(255, (sr / w).toInt(), (sg / w).toInt(), (sb / w).toInt())
}

/**
 * An icon's colours from the app's own [colour], fitted to the theme [base] is in: in a light theme a pale plate with
 * a deep symbol, in a dark one a deep plate with a pale symbol, as the theme's own icons are, so a whole page of them
 * still reads as one set. The symbol always keeps at least 3:1 contrast with its plate.
 */
internal fun ownIconColours(colour: Int, base: IconColors): IconColors {
    val light = luminanceOf(base.tonalBg) > .4f
    var plate = if (light) mixArgb(colour, 0xFFFFFFFF.toInt(), .62f) else mixArgb(colour, 0xFF000000.toInt(), .58f)
    var ink = if (light) mixArgb(colour, 0xFF000000.toInt(), .45f) else mixArgb(colour, 0xFFFFFFFF.toInt(), .55f)
    // Pushed further apart until the symbol reads on its plate.
    var step = 0
    while (contrastOf(plate, ink) < 3f && step < 10) {
        plate = mixArgb(plate, if (light) 0xFFFFFFFF.toInt() else 0xFF000000.toInt(), .25f)
        ink = mixArgb(ink, if (light) 0xFF000000.toInt() else 0xFFFFFFFF.toInt(), .25f)
        step++
    }
    val second = mixArgb(ink, plate, .35f)
    // Glyph-only icons have no plate: the symbol in the app's colour, light or dark as the theme's own glyph is.
    val ghost = if (luminanceOf(base.ghostFg) > .5f) mixArgb(colour, 0xFFFFFFFF.toInt(), .45f) else mixArgb(colour, 0xFF000000.toInt(), .35f)
    return IconColors(plate, ink, plate, ink, ghost, plate, ink, second)
}

/** WCAG contrast ratio between two opaque colours, 1 to 21. */
internal fun contrastOf(x: Int, y: Int): Float {
    val lx = luminanceOf(x); val ly = luminanceOf(y)
    return (max(lx, ly) + .05f) / (min(lx, ly) + .05f)
}

/** Whether two colours are near enough to look the same. */
internal fun nearColour(x: Int, y: Int, within: Int = 12) = abs(r(x) - r(y)) <= within && abs(g(x) - g(y)) <= within && abs(b(x) - b(y)) <= within

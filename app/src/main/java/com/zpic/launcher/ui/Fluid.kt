package com.zpic.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/*
 * Zpic's liquid motion: shapes that stretch, merge and split like drops of water, and colours that flow. All of it is
 * drawn (paths and gradients in draw blocks), never laid out, so it moves every frame without recomposing anything.
 */

// ---------------------------------------------------------------- Metaballs

private fun polar(c: Offset, angle: Float, r: Float) = Offset(c.x + cos(angle) * r, c.y + sin(angle) * r)

/**
 * The bridge between two circles that makes them read as one liquid: wide while they're close, thinning to a neck as
 * they part, and gone past [maxDistance]. After the metaball construction by Hiroyuki Sato. Null when there's no
 * bridge to draw (too far apart, or one inside the other).
 */
fun metaball(c1: Offset, r1: Float, c2: Offset, r2: Float, maxDistance: Float, v: Float = .5f, handle: Float = 2.4f): Path? {
    val p = metaballPoints(c1, r1, c2, r2, maxDistance, v, handle) ?: return null
    return Path().apply {
        moveTo(p[0].x, p[0].y)
        cubicTo(p[1].x, p[1].y, p[2].x, p[2].y, p[3].x, p[3].y)
        lineTo(p[4].x, p[4].y)
        cubicTo(p[5].x, p[5].y, p[6].x, p[6].y, p[7].x, p[7].y)
        close()
    }
}

/** The bridge's outline as points (start, two handles, end, then back), or null for no bridge. Pure, for tests. */
fun metaballPoints(c1: Offset, r1: Float, c2: Offset, r2: Float, maxDistance: Float, v: Float = .5f, handle: Float = 2.4f): List<Offset>? {
    val d = hypot(c2.x - c1.x, c2.y - c1.y)
    if (d > maxDistance || d <= abs(r1 - r2) || r1 <= 0f || r2 <= 0f) return null
    val u1: Float; val u2: Float
    if (d < r1 + r2) {
        u1 = acos(((r1 * r1 + d * d - r2 * r2) / (2 * r1 * d)).coerceIn(-1f, 1f))
        u2 = acos(((r2 * r2 + d * d - r1 * r1) / (2 * r2 * d)).coerceIn(-1f, 1f))
    } else { u1 = 0f; u2 = 0f }
    val between = atan2(c2.y - c1.y, c2.x - c1.x)
    val spread = acos(((r1 - r2) / d).coerceIn(-1f, 1f))
    val pi = PI.toFloat()
    val a1 = between + u1 + (spread - u1) * v
    val a2 = between - u1 - (spread - u1) * v
    val a3 = between + pi - u2 - (pi - u2 - spread) * v
    val a4 = between - pi + u2 + (pi - u2 - spread) * v
    val p1 = polar(c1, a1, r1); val p2 = polar(c1, a2, r1)
    val p3 = polar(c2, a3, r2); val p4 = polar(c2, a4, r2)
    val total = r1 + r2
    val base = min(v * handle, hypot(p3.x - p1.x, p3.y - p1.y) / total) * min(1f, d * 2 / total)
    val h1 = polar(p1, a1 - pi / 2, r1 * base); val h2 = polar(p2, a2 + pi / 2, r1 * base)
    val h3 = polar(p3, a3 + pi / 2, r2 * base); val h4 = polar(p4, a4 - pi / 2, r2 * base)
    return listOf(p1, h1, h3, p3, p4, h4, h2, p2)
}

/** Two circles and the liquid between them, in one colour. */
fun DrawScope.drawGoo(c1: Offset, r1: Float, c2: Offset, r2: Float, color: Color, maxDistance: Float) {
    if (r1 > 0f) drawCircle(color, r1, c1)
    if (r2 > 0f) drawCircle(color, r2, c2)
    metaball(c1, r1, c2, r2, maxDistance)?.let { drawPath(it, color) }
}

// ---------------------------------------------------------------- Shapes that flow

/**
 * A rounded rectangle whose corners are [corner] of the way from fully round (a drop) to [radius]: a card that
 * spreads out of a droplet as it appears.
 */
class DropletShape(private val progress: Float, private val radius: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val round = min(size.width, size.height) / 2f
        val r = round + (with(density) { radius.toPx() }.coerceAtMost(round) - round) * progress.coerceIn(0f, 1f)
        return Outline.Rounded(RoundRect(Rect(Offset.Zero, size), CornerRadius(r)))
    }
}

/**
 * Appears like a drop landing: from a small round drop to its full shape, with the overshoot and wobble of a liquid
 * settling. [radius] is its corner radius at rest.
 */
@Composable
fun Modifier.dropletIn(radius: Dp = 32.dp): Modifier {
    val motion = LocalMotion.current
    if (motion.reduced || !motion.fluid) return this
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, motion.jelly()) }
    return graphicsLayer {
        val p = t.value
        alpha = (p * 3f).coerceIn(0f, 1f)
        val k = .55f + .45f * p
        scaleX = k; scaleY = .45f + .55f * p
        shape = DropletShape((p * 1.4f - .2f).coerceIn(0f, 1f), radius)
        clip = p < .999f
    }
}

/**
 * The app pages' outline: a sheet whose top edge, [crest] px down from the top of its layout, rises where [wave]
 * swells and rounds off by [corner] at its two ends. One outline for the whole sheet, so the swell and the sheet can
 * never come apart. Without a wave it's a plain sheet with rounded top corners.
 */
class SheetShape(private val wave: WaveSurface?, private val corner: Float, private val crest: Float, private val strength: Float = 1f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width; val h = size.height
        val still = wave == null || strength <= .01f || (wave.h.max() < .5f && wave.h.min() > -.5f)
        if (still) return Outline.Rounded(RoundRect(Rect(0f, crest, w, h), topLeft = CornerRadius(corner), topRight = CornerRadius(corner)))
        val p = Path()
        val top = { x: Float -> crest - (sample(wave!!, x / w) * strength).coerceIn(-crest * .3f, crest) }
        val r = corner.coerceAtMost(w / 4f)
        p.moveTo(0f, h)
        p.lineTo(0f, top(0f) + r)
        p.quadraticTo(0f, top(0f), r, top(r))
        // Along the top: the wave's own outline, column by column, between the two corners.
        val steps = 48
        for (i in 1..steps) {
            val x = r + (w - 2 * r) * i / steps
            p.lineTo(x, top(x))
        }
        p.quadraticTo(w, top(w), w, top(w) + r)
        p.lineTo(w, h)
        p.close()
        return Outline.Generic(p)
    }

    /** The wave's height at [f] (0 to 1 across), between its columns. */
    private fun sample(wave: WaveSurface, f: Float): Float {
        val x = f.coerceIn(0f, 1f) * (wave.n - 1)
        val i = x.toInt().coerceAtMost(wave.n - 2)
        val t = x - i
        return wave.h[i] * (1 - t) + wave.h[i + 1] * t
    }
}

// ---------------------------------------------------------------- A liquid page indicator

/**
 * Home's page dots, where the current one flows to the next as you swipe: its front runs ahead and its back catches
 * up, joined by a liquid neck, like a drop of water rolling from one dimple to the next.
 */
@Composable
fun LiquidDots(pages: Int, position: () -> Float, color: Color, modifier: Modifier = Modifier) {
    val dot = 6.dp; val gap = 8.dp
    Box(modifier.size(dot * pages + gap * (pages - 1) + 8.dp, 14.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val r = dot.toPx() / 2f
            val step = dot.toPx() + gap.toPx()
            val y = size.height / 2f
            val x0 = 4.dp.toPx() + r
            for (i in 0 until pages) drawCircle(color.copy(alpha = .4f), r, Offset(x0 + i * step, y))
            val p = position().coerceIn(0f, (pages - 1).toFloat())
            val from = kotlin.math.floor(p); val f = p - from
            // The front leads and the back follows: an ease-in and an ease-out over the same move.
            val head = x0 + (from + (1f - (1f - f) * (1f - f))) * step
            val tail = x0 + (from + f * f) * step
            val rr = r * 1.12f
            drawGoo(Offset(tail, y), rr, Offset(head, y), rr, color, step * 1.6f)
            drawRect(color, Offset(tail, y - rr * .72f), Size(head - tail, rr * 1.44f))
        }
    }
}

// ---------------------------------------------------------------- Melting into the screen's edges

/**
 * Joins [card] (rounded by [radius]) to each screen edge within [reach] of it by a neck of [color]: wide and flush
 * where the card is close, a thin stretched bridge as it moves off, and gone past [reach], like a drop of paint
 * clinging to a glass's rim. The neck's curves leave the wall and meet the card's side tangent to both, so the card
 * and the screen's edge read as one surface.
 */
fun DrawScope.meltToEdges(card: Rect, radius: Float, color: Color, reach: Float, amount: Float = 1f) {
    if (reach <= 0f || amount <= .001f) return
    val w = size.width
    neck(card.left, card.top, card.bottom, radius, reach, amount, color) { gap, along -> Offset(card.left - gap, along) }
    neck(w - card.right, card.top, card.bottom, radius, reach, amount, color) { gap, along -> Offset(card.right + gap, along) }
    // Only the sides: the top and bottom of the screen hold the status bar and navigation, which nothing should merge into.
}

/**
 * One neck across a [gap] between a wall and a card side running from [a] to [b]. [at] maps (distance out from the
 * card toward the wall, place along the side) to the screen. [amount] is how merged it is, 0 to 1: as a page turns
 * the join draws back into the card from the wall while the card's corners round, and comes back as the page settles.
 */
private inline fun DrawScope.neck(gap: Float, a: Float, b: Float, radius: Float, reach: Float, amount: Float, color: Color, at: (Float, Float) -> Offset) {
    if (gap >= reach || b - a <= 0f) return
    val g = gap.coerceAtLeast(0f)
    // Close to the edge, the card and the screen's edge are one container: the card reaches all the way out, its outer
    // corners squared into the join, and small inward curves carry it onto the edge above and below. (A see-through
    // card keeps its corners, since covering them would show the overlap.)
    if (g <= reach * .6f) {
        // Small curves onto the edge: big ones from two cards nearly met in the gap between them and left slivers.
        val f = minOf(radius, 4f * density)
        val e = amount.coerceIn(0f, 1f)
        // Part merged, the card's corners on this side are rounded by radius * (1 - e) (see fusedShape): the join runs
        // along the straight part between them, reaches e of the way to the wall, and rounds its own free end.
        val r2 = radius * (1f - e)
        val a2 = a + r2; val b2 = b - r2
        if (b2 - a2 <= 1f) return
        val end = g * e
        // The curves onto the wall come in only over the last stretch, as the join arrives there.
        val onto = ((e - .85f) / .15f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
        val round = minOf(f, end / 2f, (b2 - a2) / 2f) * (1f - e)
        // One signed corner: outward onto the wall when merged, inward rounding the free end while it isn't.
        val d = f * onto - round
        val ad = kotlin.math.abs(d)
        // The card squares its own corners on this side (see fusedShape), so the join only needs to meet it.
        val inner = -1f * density
        val p = Path()
        var q = at(inner, a2); p.moveTo(q.x, q.y)
        q = at(end - ad, a2); p.lineTo(q.x, q.y)
        var c = at(end, a2); q = at(end, a2 - d); p.quadraticTo(c.x, c.y, q.x, q.y)
        q = at(end, b2 + d); p.lineTo(q.x, q.y)
        c = at(end, b2); q = at(end - ad, b2); p.quadraticTo(c.x, c.y, q.x, q.y)
        q = at(inner, b2); p.lineTo(q.x, q.y)
        p.close()
        drawPath(p, color)
        return
    }
    @Suppress("NAME_SHADOWING") val reach = reach * amount
    if (gap >= reach) return
    // Within half the reach the card is fused to the edge along its whole side; past that the join thins to a neck and
    // parts. Measured: a neck narrower than the card, all the way, read as a row of teeth down the screen's edge.
    val s = ((reach - g) / (reach * .5f)).coerceIn(0f, 1f)
    val sm = s * s * (3f - 2f * s)
    // Where it meets the card: the side's straight part, between its rounded corners.
    val straight = (b - a - radius * 1.6f).coerceAtLeast((b - a) * .2f)
    val mid = (a + b) / 2f
    val half = straight / 2f * (.15f + .85f * sm)
    // Where it meets the wall it widens a little, into the card's own corner and no further, so it never spills into
    // the gap beside the next card.
    val flare = minOf(radius * .75f, g * .9f) * (.3f + .7f * sm)
    val y1 = mid - half; val y2 = mid + half
    val p = Path()
    // Starts a hair inside the card, over its hairline edge, so no seam shows where the card and the join meet.
    val o = -1.5f * density
    var q = at(o, y1); p.moveTo(q.x, q.y)
    // The curve leaves the card along its side and lands on the wall along it: tangent to both, a fillet.
    val c1 = at(0f, y1 - flare * .55f); val c2 = at(g, y1 - flare * .45f); q = at(g, y1 - flare)
    p.cubicTo(c1.x, c1.y, c2.x, c2.y, q.x, q.y)
    q = at(g, y2 + flare); p.lineTo(q.x, q.y)
    val d1 = at(g, y2 + flare * .45f); val d2 = at(0f, y2 + flare * .55f); q = at(o, y2)
    p.cubicTo(d1.x, d1.y, d2.x, d2.y, q.x, q.y)
    p.close()
    drawPath(p, color)
}

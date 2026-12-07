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

// ---------------------------------------------------------------- One clock for everything that flows

/**
 * Seconds, rising slowly, for everything on home that flows on its own (widget backgrounds). One clock for all of
 * them: twenty widgets share one coroutine instead of running twenty. Null when nothing should flow.
 */
internal val LocalFlow = staticCompositionLocalOf<State<Float>?> { null }

/** Seconds the backgrounds flow after home comes back or is touched. */
private const val FLOW_FOR = 10f

/**
 * Provides [LocalFlow]: thirty updates a second, which is smooth for something drifting this slowly and half the
 * cost of every frame. It flows for [FLOW_FOR] after each [poke] (home coming back, a touch on it), then eases to a
 * stop: measured, a home left on screen otherwise drew 28 frames a second for as long as it sat there.
 */
@Composable
fun FlowClock(running: Boolean, poke: Int = 0, content: @Composable () -> Unit) {
    val t = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running, poke) {
        if (!running) return@LaunchedEffect
        val begun = System.nanoTime()
        var last = begun
        while (true) {
            delay(33)
            val now = System.nanoTime()
            val age = (now - begun) / 1e9f
            // Full speed, then slowing over the last two seconds, then still: no frames at all.
            val speed = (1f - (age - (FLOW_FOR - 2f)) / 2f).coerceIn(0f, 1f)
            if (speed <= 0f) break
            t.floatValue += (now - last) / 1e9f * speed
            last = now
        }
    }
    // Always the same clock: pausing it just stops it advancing, so the blobs rest where they are rather than jump.
    CompositionLocalProvider(LocalFlow provides t, content = content)
}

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

// ---------------------------------------------------------------- Liquid backgrounds

/**
 * Three soft blobs of the theme's colours drifting through a card on slow, never-repeating paths, like light through
 * a lava lamp. Static (but still placed) when nothing should flow.
 */
fun DrawScope.drawLiquid(colors: List<Color>, t: Float, seed: Int) {
    if (colors.isEmpty()) return
    val w = size.width; val h = size.height
    val r = maxOf(w, h) * .75f
    colors.forEachIndexed { i, c ->
        val s = seed * .37f + i * 2.1f
        // Each blob on its own slow Lissajous path.
        val x = w * (.5f + .42f * sin(t * (.11f + i * .03f) + s))
        val y = h * (.5f + .42f * cos(t * (.09f + i * .025f) + s * 1.3f))
        drawCircle(Brush.radialGradient(listOf(c, c.copy(alpha = 0f)), Offset(x, y), r), r, Offset(x, y))
    }
}

/** The card's liquid fill, read from the shared flow clock in draw only. */
internal fun Modifier.liquidFill(colors: List<Color>, flow: State<Float>?, seed: Int): Modifier =
    drawBehind { drawLiquid(colors, flow?.value ?: 0f, seed) }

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
 * The app pages' top edge while being pulled: it leads under the finger and lags at the sides, like liquid drawn up
 * from one point. [bulge] is how much, 0 to 1; [at] where the finger is, 0 (left) to 1 (right).
 */
class LiquidEdgeShape(private val corner: Float, private val bulge: Float, private val at: Float, private val depth: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width; val h = size.height
        val sag = depth * bulge
        if (abs(sag) < .5f) return Outline.Rounded(RoundRect(Rect(Offset.Zero, size), topLeft = CornerRadius(corner), topRight = CornerRadius(corner)))
        val x = w * at.coerceIn(.15f, .85f)
        // Pulled, the sides lag below the point under the finger; wobbling past flat, the middle dips instead.
        val side = sag.coerceAtLeast(0f); val peak = (-sag).coerceAtLeast(0f)
        return Outline.Generic(Path().apply {
            moveTo(0f, h)
            lineTo(0f, side + corner)
            quadraticTo(0f, side, corner, side)
            // Up to the finger and back down, in two smooth curves.
            cubicTo(x - w * .25f, side, x - w * .18f, peak, x, peak)
            cubicTo(x + w * .18f, peak, x + w * .25f, side, w - corner, side)
            quadraticTo(w, side, w, side + corner)
            lineTo(w, h)
            close()
        })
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

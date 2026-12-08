package com.zpic.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zpic.launcher.data.ClockMotion
import kotlin.math.cos
import kotlin.math.sin

/*
 * The clock faces drawn rather than typeset: a seven-segment display and the rings. Both read the entrance (0 to 1)
 * only in draw blocks, so it never recomposes them.
 */

// ---------------------------------------------------------------- Seven segments

/** Which of the seven segments (a top, b top right, c bottom right, d bottom, e bottom left, f top left, g middle) each digit lights. */
private val segmentsOf = mapOf(
    0 to "abcdef", 1 to "bc", 2 to "abged", 3 to "abgcd", 4 to "fgbc", 5 to "afgcd", 6 to "afgedc", 7 to "abc", 8 to "abcdefg", 9 to "abcdfg",
)

/** The segments lit for [ch], by value, so digits in any script work; none for anything else. */
internal fun segments(ch: Char): Set<Char> = Character.digit(ch, 10).takeIf { it >= 0 }?.let { segmentsOf[it]?.toSet() } ?: emptySet()

/**
 * One seven-segment digit [height] tall. Each segment is a long hexagon with pointed ends, a hair apart from its
 * neighbours. [slant] leans it like a watch display; [ghost] shows the unlit segments faintly. A change fades each
 * segment on or off (a cut with Still motion); the entrance lights the segments one after another.
 */
@Composable
internal fun SegmentDigit(ch: Char, height: Dp, ink: Color, slant: Float, ghost: Boolean, weight: Float, motion: ClockMotion, index: Int) {
    val target = remember(ch) { segments(ch) }
    var from by remember { mutableStateOf(target) }
    var to by remember { mutableStateOf(target) }
    val change = remember { Animatable(1f) }
    LaunchedEffect(target) {
        if (target == to) return@LaunchedEffect
        from = to; to = target
        if (motion == ClockMotion.Still) change.snapTo(1f) else { change.snapTo(0f); change.animateTo(1f, tween(320, easing = FastOutSlowInEasing)) }
    }
    val intro = LocalClockIntro.current
    val w = height * .52f
    val lean = height * kotlin.math.abs(slant)
    Canvas(Modifier.size(w + lean, height)) {
        val h = size.height; val wd = w.toPx()
        val t = wd * .17f * weight.coerceIn(.6f, 1.2f)
        val gap = t * .14f
        val shift = lean.toPx()
        // Leans the whole digit: each point moves right the higher it sits.
        fun p(x: Float, y: Float) = Offset(x + shift * (1f - y / h) * (if (slant >= 0f) 1f else -1f) + (if (slant < 0f) shift else 0f), y)
        fun horizontal(y: Float): Path {
            val x1 = t / 2 + gap; val x2 = wd - t / 2 - gap
            return Path().apply {
                val a = p(x1, y); moveTo(a.x, a.y)
                listOf(p(x1 + t / 2, y - t / 2), p(x2 - t / 2, y - t / 2), p(x2, y), p(x2 - t / 2, y + t / 2), p(x1 + t / 2, y + t / 2)).forEach { lineTo(it.x, it.y) }
                close()
            }
        }
        fun vertical(x: Float, y1: Float, y2: Float): Path {
            val a1 = y1 + gap; val a2 = y2 - gap
            return Path().apply {
                val a = p(x, a1); moveTo(a.x, a.y)
                listOf(p(x + t / 2, a1 + t / 2), p(x + t / 2, a2 - t / 2), p(x, a2), p(x - t / 2, a2 - t / 2), p(x - t / 2, a1 + t / 2)).forEach { lineTo(it.x, it.y) }
                close()
            }
        }
        val top = t / 2; val mid = h / 2; val bottom = h - t / 2
        val left = t / 2; val right = wd - t / 2
        val shapes = mapOf(
            'a' to horizontal(top), 'g' to horizontal(mid), 'd' to horizontal(bottom),
            'f' to vertical(left, top, mid), 'b' to vertical(right, top, mid),
            'e' to vertical(left, mid, bottom), 'c' to vertical(right, mid, bottom),
        )
        val ip = intro()
        val p = change.value
        "abcdefg".forEachIndexed { i, s ->
            // Lit one after another on the entrance, across the digits.
            val enter = ((ip * 1.5f - (index * 7 + i) / 40f) / .5f).coerceIn(0f, 1f)
            val was = if (s in from) 1f else 0f; val now = if (s in to) 1f else 0f
            val lit = was + (now - was) * p
            val a = maxOf(lit, if (ghost) .1f else 0f) * enter
            if (a > .01f) drawPath(shapes.getValue(s), ink.copy(alpha = ink.alpha * a))
        }
    }
}

/** A seven-segment time: hours and minutes, two square dots between them that can pulse. */
@Composable
internal fun SegmentTime(hour: String, minute: String, ink: Color, height: Dp, slant: Float, ghost: Boolean, weight: Float, motion: ClockMotion, blink: () -> Float) {
    val intro = LocalClockIntro.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(height * .1f)) {
        hour.forEachIndexed { i, ch -> key(i) { SegmentDigit(ch, height, ink, slant, ghost, weight, motion, i) } }
        Canvas(Modifier.size(height * .16f, height)) {
            val a = blink() * ((intro() * 1.6f - .3f).coerceIn(0f, 1f))
            val d = size.width * .9f
            for (y in listOf(.32f, .68f)) drawRect(ink.copy(alpha = ink.alpha * a), Offset((size.width - d) / 2, size.height * y - d / 2), Size(d, d))
        }
        minute.forEachIndexed { i, ch -> key(10 + i) { SegmentDigit(ch, height, ink, slant, ghost, weight, motion, hour.length + i + 1) } }
    }
}

// ---------------------------------------------------------------- Rings

/**
 * The time as progress around a dial [size] across: Rings draws the minutes as an outer ring and the hours as an
 * inner one; Arc draws the minutes as one arc open at the bottom; Minute dots lights one dot for each minute gone.
 * The rings sweep in on the entrance. What sits in the middle is the caller's.
 */
@Composable
internal fun RingDial(minuteOf60: Float, hourOf12: Float, size: Dp, ink: Color, accent: Color, design: String, weight: Float, centre: @Composable () -> Unit) {
    val intro = LocalClockIntro.current
    Box(Modifier.size(size), Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val e = FastOutSlowInEasing.transform(intro().coerceIn(0f, 1f))
            val stroke = this.size.minDimension * .055f * weight.coerceIn(.6f, 1.2f)
            val track = ink.copy(alpha = ink.alpha * .14f)
            fun ring(inset: Float, start: Float, sweep: Float, fill: Float, c: Color) {
                val d = this.size.minDimension - inset * 2
                val tl = Offset(inset, inset); val sz = Size(d, d)
                drawArc(track, start, sweep, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
                if (fill > .002f) drawArc(c, start, sweep * fill, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            when (design) {
                "Arc" -> ring(stroke, 135f, 270f, minuteOf60 * e, accent)
                "Minute dots" -> {
                    val r = this.size.minDimension / 2 - stroke
                    val lit = (minuteOf60 * 60f * e).toInt()
                    for (i in 0 until 60) {
                        val ang = Math.toRadians((i * 6 - 90).toDouble())
                        val at = Offset(center.x + (r * cos(ang)).toFloat(), center.y + (r * sin(ang)).toFloat())
                        val now = i == lit
                        drawCircle(if (now) accent else if (i < lit) ink else track, if (now) stroke * .75f else if (i % 5 == 0) stroke * .5f else stroke * .32f, at)
                    }
                }
                else -> {
                    ring(stroke, -90f, 360f, minuteOf60 * e, accent)
                    ring(stroke * 2.8f, -90f, 360f, hourOf12 * e, ink)
                }
            }
        }
        centre()
    }
}

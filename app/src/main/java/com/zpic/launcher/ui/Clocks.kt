package com.zpic.launcher.ui

import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.zpic.launcher.data.ClockMotion
import com.zpic.launcher.data.ClockStyle
import com.zpic.launcher.data.ClockTint
import com.zpic.launcher.data.ClockWeight
import com.zpic.launcher.data.DateStyle
import com.zpic.launcher.data.HomeAlign
import com.zpic.launcher.data.HourFormat
import com.zpic.launcher.data.MotionLevel
import com.zpic.launcher.data.Settings
import com.zpic.launcher.system.SystemActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Date
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** While arranging the home screen, tapping must never open anything. */
val LocalHomeEditing = androidx.compose.runtime.compositionLocalOf { false }

/** How far the clock's entrance has got, 0 to 1. Read only in draw and layer blocks, so it never recomposes. */
internal val LocalClockIntro = staticCompositionLocalOf<() -> Float> { { 1f } }

// ---------------------------------------------------------------- Designs

/** The designs each clock style comes in. The first is its default. */
val clockDesigns: Map<ClockStyle, List<String>> = mapOf(
    ClockStyle.Stacked to listOf("Classic", "Outline", "Bold hour"),
    ClockStyle.Inline to listOf("Colon", "Dot", "Compact"),
    ClockStyle.OneUi to listOf("Slim", "Light", "Two lines"),
    ClockStyle.Ios to listOf("Bold", "Outline", "Soft"),
    ClockStyle.Dots to listOf("Round dots", "Stacked dots", "Blocks", "Rings"),
    ClockStyle.Accent to listOf("Hour", "Minute", "Duo"),
    ClockStyle.Hyper to listOf("Condensed", "Stacked", "Outline"),
    ClockStyle.Cards to listOf("Rounded", "Pill", "Flip cards"),
    ClockStyle.Analog to listOf("Minimal", "Numbers", "Ticks"),
    ClockStyle.Words to listOf("lowercase", "UPPERCASE", "Sentence"),
    ClockStyle.Small to listOf("Plain", "Pill", "Outline"),
    ClockStyle.Segment to listOf("Plain", "Italic", "Ghost"),
    ClockStyle.Rings to listOf("Rings", "Arc", "Minute dots"),
    ClockStyle.Editorial to listOf("Serif", "Italic", "Mixed"),
    ClockStyle.Column to listOf("Column", "Thin", "Two-tone"),
)

/** What each style is called: by what it looks like, never by whose phone it resembles. */
val ClockStyle.title: String get() = when (this) {
    ClockStyle.Stacked -> "Stacked"
    ClockStyle.Inline -> "Inline"
    ClockStyle.OneUi -> "Slim"
    ClockStyle.Ios -> "Bold"
    ClockStyle.Dots -> "Dot matrix"
    ClockStyle.Accent -> "Two-tone"
    ClockStyle.Hyper -> "Condensed"
    ClockStyle.Cards -> "Cards"
    ClockStyle.Analog -> "Analog"
    ClockStyle.Words -> "In words"
    ClockStyle.Small -> "Small"
    ClockStyle.Segment -> "Segment"
    ClockStyle.Rings -> "Rings"
    ClockStyle.Editorial -> "Editorial"
    ClockStyle.Column -> "Column"
    ClockStyle.Hidden -> "No clock"
}

/** Styles set in type, which the clock's own typeface changes; the rest draw their digits (dots, segments, hands). */
val ClockStyle.takesTypeface: Boolean get() = this != ClockStyle.Dots && this != ClockStyle.Segment && this != ClockStyle.Analog && this != ClockStyle.Hidden

/** How far the time may grow taller than it is wide-scaled when it stretches: Apple's lock screen goes about this far. */
internal const val STRETCH_TALL = 2.6f

/**
 * The time's horizontal and vertical scale in a frame [fx] by [fy] times its own size. Keeping its shape, it grows
 * evenly by the tighter of the two. Stretching, as Apple's lock screen clock does, its width still follows that even
 * scale (it never grows wider than it fits), and its height goes on to fill the frame, up to [STRETCH_TALL] times.
 */
internal fun timeScales(fx: Float, fy: Float, max: Float, stretch: Boolean): Pair<Float, Float> {
    val k = minOf(fx, fy, max)
    return if (stretch) k to minOf(fy, k * STRETCH_TALL) else k to k
}

/**
 * Where the time sits on home: whatever room the date and other lines leave in the [frame], the time scaled into it
 * by [timeScales], aligned by [alignX]. Without a frame (the settings' previews) the time is drawn at its own size.
 */
@Composable
private fun ColumnScope.TimeArea(frame: androidx.compose.ui.unit.DpSize?, stretch: Boolean, max: Float, alignX: Float, onNatural: ((Int, Int) -> Unit)?, time: @Composable () -> Unit) {
    if (frame == null) { time(); return }
    val frameH = with(androidx.compose.ui.platform.LocalDensity.current) { frame.height.roundToPx() }
    androidx.compose.ui.layout.Layout(time, Modifier.weight(1f).fillMaxWidth()) { measurables, c ->
        val p = measurables.firstOrNull()?.measure(androidx.compose.ui.unit.Constraints()) ?: return@Layout layout(c.maxWidth, c.maxHeight) {}
        // The lines take what the frame doesn't give the time: the face's natural height is the time's plus theirs.
        onNatural?.invoke(p.width, p.height + (frameH - c.maxHeight).coerceAtLeast(0))
        val (sx, sy) = timeScales(c.maxWidth.toFloat() / p.width.coerceAtLeast(1), c.maxHeight.toFloat() / p.height.coerceAtLeast(1), max, stretch)
        layout(c.maxWidth, c.maxHeight) {
            val x = ((c.maxWidth - p.width * sx) * alignX).toInt()
            val y = ((c.maxHeight - p.height * sy) / 2).toInt()
            p.placeWithLayer(x, y) { scaleX = sx; scaleY = sy; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f) }
        }
    }
}

/** The design chosen for [style], or its default. */
fun Settings.clockDesign(style: ClockStyle = clock): String {
    val designs = clockDesigns[style].orEmpty()
    val saved = clockVariants[style.name]?.let { renamedDesigns[it] ?: it }
    return saved?.takeIf { it in designs } ?: designs.firstOrNull().orEmpty()
}

/** Designs saved under the names they had before, by the names they have now. */
private val renamedDesigns = mapOf("Pixel blocks" to "Blocks", "Dot matrix" to "Round dots", "Hollow dots" to "Rings")

/** The dot-matrix face's one accent: a signal red dot, the only colour on an otherwise single-colour face. */
private val SignalRed = Color(0xFFE5322D)

// ---------------------------------------------------------------- Time

/** Where the clock reads the time from. Only tests replace it, to step the time frame by frame. */
internal var clockNow: () -> Long = { System.currentTimeMillis() }

private fun calendarNow(): Calendar = Calendar.getInstance().apply { timeInMillis = clockNow() }

/** The time, refreshed on the minute, or on the second when something on the face needs it. */
@Composable
private fun rememberNow(resumeTick: Int, everySecond: Boolean): Calendar {
    // Only while home is on screen: behind an app (or the app pages) it woke the phone every second or minute for nothing.
    // Back on screen it reads the time at once and carries on.
    val onScreen = rememberOnScreen()
    val now by produceState(calendarNow(), resumeTick, everySecond, onScreen) {
        value = calendarNow()
        while (onScreen) {
            val c = calendarNow()
            value = c
            val unit = if (everySecond) 1_000L else 60_000L
            delay(unit - (c.timeInMillis % unit))
        }
    }
    return now
}

private fun ClockWeight.font() = when (this) {
    ClockWeight.Thin -> FontWeight.Thin
    ClockWeight.Light -> FontWeight.Light
    ClockWeight.Regular -> FontWeight.Normal
    ClockWeight.Medium -> FontWeight.Medium
    ClockWeight.Bold -> FontWeight.Bold
}

/** How heavy the dots and hands are, so Weight means something on faces that aren't text. */
private fun ClockWeight?.stroke() = when (this) {
    ClockWeight.Thin -> .55f
    ClockWeight.Light -> .78f
    null, ClockWeight.Regular -> 1f
    ClockWeight.Medium -> 1.08f
    ClockWeight.Bold -> 1.16f
}

/** The clock's own alignment, falling back to the pinned apps' so older layouts look the same. */
fun Settings.clockAlignment(): HomeAlign = clockAlign ?: align

fun HomeAlign.horizontal(): Alignment.Horizontal = when (this) {
    HomeAlign.Start -> Alignment.Start
    HomeAlign.Center -> Alignment.CenterHorizontally
    HomeAlign.End -> Alignment.End
}

// ---------------------------------------------------------------- Pixel faces

/** The dot-matrix face's digits on the classic 5 × 7 grid of matrix displays, rounded and open. */
private val dotDigits = mapOf(
    '0' to "01110 10001 10001 10001 10001 10001 01110", '1' to "00100 01100 00100 00100 00100 00100 01110",
    '2' to "01110 10001 00001 00110 01000 10000 11111", '3' to "11111 00010 00100 00010 00001 10001 01110",
    '4' to "00010 00110 01010 10010 11111 00010 00010", '5' to "11111 10000 11110 00001 00001 10001 01110",
    '6' to "00110 01000 10000 11110 10001 10001 01110", '7' to "11111 00001 00010 00100 01000 01000 01000",
    '8' to "01110 10001 10001 01110 10001 10001 01110", '9' to "01110 10001 10001 01111 00001 00010 01100",
)

/**
 * The pixel-block face's digits: solid strokes one block wide on a 5 × 7 grid,
 * the outer corners cut, the one with a flag and no foot, the nine with a hook.
 */
private val blockDigits = mapOf(
    '0' to "01110 10001 10001 10001 10001 10001 01110", '1' to "00100 01100 00100 00100 00100 00100 00100",
    '2' to "01110 10001 00001 00010 00100 01000 11111", '3' to "11110 00001 00001 01110 00001 00001 11110",
    '4' to "00010 00110 01010 10010 11111 00010 00010", '5' to "11111 10000 11110 00001 00001 10001 01110",
    '6' to "01110 10000 10000 11110 10001 10001 01110", '7' to "11111 00001 00010 00100 01000 01000 01000",
    '8' to "01110 10001 10001 01110 10001 10001 01110", '9' to "01110 10001 10001 01111 00001 00001 01110",
)

private enum class PixelLook { Blocks, Dots, Rings }

/** The lit cells of a digit, row by row. Digits in any script are drawn by value. */
private fun glyphOf(ch: Char, look: PixelLook): List<BooleanArray> {
    val value = Character.digit(ch, 10)
    val rows = (if (value < 0) null else (if (look == PixelLook.Blocks) blockDigits else dotDigits)['0' + value])?.split(' ')
        ?: List(7) { "00000" }
    return rows.map { r -> BooleanArray(5) { r[it] == '1' } }
}

private fun List<BooleanArray>.on(x: Int, y: Int) = y in indices && x in 0 until 5 && this[y][x]

private fun ease(t: Float) = FastOutSlowInEasing.transform(t.coerceIn(0f, 1f))

/**
 * How far one cell has grown in on the entrance, 0 to 1: a wave across the face, cell by cell, digit by digit. The
 * wave is spread over the whole entrance so the last cell (the seconds' last) finishes exactly when it ends; it used
 * to start too late for the seconds, which stayed half drawn as scattered dots for good.
 */
private fun entered(ip: Float, index: Int, x: Int, y: Int): Float {
    if (ip >= 1f) return 1f
    val wave = ((index * 5 + x + y) / 50f).coerceIn(0f, 1f)
    return ease((ip - wave * .5f) / .5f)
}

/**
 * One digit drawn from cells, changing in the chosen motion: Pixels rebuilds it cell by cell in a diagonal wave, Roll
 * scrolls the old rows up and the new ones in from below, Flip folds the old digit away and the new one open, Fade
 * cross-fades. The entrance builds every cell up in a wave across the face. [quick] is for the seconds, which
 * change every second and must settle well within it.
 */
@Composable
private fun PixelDigit(ch: Char, cell: Dp, ink: Color, look: PixelLook, weight: Float, motion: ClockMotion, index: Int, quick: Boolean = false) {
    val glyph = remember(ch, look) { glyphOf(ch, look) }
    var from by remember { mutableStateOf(glyph) }
    var to by remember { mutableStateOf(glyph) }
    val change = remember { Animatable(1f) }
    val reduced = LocalMotion.current.level == MotionLevel.Reduced
    val effective = if (reduced && motion != ClockMotion.Still) ClockMotion.Fade else motion
    LaunchedEffect(glyph) {
        if (glyph === to) return@LaunchedEffect
        from = to; to = glyph
        if (effective == ClockMotion.Still) change.snapTo(1f)
        else {
            val ms = when (effective) { ClockMotion.Pixels -> if (quick) 420 else 760; ClockMotion.Fade -> if (quick) 220 else 360; else -> if (quick) 300 else 480 }
            change.snapTo(0f); change.animateTo(1f, tween(ms, easing = if (effective == ClockMotion.Pixels) LinearEasing else FastOutSlowInEasing))
        }
    }
    val intro = LocalClockIntro.current
    Canvas(Modifier.size(cell * 5, cell * 7).clipToBounds()) {
        val step = cell.toPx()
        val p = change.value
        val ip = intro()
        val radius = step * .34f
        val moving = p < 1f
        // Draws one glyph's lit cells, shifted down by [dy] cells, squashed to [sy] about the middle, at [a] alpha,
        // each cell grown to [grow] (cell, row, column) of its full size.
        fun glyph(g: List<BooleanArray>, dy: Float, sy: Float, a: Float, grow: (Int, Int) -> Float) {
            if (a <= .01f || sy <= .01f) return
            val mid = step * 3.5f
            // Whole blocks go into one shape, drawn once: at a see-through ink (the seconds), overlapping edges drawn
            // twice showed as a grid of lines.
            val solid = Path()
            val c = ink.copy(alpha = ink.alpha * a)
            for (y in 0 until 7) for (x in 0 until 5) {
                if (!g.on(x, y)) continue
                val enter = entered(ip, index, x, y)
                val scale = grow(x, y) * enter
                if (scale <= .01f) continue
                val cx = (x + .5f) * step
                val cy = mid + ((y + .5f + dy) * step - mid) * sy
                when (look) {
                    PixelLook.Dots -> drawCircle(c, step * minOf(.44f * weight, .48f) * scale, Offset(cx, cy))
                    PixelLook.Rings -> drawCircle(c, step * .36f * scale, Offset(cx, cy), style = Stroke(step * .13f * weight))
                    // Lighter weights draw each block smaller, standing apart; regular and up join them into strokes.
                    PixelLook.Blocks -> if (scale >= .999f && sy >= .999f && weight >= .99f) {
                        // Whole blocks run into their neighbours; a corner is cut only where nothing touches it, so the
                        // steps of a diagonal (the 2, the 7) join into one staircase instead of separate squares.
                        fun cut(dx: Int, dyy: Int) = if (!g.on(x + dx, y) && !g.on(x, y + dyy) && !g.on(x + dx, y + dyy)) CornerRadius(radius) else CornerRadius.Zero
                        val top = cy - step / 2
                        // Neighbours overlap by a pixel or so, so no hairline seam shows between blocks at any size.
                        val seam = maxOf(1.2f, step * .08f)
                        solid.addRoundRect(RoundRect(x * step, top, (x + 1) * step + seam, top + step + seam, cut(-1, -1), cut(1, -1), cut(1, 1), cut(-1, 1)))
                    } else {
                        val k = scale * weight.coerceAtMost(1f)
                        val w = step * k; val h = step * k * sy
                        drawRoundRect(c, Offset(cx - w / 2, cy - h / 2), Size(w, h), CornerRadius(radius * k))
                    }
                }
            }
            if (!solid.isEmpty) drawPath(solid, c)
        }
        // Unlit dots stay faintly visible on dot faces, as on a real matrix display: full size and dim on the round
        // dots, so every digit sits on one even grid; small on the rings.
        if (look != PixelLook.Blocks) for (y in 0 until 7) for (x in 0 until 5) {
            val enter = entered(ip, index, x, y)
            val r = if (look == PixelLook.Dots) step * minOf(.44f * weight, .48f) else step * .16f
            drawCircle(ink.copy(alpha = ink.alpha * (if (look == PixelLook.Dots) .07f else .1f) * enter), r, Offset((x + .5f) * step, (y + .5f) * step))
        }
        if (!moving) { glyph(to, 0f, 1f, 1f) { _, _ -> 1f }; return@Canvas }
        when (effective) {
            ClockMotion.Roll -> {
                // Like a counter: the whole digit scrolls up one height, the new one following from below.
                val e = ease(p)
                glyph(from, -7f * e, 1f, 1f) { _, _ -> 1f }
                glyph(to, 7f * (1f - e), 1f, 1f) { _, _ -> 1f }
            }
            ClockMotion.Flip -> {
                // Folds flat about its middle, then opens out as the new digit, like a turning card.
                if (p < .5f) glyph(from, 0f, 1f - ease(p * 2f), 1f) { _, _ -> 1f }
                else glyph(to, 0f, ease((p - .5f) * 2f), 1f) { _, _ -> 1f }
            }
            ClockMotion.Fade -> { glyph(from, 0f, 1f, 1f - ease(p)) { _, _ -> 1f }; glyph(to, 0f, 1f, ease(p)) { _, _ -> 1f } }
            else -> {
                // Pixels: cells only in the old digit shrink away and cells only in the new one grow, in a wave from
                // the top left; cells in both stay lit throughout.
                fun local(x: Int, y: Int) = ease(((p - (x + y) / 10f * .45f) / .55f).coerceIn(0f, 1f))
                glyph(from, 0f, 1f, 1f) { x, y -> if (to.on(x, y)) 1f else 1f - local(x, y) }
                glyph(to, 0f, 1f, 1f) { x, y -> if (from.on(x, y)) 0f else local(x, y) }
            }
        }
    }
}

/**
 * The separator for the pixel faces: two cells in the middle rows, pulsing with the seconds if asked; or, given an
 * [accent], one dot of it in the middle row, the face's only colour.
 */
@Composable
private fun PixelColon(cell: Dp, ink: Color, look: PixelLook, blink: () -> Float, weight: Float = 1f, accent: Color? = null) {
    val intro = LocalClockIntro.current
    Canvas(Modifier.size(cell * 2, cell * 7)) {
        val step = cell.toPx()
        val a = blink() * ease(intro() * 1.6f - .3f)
        if (a <= .01f) return@Canvas
        if (accent != null) { drawCircle(accent.copy(alpha = accent.alpha * a), step * minOf(.5f * weight, .56f), Offset(step, 3.5f * step)); return@Canvas }
        val c = ink.copy(alpha = ink.alpha * a)
        for (row in listOf(2, 4)) {
            val cx = step; val cy = (row + .5f) * step
            when (look) {
                PixelLook.Blocks -> { val k = step * weight.coerceAtMost(1f); drawRoundRect(c, Offset(cx - k / 2, cy - k / 2), Size(k, k), CornerRadius(k * .34f)) }
                PixelLook.Dots -> drawCircle(c, step * .42f, Offset(cx, cy))
                PixelLook.Rings -> drawCircle(c, step * .36f, Offset(cx, cy), style = Stroke(step * .13f))
            }
        }
    }
}

@Composable
private fun PixelTime(
    hour: String, minute: String, seconds: String?, ink: Color, look: PixelLook, weight: Float, motion: ClockMotion, blink: () -> Float,
    stacked: Boolean = false, accent: Color? = null,
) {
    // Seven rows of 14 dp: as tall as the other styles' digits, so it starts the same size before it scales to its frame.
    val cell = 14.dp
    if (stacked) {
        // Hours over minutes, a row of empty grid between them; the accent dot rides beside the hours.
        Column(verticalArrangement = Arrangement.spacedBy(cell)) {
            Row(verticalAlignment = Alignment.Bottom) {
                hour.forEachIndexed { i, ch -> key(i) { PixelDigit(ch, cell, ink, look, weight, motion, i); if (i < hour.lastIndex) Spacer(Modifier.width(cell)) } }
                if (accent != null) { Spacer(Modifier.width(cell * .5f)); PixelColon(cell, ink, look, blink, weight, accent) }
            }
            Row(verticalAlignment = Alignment.Bottom) {
                minute.forEachIndexed { i, ch -> key(10 + i) { PixelDigit(ch, cell, ink, look, weight, motion, hour.length + i); if (i < minute.lastIndex) Spacer(Modifier.width(cell)) } }
                if (seconds != null) {
                    Spacer(Modifier.width(cell * 1.2f))
                    seconds.forEachIndexed { i, ch -> key(20 + i) { PixelDigit(ch, cell * .55f, ink.copy(alpha = ink.alpha * .8f), look, weight, motion, 6 + i, quick = true); if (i == 0) Spacer(Modifier.width(cell * .55f)) } }
                }
            }
        }
        return
    }
    Row(verticalAlignment = Alignment.Bottom) {
        hour.forEachIndexed { i, ch -> key(i) { PixelDigit(ch, cell, ink, look, weight, motion, i); Spacer(Modifier.width(cell)) } }
        PixelColon(cell, ink, look, blink, weight, accent)
        Spacer(Modifier.width(cell))
        minute.forEachIndexed { i, ch -> key(10 + i) { PixelDigit(ch, cell, ink, look, weight, motion, hour.length + i + 1); if (i < minute.lastIndex) Spacer(Modifier.width(cell)) } }
        if (seconds != null) {
            // Smaller, and changing quickly: they turn over every second, so they must settle well within one.
            Spacer(Modifier.width(cell * 1.2f))
            seconds.forEachIndexed { i, ch -> key(20 + i) { PixelDigit(ch, cell * .55f, ink.copy(alpha = ink.alpha * .8f), look, weight, motion, 6 + i, quick = true); if (i == 0) Spacer(Modifier.width(cell * .55f)) } }
        }
    }
}

// ---------------------------------------------------------------- Text faces

/** Per-character text that animates each digit as it changes, and rises in on the entrance. */
@Composable
private fun Ticker(text: String, motion: ClockMotion, offset: Int = 0, cell: @Composable (Char) -> Unit) {
    val m = LocalMotion.current
    val intro = LocalClockIntro.current
    val effective = if (m.level == MotionLevel.Reduced && motion != ClockMotion.Still) ClockMotion.Fade else motion
    Row {
        text.forEachIndexed { i, ch ->
            key(i) {
                Box(Modifier.graphicsLayer {
                    // Each digit's rise takes most of the entrance, overlapping the next, so the motion stays even.
                    val t = ease((intro() * 1.3f - (offset + i) * .06f) / .85f)
                    alpha = t
                    translationY = (1f - t) * 28.dp.toPx()
                }) {
                    when (effective) {
                        ClockMotion.Still -> cell(ch)
                        ClockMotion.Flip -> FlipCell(ch, cell)
                        else -> DigitSlot(ch, effective, quick = m.level == MotionLevel.Reduced, cell)
                    }
                }
            }
        }
    }
}

/** The clock's one easing: a quick start and a long, calm settle, with nothing overshooting. */
private val SlotEase = androidx.compose.animation.core.CubicBezierEasing(.2f, 0f, 0f, 1f)

/**
 * One digit's place on a text face. While a digit changes, the old one and the new are laid out side by side in the
 * slot, and how far the change has got is read only where they're placed and drawn: a change costs a few frames of
 * drawing and never rebuilds the clock. The slot's width eases from the old digit's to the new one's, so a narrow 1
 * giving way to a wide 8 slides the clock over smoothly instead of jumping it.
 *
 * Roll is an odometer: the old digit rides up out of the slot as the new one rises into it, softly blurred at its
 * fastest. Fade is a focus pull: the old digit blurs and dims away as the new one sharpens in. Pixels dissolves: the
 * old digit swells and blurs out while the new one gathers in from smaller.
 */
@Composable
private fun DigitSlot(ch: Char, motion: ClockMotion, quick: Boolean, cell: @Composable (Char) -> Unit) {
    var now by remember { mutableStateOf(ch) }
    var before by remember { mutableStateOf<Char?>(null) }
    val change = remember { Animatable(1f) }
    LaunchedEffect(ch) {
        if (ch == now) return@LaunchedEffect
        before = now; now = ch
        change.snapTo(0f)
        val ms = when { quick -> 260; motion == ClockMotion.Roll -> 720; motion == ClockMotion.Pixels -> 620; else -> 560 }
        change.animateTo(1f, tween(ms, easing = SlotEase))
        before = null
    }
    val old = before
    val blurs = android.os.Build.VERSION.SDK_INT >= 31 && !quick
    androidx.compose.ui.layout.Layout(
        content = { if (old != null) Box { cell(old) }; Box { cell(now) } },
        modifier = if (motion == ClockMotion.Roll) Modifier.clipToBounds() else Modifier,
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placed = measurables.map { it.measure(loose) }
        val next = placed.last()
        val prev = placed.getOrNull(placed.size - 2)?.takeIf { placed.size > 1 }
        // Read here only when the widths differ, so an even change doesn't re-measure every frame.
        val width = if (prev != null && prev.width != next.width) (prev.width + (next.width - prev.width) * change.value).roundToInt() else next.width
        val height = maxOf(next.height, prev?.height ?: 0)
        layout(width, height) {
            fun soft(px: Float) = if (blurs && px > .4f) androidx.compose.ui.graphics.BlurEffect(px, px, androidx.compose.ui.graphics.TileMode.Decal) else null
            prev?.placeWithLayer((width - prev.width) / 2, 0) {
                val t = change.value
                when (motion) {
                    ClockMotion.Roll -> { translationY = -height * t; alpha = (1f - t * 1.25f).coerceIn(0f, 1f); renderEffect = soft(sin(t * PI.toFloat()) * 3f * density) }
                    ClockMotion.Pixels -> { val s = 1f + .18f * t; scaleX = s; scaleY = s; alpha = 1f - t; renderEffect = soft(t * 7f * density) }
                    else -> { val s = 1f - .04f * t; scaleX = s; scaleY = s; alpha = 1f - t; renderEffect = soft(t * 6f * density) }
                }
            }
            next.placeWithLayer((width - next.width) / 2, 0) {
                val t = if (prev == null) 1f else change.value
                if (t >= 1f) return@placeWithLayer
                when (motion) {
                    ClockMotion.Roll -> { translationY = height * (1f - t); alpha = ((t - .08f) / .7f).coerceIn(0f, 1f); renderEffect = soft(sin(t * PI.toFloat()) * 3f * density) }
                    ClockMotion.Pixels -> { val s = .84f + .16f * t; scaleX = s; scaleY = s; alpha = t; renderEffect = soft((1f - t) * 7f * density) }
                    else -> { val s = 1.04f - .04f * t; scaleX = s; scaleY = s; alpha = t; renderEffect = soft((1f - t) * 6f * density) }
                }
            }
        }
    }
}

/** The top or bottom half of whatever is drawn, for the two leaves of a split-flap card. */
private class HalfShape(private val top: Boolean) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(size: Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density) =
        androidx.compose.ui.graphics.Outline.Rectangle(if (top) androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height / 2) else androidx.compose.ui.geometry.Rect(0f, size.height / 2, size.width, size.height))
}
private val TopHalf = HalfShape(true)
private val BottomHalf = HalfShape(false)

/**
 * A digit on a split-flap card. The new digit's top half is already showing behind; the old top leaf falls forward
 * over the hinge, and the new bottom leaf drops into place over the old bottom one, settling with a small bounce.
 */
@Composable
private fun FlipCell(ch: Char, cell: @Composable (Char) -> Unit) {
    var old by remember { mutableStateOf(ch) }
    var new by remember { mutableStateOf(ch) }
    val fall = remember { Animatable(1f) }
    LaunchedEffect(ch) {
        if (ch == new) return@LaunchedEffect
        old = new; new = ch
        fall.snapTo(0f)
        fall.animateTo(1f, tween(560, easing = LinearEasing))
    }
    // Only which half of the fold it's in is read while composing; the angles are read as the leaves are drawn, so a
    // flip rebuilds the card twice (as it starts and at the hinge), not on every frame.
    val firstHalf by remember { androidx.compose.runtime.derivedStateOf { fall.value < .5f } }
    val moving by remember { androidx.compose.runtime.derivedStateOf { fall.value < 1f } }
    Box {
        // Behind: the new top, and until the new bottom leaf lands, the old bottom.
        Box(Modifier.graphicsLayer { clip = true; shape = TopHalf }) { cell(new) }
        Box(Modifier.graphicsLayer { clip = true; shape = BottomHalf }) { cell(if (firstHalf) old else new) }
        if (moving) {
            if (firstHalf) {
                // The old top leaf folds down to flat over the hinge, darkening as it turns away from the light.
                Box(Modifier.graphicsLayer {
                    val t = FastOutLinearInEasing.transform((fall.value * 2f).coerceIn(0f, 1f))
                    clip = true; shape = TopHalf; rotationX = -90f * t; cameraDistance = 18f * density; alpha = 1f - .35f * t
                }) { cell(old) }
            } else {
                // The new bottom leaf drops from flat to its place, easing in without a bounce.
                Box(Modifier.graphicsLayer {
                    val t = ((fall.value - .5f) * 2f).coerceIn(0f, 1f)
                    clip = true; shape = BottomHalf; rotationX = 90f * (1f - SlotEase.transform(t)); cameraDistance = 18f * density; alpha = .65f + .35f * t
                }) { cell(new) }
            }
        }
    }
}

@Composable
private fun Ticker(text: String, style: TextStyle, motion: ClockMotion, offset: Int = 0) = Ticker(text, motion, offset) { Text(it.toString(), style = style) }

// ---------------------------------------------------------------- Analog

@Composable
private fun AnalogFace(now: Calendar, size: Dp, ink: Color, accent: Color, weight: Float, design: String, seconds: Boolean) {
    val motion = LocalMotion.current
    val intro = LocalClockIntro.current
    val measurer = rememberTextMeasurer()
    // Minutes that only ever count up, midnight included, so the hand never spins backwards: today's minutes plus a
    // day count (it repeats every thousand days, small enough to stay exact as a float).
    val day = ((now.timeInMillis + now.get(Calendar.ZONE_OFFSET) + now.get(Calendar.DST_OFFSET)) / 86_400_000L % 1000L).toInt()
    val minutes = day * 1440 + now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
    val hand by animateFloatAsState(minutes.toFloat(), motion.settle(), label = "hand")
    // The second hand sweeps smoothly, frame by frame, only while seconds are shown.
    val sweep = remember { mutableFloatStateOf(0f) }
    // At most 30 times a second: smooth to the eye, half the redraws of running at the display's rate all day.
    // And only while home is on screen: under the app pages or behind an app, nothing needs the hand to move.
    val shown = rememberOnScreen()
    if (seconds && shown) LaunchedEffect(Unit) {
        var last = 0L
        while (true) withFrameMillis { t ->
            if (t - last >= 33L) { last = t; sweep.floatValue = (clockNow() % 60_000L) / 1000f }
        }
    }
    val numberStyle = TextStyle(color = ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    Canvas(Modifier.size(size)) {
        val c = center
        val r = this.size.minDimension / 2
        // On the entrance the hands sweep round from twelve to the time.
        val t = ease(intro() * 1.3f)
        fun at(deg: Float, len: Float) = Offset(c.x + cos((deg - 90f) * PI / 180).toFloat() * len, c.y + sin((deg - 90f) * PI / 180).toFloat() * len)
        when (design) {
            "Ticks" -> for (i in 0 until 60) {
                val hour = i % 5 == 0
                drawLine(ink.copy(alpha = if (hour) 1f else .45f), at(i * 6f, r * (if (hour) .82f else .88f)), at(i * 6f, r * .95f), r * (if (hour) .03f else .012f), StrokeCap.Round)
            }
            "Numbers" -> listOf(12, 3, 6, 9).forEachIndexed { i, n ->
                val layout = measurer.measure(n.toString(), numberStyle)
                val p = at(i * 90f, r * .8f)
                drawText(layout, topLeft = Offset(p.x - layout.size.width / 2f, p.y - layout.size.height / 2f))
            }
            else -> for (i in 0 until 12) drawCircle(ink.copy(alpha = if (i % 3 == 0) 1f else .5f), r * (if (i % 3 == 0) .035f else .02f), at(i * 30f, r * .92f))
        }
        // Where each hand is within its own turn, so the entrance sweeps it round once at most rather than
        // spinning the minute hand once for every hour of the day.
        drawLine(ink, c, at((hand % 720f) / 2f * t, r * .5f), r * .075f * weight, StrokeCap.Round)
        drawLine(accent, c, at((hand % 60f) * 6f * t, r * .76f), r * .045f * weight, StrokeCap.Round)
        if (seconds) drawLine(accent.copy(alpha = .9f), at(sweep.floatValue * 6f + 180f, r * .14f), at(sweep.floatValue * 6f * t, r * .84f), r * .018f, StrokeCap.Round)
        drawCircle(accent, r * .06f * weight.coerceAtLeast(1f), c)
    }
}

// ---------------------------------------------------------------- Words

private val ones = listOf("twelve", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven")
private val tens = listOf("", "ten", "twenty", "thirty", "forty", "fifty")
private val teens = listOf("ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen")

private fun numberWords(m: Int) = when {
    m < 10 -> "oh ${ones[m]}"
    m < 20 -> teens[m - 10]
    m % 10 == 0 -> tens[m / 10]
    else -> "${tens[m / 10]} ${ones[m % 10]}"
}

/** The time in words: as digits read out, or as people say it ("quarter past nine"). */
private fun words(h: Int, m: Int, spoken: Boolean): List<String> {
    if (!spoken) return listOf(ones[h % 12], if (m == 0) "o'clock" else numberWords(m))
    val next = ones[(h + 1) % 12]
    return when {
        m == 0 -> listOf("it's ${ones[h % 12]}", "o'clock")
        m == 15 -> listOf("quarter past", ones[h % 12])
        m == 30 -> listOf("half past", ones[h % 12])
        m == 45 -> listOf("quarter to", next)
        m < 30 -> listOf("${if (m == 1) "one minute" else numberWords(m).removePrefix("oh ") + " minutes"} past", ones[h % 12])
        else -> listOf("${(60 - m).let { if (it == 1) "one minute" else numberWords(it).removePrefix("oh ") + " minutes" }} to", next)
    }
}

// ---------------------------------------------------------------- Above compact app pages

/**
 * The clock that can take home's place above compact app pages (PagesAbove.Clock): your own clock face with its
 * date, as large as the space allows, centred under the status bar.
 */
@Composable
fun PagesClock(s: Settings, ink: Color, resumeTick: Int, modifier: Modifier = Modifier) {
    val face = remember(s) { s.copy(showDate = true) }
    Box(
        modifier.windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 32.dp).padding(top = 12.dp, bottom = 28.dp),
    ) {
        FitBox(Modifier.matchParentSize(), maxScale = 2.4f, alignX = .5f, alignY = .5f) {
            ClockFace(face, ink, resumeTick, Alignment.CenterHorizontally)
        }
    }
}

// ---------------------------------------------------------------- The face

@Composable
fun ClockFace(
    s: Settings, ink: Color, resumeTick: Int, horizontal: Alignment.Horizontal,
    /** On home: the frame the clock fills. The time adapts to it; the date and other lines keep their size. */
    frame: androidx.compose.ui.unit.DpSize? = null,
    /** Told the face's natural size in px (the time's own, plus its lines), so arranging can trim the frame to it. */
    onNatural: ((Int, Int) -> Unit)? = null,
) {
    val context = LocalContext.current
    val design = s.clockDesign()
    val motionLevel = LocalMotion.current.level
    val everySecond = s.clockSeconds || s.clockBlink
    val now = rememberNow(resumeTick, everySecond)
    val colors = MaterialTheme.colorScheme
    val is24 = when (s.hourFormat) {
        HourFormat.System -> android.text.format.DateFormat.is24HourFormat(context)
        HourFormat.H12 -> false
        HourFormat.H24 -> true
    }
    val h24 = now.get(Calendar.HOUR_OF_DAY)
    val hourValue = if (is24) h24 else (h24 % 12).let { if (it == 0) 12 else it }
    val hour = if (is24 || s.leadingZero) "%02d".format(hourValue) else hourValue.toString()
    val minute = "%02d".format(now.get(Calendar.MINUTE))
    val second = "%02d".format(now.get(Calendar.SECOND)).takeIf { s.clockSeconds }
    val meridiem = if (!is24 && s.showAmPm) (if (h24 < 12) "AM" else "PM") else null
    val ampm = meridiem?.let { " $it" } ?: ""

    // The entrance: replayed each time home comes back, not on every recomposition; skipped with reduced motion.
    val intro = remember { Animatable(1f) }
    LaunchedEffect(resumeTick) {
        if (s.clockIntro && s.motionEntrance && resumeTick > 0 && motionLevel != MotionLevel.Reduced) { intro.snapTo(0f); intro.animateTo(1f, tween((900 / s.clockIntroSpeed.coerceIn(.5f, 2f)).toInt(), easing = LinearOutSlowInEasing)) }
    }
    // The separator's pulse: a soft fade rather than a hard blink.
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(s.clockBlink, now.get(Calendar.SECOND)) {
        if (s.clockBlink) { pulse.snapTo(1f); pulse.animateTo(.25f, tween(500, delayMillis = 350)); pulse.animateTo(1f, tween(150)) } else pulse.snapTo(1f)
    }
    val blink = remember { { pulse.value } }
    val introAt = remember { { intro.value } }

    val lightInk = ink.luminance() > .5f
    fun readable(c: Color) = if (lightInk) lerp(c, Color.White, .5f) else lerp(c, Color.Black, .25f)
    val seed = LocalWallpaperSeed.current
    // Follows the wallpaper's own colour, lifted until it reads against that wallpaper.
    // A black, white or grey wallpaper has no colour to follow: its grey reads as hue 0, and lifting that made the
    // clock pink or khaki. The clock then takes the wallpaper's own text colour.
    val fromWallpaper = seed?.let { argb ->
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        if (hsl[1] < .12f) ink
        else Color(ColorUtils.HSLToColor(floatArrayOf(hsl[0], hsl[1].coerceIn(.35f, .85f), if (lightInk) .8f else .3f)))
    } ?: readable(colors.primary)
    val face = when (s.clockTint) {
        ClockTint.Wallpaper -> fromWallpaper
        ClockTint.Ink -> ink
        ClockTint.Primary -> readable(colors.primary)
        ClockTint.Secondary -> readable(colors.secondary)
        ClockTint.Tertiary -> readable(colors.tertiary)
        ClockTint.Custom -> Color(s.clockColor)
    }
    // A colour of your own reaches every part of every style: accents, hands, cards (with digits that read on them).
    val custom = s.clockTint == ClockTint.Custom
    val own = Color(s.clockColor)
    val accent = if (custom) own else readable(colors.primary)
    val secondTone = if (custom) lerp(own, if (own.luminance() > .5f) Color.Black else Color.White, .4f) else readable(colors.tertiary)
    val cardBg = if (custom) own else colors.primaryContainer
    val cardInk = if (custom) (if (own.luminance() > .5f) Color(0xFF15161A) else Color.White) else colors.onPrimaryContainer
    val base = inkStyle(ink).copy(color = face)
    val display = MaterialTheme.typography.displayLarge
    fun weight(default: FontWeight) = s.clockWeight?.font() ?: default
    // Tabular figures: every digit the same width, so a change (or its animation) never shifts or rescales the face.
    // The clock's own typeface, when one is chosen, replaces each style's.
    val clockFamily = s.clockFont?.fontFamily()
    fun big(size: Int, w: FontWeight, family: FontFamily? = null) = base.merge(display).copy(
        fontSize = size.sp, lineHeight = (size * .98f).sp, fontWeight = weight(w), fontFamily = clockFamily ?: family ?: display.fontFamily, fontFeatureSettings = "tnum",
    )
    // The date, alarm and other lines: a colour of their own, or the home text's.
    val lines = s.dateColor?.let { Color(it) } ?: ink
    // An outline about as thick as a thin weight's stroke, at any screen density.
    val px = androidx.compose.ui.platform.LocalDensity.current.density
    fun outline(style: TextStyle, size: Int) = style.copy(drawStyle = Stroke(width = size * .035f * px), shadow = null)
    val condensed = remember { FontFamily(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.NORMAL)) }
    val motion = s.clockMotion
    val pattern = when (s.dateStyle) { DateStyle.Short -> "EEEMMMd"; DateStyle.Long -> "EEEEMMMMd"; DateStyle.Numeric -> "ddMMyyyy" }
    // The locale is read through the configuration, so changing the phone's language redraws the clock in it.
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val date = remember(now.get(Calendar.DAY_OF_YEAR), s.dateStyle, locale) {
        android.text.format.DateFormat.format(android.text.format.DateFormat.getBestDateTimePattern(locale, pattern), now).toString()
    }
    val alarm = remember(now.get(Calendar.MINUTE), s.showAlarm) { if (s.showAlarm) SystemActions.nextAlarm(context) else null }
    val editing = LocalHomeEditing.current
    val open = Modifier.clickable(remember { MutableInteractionSource() }, null, enabled = !editing) { SystemActions.openClock(context) }
    // Lines under the time fade in after it on the entrance.
    val after = Modifier.graphicsLayer { alpha = ease(intro.value * 1.6f - .5f) }
    val dateLine: @Composable () -> Unit = {
        if (s.showDate) Text(
            date, after.padding(vertical = 4.dp).clickable(remember { MutableInteractionSource() }, null, enabled = !editing) { SystemActions.openCalendar(context) },
            style = inkStyle(lines).merge(MaterialTheme.typography.titleMedium),
        )
    }
    // Faces that draw the time as one block get AM/PM as a small tag beside or under it.
    val tag: @Composable () -> Unit = {
        if (meridiem != null) Text(meridiem, after, style = base.merge(MaterialTheme.typography.titleLarge).copy(fontWeight = weight(FontWeight.Medium)))
    }
    val secondsTag: @Composable (TextStyle) -> Unit = { style ->
        if (second != null) {
            val size = style.fontSize * .34f
            // Their own line height: the big digits' would centre them high up in a line as tall as the hour.
            val small = style.copy(
                fontSize = size, lineHeight = size, color = style.color.copy(alpha = .7f),
                drawStyle = (style.drawStyle as? Stroke)?.let { Stroke(width = it.width * .45f) } ?: style.drawStyle,
            )
            // Lifted onto the digits' baseline: the big digits' descent below the line is deeper than the small ones'.
            val lift = with(androidx.compose.ui.platform.LocalDensity.current) { (style.fontSize * .14f).toDp() }
            Box(Modifier.padding(start = 4.dp, bottom = lift)) { Ticker(second, small, motion, offset = 6) }
        }
    }
    val beside: @Composable (@Composable () -> Unit) -> Unit = { time ->
        Row(verticalAlignment = Alignment.Bottom) {
            time()
            if (meridiem != null) Box(Modifier.padding(start = 8.dp, bottom = 10.dp)) { tag() }
        }
    }
    // A text separator that can pulse with the seconds.
    val colon: @Composable (TextStyle, String) -> Unit = { style, text -> Text(text, Modifier.graphicsLayer { alpha = blink() * ease(intro.value * 1.6f - .3f) }, style = style) }
    val dateFirst = s.dateAbove || s.clock == ClockStyle.Ios || s.clock == ClockStyle.OneUi

    CompositionLocalProvider(LocalClockIntro provides introAt) {
        Column(if (frame != null) Modifier.size(frame) else Modifier, horizontalAlignment = horizontal) {
            if (dateFirst) dateLine()
            TimeArea(frame, s.clockFit == com.zpic.launcher.data.ClockFit.Fill, if (s.clock == ClockStyle.Small) 2.2f else 6f, alignOf(s.clockAlignment()), onNatural) {
            Box(open) {
                when (s.clock) {
                    ClockStyle.Stacked -> Column(horizontalAlignment = horizontal) {
                        val b = big(104, FontWeight.Light)
                        val (hs, ms) = when (design) {
                            "Outline" -> outline(b, 104) to outline(b, 104).copy(color = face.copy(alpha = .78f))
                            "Bold hour" -> b.copy(fontWeight = FontWeight.Bold) to b.copy(fontWeight = FontWeight.Thin, color = face.copy(alpha = .85f))
                            else -> b to b.copy(color = face.copy(alpha = .78f))
                        }
                        Ticker(hour, hs, motion)
                        Row(verticalAlignment = Alignment.Bottom) { Ticker(minute, ms, motion, offset = 2); secondsTag(ms) }
                        tag()
                    }
                    ClockStyle.Inline -> Row(verticalAlignment = Alignment.Bottom) {
                        val b = big(72, FontWeight.Light)
                        Ticker(hour, b, motion)
                        when (design) {
                            "Dot" -> colon(b, "·")
                            "Compact" -> Spacer(Modifier.width(6.dp))
                            else -> colon(b, ":")
                        }
                        Ticker(minute, if (design == "Compact") b.copy(fontWeight = FontWeight.Thin) else b, motion, offset = 3)
                        secondsTag(b)
                        if (meridiem != null) Text(ampm, after, style = b.copy(fontSize = 28.sp))
                    }
                    ClockStyle.OneUi -> beside {
                        val b = big(84, if (design == "Light") FontWeight.Light else FontWeight.Thin)
                        if (design == "Two lines") Column { Ticker(hour, b, motion); Row(verticalAlignment = Alignment.Bottom) { Ticker(minute, b, motion, offset = 2); secondsTag(b) } }
                        else Row(verticalAlignment = Alignment.Bottom) { Ticker(hour, b, motion); colon(b, ":"); Ticker(minute, b, motion, offset = 3); secondsTag(b) }
                    }
                    ClockStyle.Ios -> beside {
                        val b = when (design) {
                            "Outline" -> outline(big(92, FontWeight.SemiBold), 92)
                            "Soft" -> big(92, FontWeight.Medium).copy(letterSpacing = 2.sp)
                            else -> big(92, FontWeight.SemiBold)
                        }
                        Row(verticalAlignment = Alignment.Bottom) { Ticker(hour, b, motion); colon(b, ":"); Ticker(minute, b, motion, offset = 3); secondsTag(b) }
                    }
                    ClockStyle.Dots -> beside {
                        val look = when (design) { "Blocks" -> PixelLook.Blocks; "Rings" -> PixelLook.Rings; else -> PixelLook.Dots }
                        // The round-dot faces have one colour beside the face's own: a signal red dot (or your own colour).
                        val dot = if (look == PixelLook.Dots) (if (custom) secondTone else SignalRed) else null
                        PixelTime(hour, minute, second, face, look, s.clockWeight.stroke(), motion, blink, stacked = design == "Stacked dots", accent = dot)
                    }
                    ClockStyle.Accent -> beside {
                        val strong = big(88, FontWeight.Medium); val light = big(88, FontWeight.Light)
                        val (hs, ms) = when (design) {
                            "Minute" -> light.copy(color = if (custom) own.copy(alpha = .7f) else face) to strong.copy(color = accent)
                            "Duo" -> strong.copy(color = accent) to strong.copy(color = secondTone)
                            else -> strong.copy(color = accent) to light.copy(color = if (custom) own.copy(alpha = .7f) else face)
                        }
                        Row(verticalAlignment = Alignment.Bottom) { Ticker(hour, hs, motion); Ticker(minute, ms, motion, offset = 2); secondsTag(ms) }
                    }
                    // A regular-weight base, so the chosen weight can still change it; bold is the style's default.
                    ClockStyle.Hyper -> beside {
                        val b = big(110, FontWeight.Bold, condensed)
                        when (design) {
                            "Stacked" -> Column {
                                Ticker(hour, b.copy(lineHeight = 96.sp), motion)
                                Row(verticalAlignment = Alignment.Bottom) { Ticker(minute, b.copy(lineHeight = 96.sp, color = face.copy(alpha = .8f)), motion, offset = 2); secondsTag(b) }
                            }
                            "Outline" -> Row(verticalAlignment = Alignment.Bottom) { Ticker("$hour$minute", outline(b, 110), motion); secondsTag(b) }
                            else -> Row(verticalAlignment = Alignment.Bottom) { Ticker("$hour$minute", b, motion); secondsTag(b) }
                        }
                    }
                    ClockStyle.Cards -> if (design == "Flip cards") beside {
                        // A split-flap board: each digit on its own card with a seam across it, and the card itself flips.
                        val flip = if (motion == ClockMotion.Still) ClockMotion.Still else ClockMotion.Flip
                        val b = big(60, FontWeight.Medium).copy(color = cardInk, shadow = null)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOfNotNull(hour, minute, second).forEachIndexed { i, part ->
                                val style = if (i == 2) b.copy(fontSize = 30.sp, lineHeight = 30.sp) else b
                                Box(Modifier.graphicsLayer {
                                    val t = ease((intro.value * 1.5f - i * .15f) / .6f)
                                    alpha = t; scaleX = .85f + .15f * t; scaleY = .85f + .15f * t
                                }) {
                                    Ticker(part, flip, offset = i * 2) { ch ->
                                        Box(
                                            Modifier.padding(horizontal = 2.dp).clip(RoundedCornerShape(if (i == 2) 6.dp else 10.dp)).background(cardBg)
                                                .padding(horizontal = if (i == 2) 5.dp else 9.dp, vertical = if (i == 2) 3.dp else 6.dp),
                                            Alignment.Center,
                                        ) {
                                            Text(ch.toString(), style = style)
                                            Box(Modifier.matchParentSize()) { Box(Modifier.align(Alignment.Center).fillMaxWidth().height(1.5.dp).background(colors.surface.copy(alpha = .55f))) }
                                        }
                                    }
                                }
                            }
                        }
                    } else beside {
                        val shape = when (design) { "Pill" -> RoundedCornerShape(50); else -> RoundedCornerShape(28.dp) }
                        val cardMotion = motion
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            val b = big(64, FontWeight.Medium).copy(color = cardInk, shadow = null)
                            listOfNotNull(hour, minute, second).forEachIndexed { i, part ->
                                Box(
                                    Modifier.graphicsLayer {
                                        val t = ease((intro.value * 1.5f - i * .15f) / .6f)
                                        alpha = t; scaleX = .85f + .15f * t; scaleY = .85f + .15f * t
                                    }.clip(shape).background(cardBg).padding(horizontal = 18.dp, vertical = 10.dp),
                                    Alignment.Center,
                                ) {
                                    Ticker(part, if (i == 2) b.copy(fontSize = 34.sp, lineHeight = 34.sp) else b, cardMotion, offset = i * 2)
                                }
                            }
                        }
                    }
                    ClockStyle.Analog -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AnalogFace(now, 190.dp, face, accent, s.clockWeight.stroke(), design, s.clockSeconds)
                        tag()
                    }
                    ClockStyle.Words -> Column(horizontalAlignment = horizontal) {
                        words(h24, now.get(Calendar.MINUTE), spoken = design == "Sentence").forEachIndexed { i, w ->
                            val text = if (design == "UPPERCASE") w.uppercase() else w
                            AnimatedContent(text, transitionSpec = { (fadeIn(tween(500)) + slideInVertically(tween(500)) { it / 3 }) togetherWith fadeOut(tween(250)) }, label = "word$i") { t ->
                                Text(
                                    t, Modifier.graphicsLayer { val e = ease((intro.value * 1.5f - i * .25f) / .6f); alpha = e; translationX = (1f - e) * -24.dp.toPx() },
                                    style = big(44, if (i == 0) FontWeight.Medium else FontWeight.Light).copy(color = if (i == 0) face else face.copy(alpha = .75f)),
                                )
                            }
                        }
                        tag()
                    }
                    ClockStyle.Small -> {
                        val b = base.merge(MaterialTheme.typography.headlineMedium).copy(fontSize = 28.sp, fontWeight = weight(FontWeight.Normal), fontFeatureSettings = "tnum").let { st -> clockFamily?.let { st.copy(fontFamily = it) } ?: st }
                        val frame = when (design) {
                            "Pill" -> Modifier.clip(RoundedCornerShape(50)).background(colors.surfaceContainerHigh.copy(alpha = .8f)).padding(horizontal = 16.dp, vertical = 6.dp)
                            "Outline" -> Modifier.border(1.5.dp, face.copy(alpha = .7f), RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 6.dp)
                            else -> Modifier
                        }
                        val style = if (design == "Pill") b.copy(color = if (custom) own else colors.onSurface, shadow = null) else b
                        Row(frame, verticalAlignment = Alignment.Bottom) {
                            Ticker(hour, style, motion); colon(style, ":"); Ticker(minute, style, motion, offset = 3); secondsTag(style)
                            if (meridiem != null) Text(ampm, style = style)
                        }
                    }
                    // A seven-segment display, drawn segment by segment.
                    ClockStyle.Segment -> beside {
                        SegmentTime(hour, minute, face, 96.dp, if (design == "Italic") .12f else 0f, design == "Ghost", s.clockWeight.stroke(), motion, blink)
                    }
                    // Minutes and hours as progress around a dial, the time in its middle.
                    ClockStyle.Rings -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val minuteOf60 = (now.get(Calendar.MINUTE) + now.get(Calendar.SECOND) / 60f) / 60f
                        val hourOf12 = ((h24 % 12) + now.get(Calendar.MINUTE) / 60f) / 12f
                        RingDial(minuteOf60, hourOf12, 200.dp, face, accent, design, s.clockWeight.stroke()) {
                            if (design == "Arc") Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Ticker(hour, big(76, FontWeight.Medium), motion)
                                Ticker(minute, big(28, FontWeight.Normal).copy(color = face.copy(alpha = .7f)), motion, offset = 2)
                            } else Row(verticalAlignment = Alignment.Bottom) {
                                val b = big(46, FontWeight.Medium)
                                Ticker(hour, b, motion); colon(b, ":"); Ticker(minute, b, motion, offset = 3)
                            }
                        }
                        tag()
                    }
                    // A magazine's cover line: a large serif hour, the minutes small beside it over the weekday.
                    ClockStyle.Editorial -> Row(verticalAlignment = Alignment.CenterVertically) {
                        val serif = FontFamily.Serif
                        val hourStyle = when (design) {
                            "Italic" -> big(132, FontWeight.Light, serif).copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                            "Mixed" -> big(132, FontWeight.Bold, serif)
                            else -> big(132, FontWeight.Normal, serif)
                        }
                        val minuteStyle = if (design == "Mixed") big(52, FontWeight.Thin) else big(52, FontWeight.Light, serif).copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                        Ticker(hour, hourStyle.copy(lineHeight = 132.sp), motion)
                        Column(Modifier.padding(start = 10.dp)) {
                            Row(verticalAlignment = Alignment.Bottom) { Ticker(minute, minuteStyle.copy(color = face.copy(alpha = .85f)), motion, offset = 2); secondsTag(minuteStyle) }
                            val weekday = remember(now.get(Calendar.DAY_OF_YEAR), locale) { java.text.SimpleDateFormat("EEEE", locale).format(now.time).uppercase(locale) }
                            Text(weekday, after, style = big(13, FontWeight.Medium).copy(letterSpacing = 3.sp, color = face.copy(alpha = .7f), lineHeight = 16.sp))
                            if (meridiem != null) Text(meridiem, after, style = big(13, FontWeight.Medium).copy(letterSpacing = 3.sp, color = face.copy(alpha = .7f), lineHeight = 16.sp))
                        }
                    }
                    // One digit a line, condensed: for a narrow strip down the side of home.
                    ClockStyle.Column -> Column(horizontalAlignment = horizontal) {
                        val b = big(84, if (design == "Thin") FontWeight.Thin else FontWeight.Medium, condensed).copy(lineHeight = 78.sp)
                        val ms = if (design == "Two-tone") b.copy(color = accent) else b.copy(color = face.copy(alpha = .78f))
                        hour.forEachIndexed { i, ch -> Ticker(ch.toString(), b, motion, offset = i) }
                        minute.forEachIndexed { i, ch -> Ticker(ch.toString(), ms, motion, offset = 2 + i) }
                        tag()
                    }
                    ClockStyle.Hidden -> Unit
                }
            }
            }
            if (!dateFirst) dateLine()
            if (s.calendarGlance) {
                val event by produceState<String?>(null, now.get(Calendar.MINUTE)) { value = withContext(Dispatchers.IO) { nextEvent(context) } }
                event?.let { Text(it, after, style = inkStyle(lines).merge(MaterialTheme.typography.bodyMedium).copy(color = lines.copy(alpha = .78f)), maxLines = 1) }
            }
            if (s.showBattery) {
                val level = remember(now.get(Calendar.MINUTE)) { context.getSystemService(android.os.BatteryManager::class.java).getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) }
                Text("Battery $level%", after, style = inkStyle(lines).merge(MaterialTheme.typography.bodyMedium).copy(color = lines.copy(alpha = .78f)))
            }
            // In the clock's own hour format: Java's short time pattern ignores the phone's 24-hour setting.
            if (alarm != null) Text(
                "Alarm " + android.text.format.DateFormat.format(android.text.format.DateFormat.getBestDateTimePattern(locale, if (is24) "Hm" else "hm"), Date(alarm)),
                after, style = inkStyle(lines).merge(MaterialTheme.typography.bodyMedium).copy(color = lines.copy(alpha = .78f)),
            )
        }
    }
}

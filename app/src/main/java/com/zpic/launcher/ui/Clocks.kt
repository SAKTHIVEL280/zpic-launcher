package com.zpic.launcher.ui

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
import kotlin.math.sin

/** While arranging the home screen, tapping must never open anything. */
val LocalHomeEditing = androidx.compose.runtime.compositionLocalOf { false }

/** How far the clock's entrance has got, 0 to 1. Read only in draw and layer blocks, so it never recomposes. */
private val LocalClockIntro = staticCompositionLocalOf<() -> Float> { { 1f } }

// ---------------------------------------------------------------- Designs

/** The designs each clock style comes in. The first is its default. */
val clockDesigns: Map<ClockStyle, List<String>> = mapOf(
    ClockStyle.Stacked to listOf("Classic", "Outline", "Bold hour"),
    ClockStyle.Inline to listOf("Colon", "Dot", "Compact"),
    ClockStyle.OneUi to listOf("Slim", "Light", "Two lines"),
    ClockStyle.Ios to listOf("Bold", "Outline", "Soft"),
    ClockStyle.Dots to listOf("Pixel blocks", "Dot matrix", "Hollow dots"),
    ClockStyle.Accent to listOf("Hour", "Minute", "Duo"),
    ClockStyle.Hyper to listOf("Condensed", "Stacked", "Outline"),
    ClockStyle.Cards to listOf("Rounded", "Pill", "Flip cards"),
    ClockStyle.Analog to listOf("Minimal", "Numbers", "Ticks"),
    ClockStyle.Words to listOf("lowercase", "UPPERCASE", "Sentence"),
    ClockStyle.Small to listOf("Plain", "Pill", "Outline"),
)

/** The design chosen for [style], or its default. */
fun Settings.clockDesign(style: ClockStyle = clock): String {
    val designs = clockDesigns[style].orEmpty()
    return clockVariants[style.name]?.takeIf { it in designs } ?: designs.firstOrNull().orEmpty()
}

// ---------------------------------------------------------------- Time

/** The time, refreshed on the minute, or on the second when something on the face needs it. */
@Composable
private fun rememberNow(resumeTick: Int, everySecond: Boolean): Calendar {
    val now by produceState(Calendar.getInstance(), resumeTick, everySecond) {
        while (true) {
            val c = Calendar.getInstance()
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

/** The dot-matrix face's digits: a 5 × 7 grid, the zero slashed. */
private val dotDigits = mapOf(
    '0' to "01110 10001 10011 10101 11001 10001 01110", '1' to "00100 01100 00100 00100 00100 00100 01110",
    '2' to "01110 10001 00001 00110 01000 10000 11111", '3' to "11111 00010 00100 00010 00001 10001 01110",
    '4' to "00010 00110 01010 10010 11111 00010 00010", '5' to "11111 10000 11110 00001 00001 10001 01110",
    '6' to "00110 01000 10000 11110 10001 10001 01110", '7' to "11111 00001 00010 00100 01000 01000 01000",
    '8' to "01110 10001 10001 01110 10001 10001 01110", '9' to "01110 10001 10001 01111 00001 00010 01100",
)

/**
 * The pixel-block face's digits, after Nothing's lock screen clock: solid strokes one block wide on a 5 × 7 grid,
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
 * One digit drawn from cells. When it changes, cells leaving shrink and cells arriving grow in a diagonal wave
 * (Pixels), or cross-fade (anything else); the entrance builds every cell up in a wave across the face.
 */
@Composable
private fun PixelDigit(ch: Char, cell: Dp, ink: Color, look: PixelLook, weight: Float, motion: ClockMotion, index: Int) {
    val glyph = remember(ch, look) { glyphOf(ch, look) }
    var from by remember { mutableStateOf(glyph) }
    var to by remember { mutableStateOf(glyph) }
    val change = remember { Animatable(1f) }
    LaunchedEffect(glyph) {
        if (glyph == to) return@LaunchedEffect
        from = to; to = glyph
        if (motion == ClockMotion.Still) change.snapTo(1f)
        else { change.snapTo(0f); change.animateTo(1f, tween(if (motion == ClockMotion.Pixels) 700 else 380, easing = LinearOutSlowInEasing)) }
    }
    val intro = LocalClockIntro.current
    Canvas(Modifier.size(cell * 5, cell * 7)) {
        val step = cell.toPx()
        val p = change.value
        val ip = intro()
        val radius = step * .34f
        for (y in 0 until 7) for (x in 0 until 5) {
            val was = from.on(x, y); val now = to.on(x, y)
            // Each cell's moment: a wave from the top left, for both changes and the entrance.
            val local = ((p - (x + y) / 10f * .45f) / .55f).coerceIn(0f, 1f)
            val enter = ease((ip * 1.6f - (index * 5 + x + y) / 26f) / .5f)
            var scale = 1f; var alpha = 1f
            when {
                was && now -> Unit
                now -> if (motion == ClockMotion.Pixels) scale = ease(local) else alpha = ease(local)
                was -> if (motion == ClockMotion.Pixels) scale = 1f - ease(local) else alpha = 1f - ease(local)
                else -> { scale = 0f }
            }
            scale *= enter
            val cx = (x + .5f) * step; val cy = (y + .5f) * step
            if (scale <= .01f || alpha <= .01f) {
                // Unlit dots stay faintly visible on dot faces, as on a real matrix display.
                if (look != PixelLook.Blocks) drawCircle(ink.copy(alpha = ink.alpha * .1f * enter), step * .16f, Offset(cx, cy))
                continue
            }
            val c = ink.copy(alpha = ink.alpha * alpha)
            when (look) {
                PixelLook.Dots -> drawCircle(c, step * .42f * weight * scale, Offset(cx, cy))
                PixelLook.Rings -> drawCircle(c, step * .36f * scale, Offset(cx, cy), style = Stroke(step * .13f * weight))
                PixelLook.Blocks -> {
                    if (scale >= .999f) {
                        // Whole blocks run into their neighbours; a corner is cut only where nothing touches it, so the
                        // steps of a diagonal (the 2, the 7) join into one staircase instead of separate squares.
                        val g = to
                        fun cut(dx: Int, dy: Int) = if (!g.on(x + dx, y) && !g.on(x, y + dy) && !g.on(x + dx, y + dy)) CornerRadius(radius) else CornerRadius.Zero
                        val path = Path().apply {
                            addRoundRect(RoundRect(x * step, y * step, (x + 1) * step + .6f, (y + 1) * step + .6f, cut(-1, -1), cut(1, -1), cut(1, 1), cut(-1, 1)))
                        }
                        drawPath(path, c)
                    } else {
                        val half = step * scale / 2
                        drawRoundRect(c, Offset(cx - half, cy - half), Size(half * 2, half * 2), CornerRadius(radius * scale))
                    }
                }
            }
        }
    }
}

/** The separator for the pixel faces: two cells in the middle rows, pulsing with the seconds if asked. */
@Composable
private fun PixelColon(cell: Dp, ink: Color, look: PixelLook, blink: () -> Float) {
    val intro = LocalClockIntro.current
    Canvas(Modifier.size(cell * 2, cell * 7)) {
        val step = cell.toPx()
        val a = blink() * ease(intro() * 1.6f - .3f)
        if (a <= .01f) return@Canvas
        val c = ink.copy(alpha = ink.alpha * a)
        for (row in listOf(2, 4)) {
            val cx = step; val cy = (row + .5f) * step
            when (look) {
                PixelLook.Blocks -> drawRoundRect(c, Offset(cx - step / 2, cy - step / 2), Size(step, step), CornerRadius(step * .34f))
                PixelLook.Dots -> drawCircle(c, step * .42f, Offset(cx, cy))
                PixelLook.Rings -> drawCircle(c, step * .36f, Offset(cx, cy), style = Stroke(step * .13f))
            }
        }
    }
}

@Composable
private fun PixelTime(hour: String, minute: String, seconds: String?, ink: Color, look: PixelLook, weight: Float, motion: ClockMotion, blink: () -> Float) {
    val cell = 9.dp
    Row(verticalAlignment = Alignment.Bottom) {
        hour.forEachIndexed { i, ch -> key(i) { PixelDigit(ch, cell, ink, look, weight, motion, i); Spacer(Modifier.width(cell)) } }
        PixelColon(cell, ink, look, blink)
        Spacer(Modifier.width(cell))
        minute.forEachIndexed { i, ch -> key(10 + i) { PixelDigit(ch, cell, ink, look, weight, motion, hour.length + i + 1); if (i < minute.lastIndex) Spacer(Modifier.width(cell)) } }
        if (seconds != null) {
            Spacer(Modifier.width(cell * 1.5f))
            seconds.forEachIndexed { i, ch -> key(20 + i) { PixelDigit(ch, cell * .5f, ink.copy(alpha = ink.alpha * .72f), look, weight, motion, 6 + i); Spacer(Modifier.width(cell * .5f)) } }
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
                        else -> AnimatedContent(
                            ch,
                            transitionSpec = {
                                if (effective == ClockMotion.Roll)
                                    (slideInVertically(m.spatial()) { it / 2 } + fadeIn(m.effects()) + scaleIn(m.spatial(), .8f)) togetherWith
                                        (slideOutVertically(m.spatial()) { -it / 2 } + fadeOut(m.effects()) + scaleOut(m.effects(), .8f))
                                else (fadeIn(tween(420)) + scaleIn(tween(420), .9f)) togetherWith (fadeOut(tween(260)) + scaleOut(tween(260), 1.08f))
                            },
                            label = "digit$i",
                        ) { cell(it) }
                    }
                }
            }
        }
    }
}

/** A digit that flips over like a split-flap card: the old face turns away, the new one swings in and settles. */
@Composable
private fun FlipCell(ch: Char, cell: @Composable (Char) -> Unit) {
    var shown by remember { mutableStateOf(ch) }
    val turn = remember { Animatable(0f) }
    LaunchedEffect(ch) {
        if (ch == shown) return@LaunchedEffect
        turn.animateTo(90f, tween(170, easing = FastOutLinearInEasing))
        shown = ch
        turn.snapTo(-90f)
        turn.animateTo(0f, spring(dampingRatio = .55f, stiffness = 520f))
    }
    Box(Modifier.graphicsLayer { rotationX = turn.value; cameraDistance = 14f * density }) { cell(shown) }
}

@Composable
private fun Ticker(text: String, style: TextStyle, motion: ClockMotion, offset: Int = 0) = Ticker(text, motion, offset) { Text(it.toString(), style = style) }

// ---------------------------------------------------------------- Analog

@Composable
private fun AnalogFace(now: Calendar, size: Dp, ink: Color, accent: Color, weight: Float, design: String, seconds: Boolean) {
    val motion = LocalMotion.current
    val intro = LocalClockIntro.current
    val measurer = rememberTextMeasurer()
    // Absolute minutes, so the hand never spins backwards at the top of the hour.
    val minutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
    val hand by animateFloatAsState(minutes.toFloat(), motion.spatial(), label = "hand")
    // The second hand sweeps smoothly, frame by frame, only while seconds are shown.
    val sweep = remember { mutableFloatStateOf(0f) }
    // At most 30 times a second: smooth to the eye, half the redraws of running at the display's rate all day.
    if (seconds) LaunchedEffect(Unit) {
        var last = 0L
        while (true) withFrameMillis { t ->
            if (t - last >= 33L) { last = t; sweep.floatValue = (System.currentTimeMillis() % 60_000L) / 1000f }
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
        drawLine(ink, c, at(hand / 2f * t, r * .5f), r * .075f * weight, StrokeCap.Round)
        drawLine(accent, c, at(hand * 6f * t, r * .76f), r * .045f * weight, StrokeCap.Round)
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

// ---------------------------------------------------------------- The face

@Composable
fun ClockFace(s: Settings, ink: Color, resumeTick: Int, horizontal: Alignment.Horizontal) {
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
        if (s.clockIntro && resumeTick > 0 && motionLevel != MotionLevel.Reduced) { intro.snapTo(0f); intro.animateTo(1f, tween(900, easing = LinearOutSlowInEasing)) }
    }
    // The separator's pulse: a soft fade rather than a hard blink.
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(s.clockBlink, now.get(Calendar.SECOND)) {
        if (s.clockBlink) { pulse.snapTo(1f); pulse.animateTo(.25f, tween(500, delayMillis = 350)); pulse.animateTo(1f, tween(150)) } else pulse.snapTo(1f)
    }
    val blink = remember { { pulse.value } }
    val introAt = remember { { intro.value } }

    fun readable(c: Color) = if (ink == Color.White) lerp(c, Color.White, .5f) else lerp(c, Color.Black, .25f)
    val seed = LocalWallpaperSeed.current
    // Follows the wallpaper's own colour, lifted until it reads against that wallpaper.
    val fromWallpaper = seed?.let { argb ->
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        Color(ColorUtils.HSLToColor(floatArrayOf(hsl[0], hsl[1].coerceIn(.35f, .85f), if (ink == Color.White) .8f else .3f)))
    } ?: readable(colors.primary)
    val face = when (s.clockTint) {
        ClockTint.Wallpaper -> fromWallpaper
        ClockTint.Ink -> ink
        ClockTint.Primary -> readable(colors.primary)
        ClockTint.Secondary -> readable(colors.secondary)
        ClockTint.Tertiary -> readable(colors.tertiary)
    }
    val accent = readable(colors.primary)
    val base = inkStyle(ink).copy(color = face)
    val display = MaterialTheme.typography.displayLarge
    fun weight(default: FontWeight) = s.clockWeight?.font() ?: default
    fun big(size: Int, w: FontWeight, family: FontFamily? = null) = base.merge(display).copy(
        fontSize = size.sp, lineHeight = (size * .98f).sp, fontWeight = weight(w), fontFamily = family ?: display.fontFamily,
    )
    // An outline about as thick as a thin weight's stroke, at any screen density.
    val px = androidx.compose.ui.platform.LocalDensity.current.density
    fun outline(style: TextStyle, size: Int) = style.copy(drawStyle = Stroke(width = size * .035f * px), shadow = null)
    val condensed = FontFamily(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.NORMAL))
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
            style = inkStyle(ink).merge(MaterialTheme.typography.titleMedium),
        )
    }
    // Faces that draw the time as one block get AM/PM as a small tag beside or under it.
    val tag: @Composable () -> Unit = {
        if (meridiem != null) Text(meridiem, after, style = base.merge(MaterialTheme.typography.titleLarge).copy(fontWeight = weight(FontWeight.Medium)))
    }
    val secondsTag: @Composable (TextStyle) -> Unit = { style ->
        if (second != null) Ticker(second, style.copy(fontSize = style.fontSize * .34f, color = style.color.copy(alpha = .7f)), motion, offset = 6)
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
        Column(horizontalAlignment = horizontal) {
            if (dateFirst) dateLine()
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
                        if (design == "Two lines") Column { Ticker(hour, b, motion); Ticker(minute, b, motion, offset = 2) }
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
                        val look = when (design) { "Dot matrix" -> PixelLook.Dots; "Hollow dots" -> PixelLook.Rings; else -> PixelLook.Blocks }
                        PixelTime(hour, minute, second, face, look, s.clockWeight.stroke(), motion, blink)
                    }
                    ClockStyle.Accent -> beside {
                        val strong = big(88, FontWeight.Medium); val light = big(88, FontWeight.Light)
                        val (hs, ms) = when (design) {
                            "Minute" -> light to strong.copy(color = accent)
                            "Duo" -> strong.copy(color = readable(colors.primary)) to strong.copy(color = readable(colors.tertiary))
                            else -> strong.copy(color = accent) to light
                        }
                        Row(verticalAlignment = Alignment.Bottom) { Ticker(hour, hs, motion); Ticker(minute, ms, motion, offset = 2); secondsTag(ms) }
                    }
                    // A regular-weight base, so the chosen weight can still change it; bold is the style's default.
                    ClockStyle.Hyper -> beside {
                        val b = big(110, FontWeight.Bold, condensed)
                        when (design) {
                            "Stacked" -> Column { Ticker(hour, b.copy(lineHeight = 96.sp), motion); Ticker(minute, b.copy(lineHeight = 96.sp, color = face.copy(alpha = .8f)), motion, offset = 2) }
                            "Outline" -> Row(verticalAlignment = Alignment.Bottom) { Ticker("$hour$minute", outline(b, 110), motion); secondsTag(b) }
                            else -> Row(verticalAlignment = Alignment.Bottom) { Ticker("$hour$minute", b, motion); secondsTag(b) }
                        }
                    }
                    ClockStyle.Cards -> beside {
                        val shape = when (design) { "Pill" -> RoundedCornerShape(50); "Flip cards" -> RoundedCornerShape(12.dp); else -> RoundedCornerShape(28.dp) }
                        val cardMotion = if (design == "Flip cards" && motion == ClockMotion.Roll) ClockMotion.Flip else motion
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            val b = big(64, FontWeight.Medium).copy(color = colors.onPrimaryContainer, shadow = null)
                            listOfNotNull(hour, minute, second).forEachIndexed { i, part ->
                                Box(
                                    Modifier.graphicsLayer {
                                        val t = ease((intro.value * 1.5f - i * .15f) / .6f)
                                        alpha = t; scaleX = .85f + .15f * t; scaleY = .85f + .15f * t
                                    }.clip(shape).background(colors.primaryContainer).padding(horizontal = 18.dp, vertical = 10.dp),
                                    Alignment.Center,
                                ) {
                                    Ticker(part, if (i == 2) b.copy(fontSize = 34.sp) else b, cardMotion, offset = i * 2)
                                    // A split-flap card's seam, across the middle.
                                    if (design == "Flip cards") Box(Modifier.matchParentSize().padding(vertical = 0.dp)) {
                                        Box(Modifier.align(Alignment.Center).size(200.dp, 1.5.dp).background(colors.primaryContainer.copy(alpha = .9f)))
                                    }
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
                        val b = base.merge(MaterialTheme.typography.headlineMedium).copy(fontSize = 28.sp, fontWeight = weight(FontWeight.Normal))
                        val frame = when (design) {
                            "Pill" -> Modifier.clip(RoundedCornerShape(50)).background(colors.surfaceContainerHigh.copy(alpha = .8f)).padding(horizontal = 16.dp, vertical = 6.dp)
                            "Outline" -> Modifier.border(1.5.dp, face.copy(alpha = .7f), RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 6.dp)
                            else -> Modifier
                        }
                        val style = if (design == "Pill") b.copy(color = colors.onSurface, shadow = null) else b
                        Row(frame, verticalAlignment = Alignment.Bottom) {
                            Ticker(hour, style, motion); colon(style, ":"); Ticker(minute, style, motion, offset = 3); secondsTag(style)
                            if (meridiem != null) Text(ampm, style = style)
                        }
                    }
                    ClockStyle.Hidden -> Unit
                }
            }
            if (!dateFirst) dateLine()
            if (s.calendarGlance) {
                val event by produceState<String?>(null, now.get(Calendar.MINUTE)) { value = withContext(Dispatchers.IO) { nextEvent(context) } }
                event?.let { Text(it, after, style = inkStyle(ink).merge(MaterialTheme.typography.bodyMedium).copy(color = ink.copy(alpha = .78f)), maxLines = 1) }
            }
            if (s.showBattery) {
                val level = remember(now.get(Calendar.MINUTE)) { context.getSystemService(android.os.BatteryManager::class.java).getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) }
                Text("Battery $level%", after, style = inkStyle(ink).merge(MaterialTheme.typography.bodyMedium).copy(color = ink.copy(alpha = .78f)))
            }
            // In the clock's own hour format: Java's short time pattern ignores the phone's 24-hour setting.
            if (alarm != null) Text(
                "Alarm " + android.text.format.DateFormat.format(android.text.format.DateFormat.getBestDateTimePattern(locale, if (is24) "Hm" else "hm"), Date(alarm)),
                after, style = inkStyle(ink).merge(MaterialTheme.typography.bodyMedium).copy(color = ink.copy(alpha = .78f)),
            )
        }
    }
}

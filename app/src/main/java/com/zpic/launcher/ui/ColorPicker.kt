package com.zpic.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.zpic.launcher.ZpicApp

/** Colours to start from, seven to a row: neutrals, a spread around the wheel, then soft tints. */
private val swatches = listOf(
    0xFFFFFFFF, 0xFFF5F0E8, 0xFFE0E0E0, 0xFF9E9E9E, 0xFF5F6368, 0xFF2B2D31, 0xFF000000,
    0xFFEF5350, 0xFFFF7043, 0xFFFFA726, 0xFFFFCA28, 0xFFD4E157, 0xFF66BB6A, 0xFF26A69A,
    0xFF26C6DA, 0xFF42A5F5, 0xFF5C6BC0, 0xFF7E57C2, 0xFFAB47BC, 0xFFEC407A, 0xFF8D6E63,
    0xFFFFCDD2, 0xFFFFE0B2, 0xFFFFF9C4, 0xFFC8E6C9, 0xFFB3E5FC, 0xFFD1C4E9, 0xFFF8BBD0,
).map { it.toInt() }

/** "#RRGGBB", or "#AARRGGBB" when it isn't fully opaque. */
fun hexOf(argb: Int): String {
    val a = argb ushr 24
    return if (a == 0xFF) "#%06X".format(argb and 0xFFFFFF) else "#%08X".format(argb)
}

/** A colour typed as hex, with or without # and alpha; null if it isn't one. */
fun parseHex(text: String): Int? {
    val t = text.trim().removePrefix("#")
    if (t.isEmpty() || t.any { it.digitToIntOrNull(16) == null }) return null
    return when (t.length) {
        3 -> (0xFF000000.toInt() or (t.map { it.digitToInt(16) * 17 }.let { (r, g, b) -> (r shl 16) or (g shl 8) or b }))
        6 -> (0xFF000000 or t.toLong(16)).toInt()
        8 -> t.toLong(16).toInt()
        else -> null
    }
}

/** How readable a colour is on a background: WCAG contrast, both taken as opaque. */
fun contrastOn(argb: Int, background: Int): Double = ColorUtils.calculateContrast(argb or (0xFF shl 24), background or (0xFF shl 24))

private fun opaque(argb: Int) = argb or (0xFF shl 24)

/**
 * Pick any colour: from your recent ones, the theme's and the wallpaper's, swatches, by hue, strength and
 * brightness, or typed as hex. Each change is shown at once through [live] (so whatever it colours updates behind
 * the sheet); backing out calls [onDismiss], where the caller puts the old colour back.
 * [autoLabel], when given, offers the automatic colour, which [onPick] gets as null. [inUse] is the colour showing
 * now when [current] is automatic, so the picker starts from what you see. [withAlpha] adds an opacity bar.
 */
@Composable
fun ColorPickerSheet(
    title: String, current: Int?, onDismiss: () -> Unit, autoLabel: String? = "Automatic", withAlpha: Boolean = false,
    inUse: Int? = null, live: ((Int) -> Unit)? = null, onPick: (Int?) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val app = LocalContext.current.applicationContext as ZpicApp
    val recent = app.settings.settings.collectAsState().value.recentColors
    val start = current ?: inUse ?: scheme.primary.toArgb()
    val hsl = remember { FloatArray(3).also { ColorUtils.colorToHSL(start, it) } }
    var hue by remember { mutableFloatStateOf(hsl[0]) }
    var sat by remember { mutableFloatStateOf(hsl[1]) }
    var light by remember { mutableFloatStateOf(hsl[2]) }
    var alpha by remember { mutableFloatStateOf(if (withAlpha) (start ushr 24) / 255f else 1f) }
    // Until something is touched, an automatic setting stays automatic: the swatches show no tick.
    var touched by remember { mutableStateOf(current != null) }
    fun now(): Int {
        val c = ColorUtils.setAlphaComponent(ColorUtils.HSLToColor(floatArrayOf(hue, sat, light)), (alpha * 255).toInt())
        return if (withAlpha) c else opaque(c)
    }
    val result = now()
    // What's being typed in the hex field; null shows the picked colour's own hex.
    var typed by remember { mutableStateOf<String?>(null) }
    val liveNow by rememberUpdatedState(live)
    fun changed() { touched = true; liveNow?.invoke(now()) }
    fun take(argb: Int) {
        val f = FloatArray(3).also { ColorUtils.colorToHSL(argb, it) }
        // A grey has no hue of its own: keep the hue bar where it was, so sliding strength back up isn't a surprise.
        if (f[1] > .01f) hue = f[0]
        sat = f[1]; light = f[2]
        if (withAlpha) alpha = (argb ushr 24) / 255f
        changed()
    }
    // At pure white or black, hue and strength show nothing: touching them brings the brightness to the middle.
    fun lifted() { if (light < .04f || light > .96f) light = .5f }
    // Backing out puts back exactly what was there before the live preview changed it.
    val before = remember { app.settings.settings.value }
    fun back() {
        if (live != null && touched) app.settings.update { before.copy(recentColors = it.recentColors) }
        onDismiss()
    }
    fun use(c: Int?) {
        if (c != null) app.settings.update { s -> s.copy(recentColors = (listOf(opaque(c)) + s.recentColors.filter { it != opaque(c) }).take(7)) }
        onPick(c)
    }
    ModalBottomSheet(::back, sheetState = rememberFullSheetState()) {
        Column(Modifier.navigationBarsPadding()) {
            // The title and both actions stay above everything else, so "Use" is never scrolled away.
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 1)
                TextButton(::back) { Text("Cancel") }
                Button({ use(result) }, enabled = touched) { Text("Use") }
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Preview(if (touched) result else start, withAlpha)
                if (autoLabel != null) {
                    val auto = current == null && !touched
                    val content: @Composable () -> Unit = {
                        Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                        Text(if (auto) "$autoLabel (in use)" else autoLabel)
                    }
                    if (auto) Button({ use(null) }, Modifier.fillMaxWidth()) { content() } else OutlinedButton({ use(null) }, Modifier.fillMaxWidth()) { content() }
                }
                val tick = if (touched) result else null
                val alphaOf = { c: Int -> if (withAlpha) ColorUtils.setAlphaComponent(c, (alpha * 255).toInt()) else c }
                if (recent.isNotEmpty()) {
                    Section("Recent")
                    SwatchGrid(recent, tick) { take(alphaOf(it)); typed = null }
                }
                Section("From your theme and wallpaper")
                val seed = LocalWallpaperSeed.current
                val ours = listOfNotNull(scheme.primary.toArgb(), scheme.secondary.toArgb(), scheme.tertiary.toArgb(), scheme.primaryContainer.toArgb(), scheme.tertiaryContainer.toArgb(), seed?.let(::opaque), scheme.surfaceContainerHigh.toArgb()).distinct().take(7)
                SwatchGrid(ours, tick) { take(alphaOf(it)); typed = null }
                Section("Colours")
                SwatchGrid(swatches, tick) { take(alphaOf(it)); typed = null }
                Section("Fine-tune")
                GradientBar("Hue", hue / 360f, Brush.horizontalGradient((0..6).map { Color(ColorUtils.HSLToColor(floatArrayOf(it * 60f, 1f, .5f))) })) { hue = it * 360f; lifted(); typed = null; changed() }
                val mid = light.coerceIn(.2f, .8f)
                GradientBar("Strength", sat, Brush.horizontalGradient(listOf(Color(ColorUtils.HSLToColor(floatArrayOf(hue, 0f, mid))), Color(ColorUtils.HSLToColor(floatArrayOf(hue, 1f, mid)))))) { sat = it; lifted(); typed = null; changed() }
                GradientBar("Brightness", light, Brush.horizontalGradient(listOf(Color.Black, Color(ColorUtils.HSLToColor(floatArrayOf(hue, sat, .5f))), Color.White))) { light = it; typed = null; changed() }
                if (withAlpha) GradientBar("Opacity", alpha, Brush.horizontalGradient(listOf(Color(opaque(result)).copy(alpha = 0f), Color(opaque(result))))) { alpha = it; typed = null; changed() }
                val hex = typed ?: hexOf(if (touched) result else start)
                OutlinedTextField(
                    hex, { t -> typed = t; parseHex(t)?.let { c -> take(if (withAlpha) c else opaque(c)) } },
                    Modifier.fillMaxWidth(), label = { Text("Hex") }, singleLine = true, isError = parseHex(hex) == null,
                    supportingText = { Text(if (parseHex(hex) == null) "Like #FF7043, or #80FF7043 with transparency" else "Type or paste any colour code") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                )
            }
        }
    }
}

@Composable
private fun Section(text: String) = Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)

/**
 * The colour on a light and a dark backdrop, as text (or as a fill, for backgrounds), each side saying whether it
 * reads well there: a colour can all but vanish on one of them.
 */
@Composable
private fun Preview(argb: Int, fill: Boolean) {
    val c = Color(argb)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))) {
        for (behind in listOf(0xFFF4F4F6.toInt(), 0xFF16171B.toInt())) {
            val back = Color(behind)
            val easy = contrastOn(argb, behind) >= 3.0
            Column(Modifier.weight(1f).background(back).padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (fill) {
                    Box(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(14.dp)).background(c).border(1.dp, Color.Gray.copy(alpha = .3f), RoundedCornerShape(14.dp)), Alignment.Center) {
                        Text("Aa", color = if (Color(opaque(argb)).luminance() > .5f) Color(0xFF1A1B20) else Color.White, fontWeight = FontWeight.Medium)
                    }
                } else Text("12:45", color = c, fontSize = 30.sp, fontWeight = FontWeight.Light)
                if (!fill) Text(if (easy) "Easy to read" else "Hard to read", fontSize = 11.sp, color = if (back.luminance() > .5f) Color(0xFF44474E) else Color(0xFFC4C6CF))
            }
        }
    }
}

/** Swatches seven to a row, every row alike, so the groups (neutrals, hues, tints) line up as rows. */
@Composable
private fun SwatchGrid(colours: List<Int>, picked: Int?, onTake: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        colours.chunked(7).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { c -> Box(Modifier.weight(1f), Alignment.Center) { Swatch(c, picked != null && opaque(c) == opaque(picked)) { onTake(c) } } }
                repeat(7 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Swatch(argb: Int, on: Boolean, onClick: () -> Unit) {
    val c = Color(argb)
    Box(
        Modifier.fillMaxWidth().heightIn(max = 44.dp).aspectRatio(1f).clip(CircleShape).background(c).border(1.dp, Color.Gray.copy(alpha = .35f), CircleShape).clickable(onClick = onClick)
            .semantics { contentDescription = hexOf(argb) },
        Alignment.Center,
    ) {
        if (on) Icon(Icons.Outlined.Check, "Chosen", Modifier.size(20.dp), tint = if (c.luminance() > .5f) Color.Black else Color.White)
    }
}

/** A bar painted with what each position gives; tap or drag along it, and the thumb lands under the finger. */
@Composable
private fun GradientBar(label: String, value: Float, brush: Brush, onChange: (Float) -> Unit) {
    val latest by rememberUpdatedState(onChange)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(
            Modifier.fillMaxWidth().height(32.dp).clip(CircleShape).background(brush).border(1.dp, Color.Gray.copy(alpha = .3f), CircleShape)
                // A slider to TalkBack, which can set it as well as read it.
                .semantics {
                    contentDescription = label
                    progressBarRangeInfo = androidx.compose.ui.semantics.ProgressBarRangeInfo(value, 0f..1f, 0)
                    setProgress { v -> latest(v.coerceIn(0f, 1f)); true }
                }
                // The thumb's centre runs from half its height in from each end, so a touch maps onto that same span.
                .pointerInput(Unit) { detectTapGestures { latest(((it.x - size.height / 2f) / (size.width - size.height).coerceAtLeast(1)).coerceIn(0f, 1f)) } }
                .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> change.consume(); latest(((change.position.x - size.height / 2f) / (size.width - size.height).coerceAtLeast(1)).coerceIn(0f, 1f)) } },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val x = (value.coerceIn(0f, 1f) * (size.width - size.height)) + size.height / 2
                drawCircle(Color.White, size.height * .42f, Offset(x, size.height / 2))
                drawCircle(Color.Black.copy(alpha = .35f), size.height * .42f, Offset(x, size.height / 2), style = Stroke(2.dp.toPx()))
            }
        }
    }
}

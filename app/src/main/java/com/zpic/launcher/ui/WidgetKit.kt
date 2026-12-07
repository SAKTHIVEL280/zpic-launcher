package com.zpic.launcher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.data.isZpicWidget

/*
 * What every one of Zpic's widgets shares: its colours, taken from the launcher's own theme (Material You, the
 * wallpaper or a palette, light or dark) rather than a fixed palette of Zpic's; its card; how it sizes its contents
 * for whatever space it's given; and how it moves.
 */

val HomeKind.isBuiltInWidget get() = isZpicWidget

/** A widget's background. Every one but Clear is drawn from the theme's colours. */
enum class WidgetLook(val label: String) {
    Tonal("Tonal"),
    Glass("Glass"), Solid("Solid"), Accent("Accent"), Vivid("Vivid"),
    /** A deep card rimmed in its accent, lit from within by a soft halo of the same colour. */
    Glow("Glow"),
    Clear("None"),
}

/** Which of the theme's three accent families a widget's highlights take. */
enum class WidgetAccent(val label: String) { Primary("Primary"), Secondary("Secondary"), Tertiary("Tertiary") }

fun HomeCell.opt(key: String): String? = opts[key]
fun HomeCell.withOpt(key: String, value: String?): HomeCell = copy(opts = if (value == null) opts - key else opts + (key to value))

/** The look chosen, or [default]. Two that were replaced, Zpic's fixed indigo and the drifting gradients, read as Tonal. */
fun HomeCell.lookOf(default: WidgetLook): WidgetLook = when (look) {
    // Fluid held water that sloshed about; widgets stay still now, so it's the same tonal card without it.
    "Zpic", "Liquid", "Fluid" -> WidgetLook.Tonal
    else -> WidgetLook.entries.firstOrNull { it.name == look } ?: default
}

/** The one-line player reads best straight on the wallpaper; everything else starts on Material You's tonal card. */
fun HomeCell.defaultLook(): WidgetLook = when {
    kind == HomeKind.Media && musicStyle() == MusicStyle.Minimal -> WidgetLook.Clear
    else -> WidgetLook.Tonal
}


fun HomeCell.currentLook() = lookOf(defaultLook())
fun HomeCell.accent(): WidgetAccent = WidgetAccent.entries.firstOrNull { it.name == opts["accent"] } ?: WidgetAccent.Primary
/** How strong the background is, 0 (none) to 1. */
fun HomeCell.bgAlpha(): Float = opts["alpha"]?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f
/** The widget's text size, against its design's. */
fun HomeCell.textScale(): Float = opts["scale"]?.toFloatOrNull()?.coerceIn(.75f, 1.4f) ?: 1f

/** A widget's own text and background colours, when it has them; read where each widget draws itself. */
data class WidgetPaint(val tint: Color? = null, val bg: Color? = null, val radius: Dp? = null)
internal val LocalWidgetPaint = staticCompositionLocalOf { WidgetPaint() }

/** Everything a widget is drawn in. */
@Immutable
data class WidgetColors(
    /** The card; transparent for no background. */
    val surface: Color,
    val content: Color,
    val muted: Color,
    /** Highlights: a ring's fill, the play button, today. */
    val accent: Color,
    val onAccent: Color,
    /** What a ring or bar runs along before it fills. */
    val track: Color,
    /** Small fills inside the card: buttons, chips, rows. */
    val soft: Color,
    val edge: Color,
    /** Warnings: a low battery, a timer that's done. */
    val alert: Color,
    val glass: Boolean = false,
    /** For the Glow look: the halo and rim's colour; null for none. */
    val glow: Color? = null,
)

private fun contrast(c: Color) = if (c.luminance() > .45f) Color(0xFF15161A) else Color.White

/** The widget's colours: its look in the theme's colours, then its own text and background colours over them. */
fun widgetColors(cell: HomeCell, ink: Color, scheme: ColorScheme, paint: WidgetPaint = WidgetPaint()): WidgetColors {
    val look = cell.currentLook()
    val (acc, onAcc, box, onBox) = when (cell.accent()) {
        WidgetAccent.Primary -> listOf(scheme.primary, scheme.onPrimary, scheme.primaryContainer, scheme.onPrimaryContainer)
        WidgetAccent.Secondary -> listOf(scheme.secondary, scheme.onSecondary, scheme.secondaryContainer, scheme.onSecondaryContainer)
        WidgetAccent.Tertiary -> listOf(scheme.tertiary, scheme.onTertiary, scheme.tertiaryContainer, scheme.onTertiaryContainer)
    }
    val dark = scheme.surface.luminance() < .5f
    var c = when (look) {
        WidgetLook.Tonal -> {
            val surface = tonalSurface(scheme, box)
            WidgetColors(surface, scheme.onSurface, scheme.onSurfaceVariant, acc, onAcc, acc.copy(alpha = .18f), lerp(surface, box, .7f), scheme.onSurface.copy(alpha = .06f), scheme.error)
        }
        // Frosted in the theme's own surface: dark glass in the dark theme, light glass in the light one.
        // Light glass is a brighter frost: at the dark glass's strength it read as a muddy grey over dark wallpapers.
        WidgetLook.Glass -> WidgetColors(
            if (dark) scheme.surfaceContainer.copy(alpha = .62f) else scheme.surfaceBright.copy(alpha = .78f), scheme.onSurface, scheme.onSurfaceVariant, acc, onAcc, scheme.onSurface.copy(alpha = .14f),
            scheme.onSurface.copy(alpha = .08f), scheme.onSurface.copy(alpha = .12f), scheme.error, glass = true,
        )
        WidgetLook.Solid -> WidgetColors(scheme.surfaceContainer, scheme.onSurface, scheme.onSurfaceVariant, acc, onAcc, scheme.onSurface.copy(alpha = .1f), scheme.surfaceContainerHighest, scheme.outlineVariant.copy(alpha = .4f), scheme.error)
        WidgetLook.Accent -> WidgetColors(box, onBox, onBox.copy(alpha = .72f), acc, onAcc, onBox.copy(alpha = .16f), onBox.copy(alpha = .09f), onBox.copy(alpha = .06f), scheme.error)
        // Deep, so the rim and halo carry the colour: the theme's darkest surface in the dark, its brightest in the light.
        WidgetLook.Glow -> {
            val surface = if (dark) lerp(scheme.surfaceContainerLowest, box, .12f) else lerp(scheme.surfaceBright, box, .1f)
            WidgetColors(surface, scheme.onSurface, scheme.onSurfaceVariant, acc, onAcc, acc.copy(alpha = .16f), acc.copy(alpha = .1f), Color.Transparent, scheme.error, glow = acc)
        }
        WidgetLook.Vivid -> WidgetColors(acc, onAcc, onAcc.copy(alpha = .74f), onAcc, acc, onAcc.copy(alpha = .24f), onAcc.copy(alpha = .14f), Color.Transparent, if (dark) scheme.errorContainer else scheme.onError)
        // Straight on the wallpaper, in the colour picked to read on it.
        WidgetLook.Clear -> WidgetColors(Color.Transparent, ink, ink.copy(alpha = .72f), ink, contrast(ink), ink.copy(alpha = .22f), ink.copy(alpha = .12f), Color.Transparent, scheme.error)
    }
    paint.bg?.let { b ->
        val t = contrast(b)
        c = c.copy(surface = b, content = t, muted = t.copy(alpha = .72f), track = t.copy(alpha = .18f), soft = t.copy(alpha = .1f), edge = t.copy(alpha = .08f), glass = false,
            accent = if (look == WidgetLook.Vivid || look == WidgetLook.Clear) t else c.accent, onAccent = if (look == WidgetLook.Vivid || look == WidgetLook.Clear) contrast(t) else c.onAccent)
    }
    paint.tint?.let { t -> c = c.copy(content = t, muted = t.copy(alpha = .72f)) }
    val a = cell.bgAlpha()
    if (a < 1f) c = c.copy(surface = c.surface.copy(alpha = c.surface.alpha * a), edge = c.edge.copy(alpha = c.edge.alpha * a), glow = c.glow?.let { it.copy(alpha = it.alpha * a) })
    return c
}

/**
 * Material You's tonal card: the theme's raised surface, tinted toward [box] (an accent container). Widgets in the
 * Tonal look and the notification shelf share it, so they read as one family on home.
 */
fun tonalSurface(scheme: ColorScheme, box: Color = scheme.primaryContainer): Color =
    lerp(scheme.surfaceContainerHigh, box, if (scheme.surface.luminance() < .5f) .28f else .42f)

/** The corners a widget card has at this size: generous, and never so round a small card turns into a blob. */
fun widgetRadius(w: Dp, h: Dp, paint: WidgetPaint): Dp = paint.radius ?: min(28.dp, min(w, h) * .3f)

fun Modifier.widgetSurface(c: WidgetColors, shape: Shape, fused: Boolean = false): Modifier =
    if (c.surface.alpha <= 0f) this
    // Glow: a halo of the accent around the card, and a rim brightest along the top as if lit from above. Fused to an
    // edge it keeps the halo off that edge's side by keeping it flat: the edge is one surface with the card.
    else if (c.glow != null) (if (!fused && c.surface.alpha > .95f) shadow(18.dp, shape, clip = false, ambientColor = c.glow, spotColor = c.glow) else this)
        .clip(shape).background(c.surface)
        .background(Brush.verticalGradient(0f to c.glow.copy(alpha = c.glow.alpha * .16f), .55f to Color.Transparent))
        .then(if (!fused) Modifier.border(1.2.dp, Brush.verticalGradient(0f to c.glow.copy(alpha = c.glow.alpha * .85f), 1f to c.glow.copy(alpha = c.glow.alpha * .25f)), shape) else Modifier)
    // Solid cards float a little off the wallpaper on a soft shadow tinted with their accent, like the floating cards
    // of Samsung's Fluid AI concept. Glass and faded cards stay flat: a shadow would show through them as a dark halo.
    // A card fused to the screen's edge has neither shadow nor outline: it's part of the edge, not a card on it.
    else (if (!fused && !c.glass && c.surface.alpha > .95f) shadow(8.dp, shape, clip = false, ambientColor = c.accent.copy(alpha = .3f), spotColor = Color.Black.copy(alpha = .3f)) else this)
        .clip(shape).background(c.surface)
        // Glass catches the light along its top.
        .then(if (c.glass) Modifier.background(Brush.verticalGradient(0f to Color.White.copy(alpha = .1f), .5f to Color.Transparent)) else Modifier)
        .then(if (!fused && c.edge.alpha > 0f) Modifier.border(1.dp, c.edge, shape) else Modifier)

/** Which screen edges this item is fused to (see [meltToEdges]): [FUSED_LEFT], [FUSED_RIGHT], both or neither. */
internal val LocalFusedSides = staticCompositionLocalOf { 0 }
internal const val FUSED_LEFT = 1
internal const val FUSED_RIGHT = 2

/** A card's shape, its outer corners squared on the sides fused to the screen's edges. */
internal fun fusedShape(radius: Dp, fused: Int, amount: Float = 1f): Shape = if (fused == 0 || amount <= 0f) RoundedCornerShape(radius)
else {
    // Part merged (a page turning, arranging starting), the squared corners are part rounded, in step with the join.
    val sq = radius * (1f - amount.coerceIn(0f, 1f))
    androidx.compose.foundation.shape.AbsoluteRoundedCornerShape(
        topLeft = if (fused and FUSED_LEFT != 0) sq else radius, topRight = if (fused and FUSED_RIGHT != 0) sq else radius,
        bottomRight = if (fused and FUSED_RIGHT != 0) sq else radius, bottomLeft = if (fused and FUSED_LEFT != 0) sq else radius,
    )
}

/**
 * How merged into the screen's edge this item is right now, 0 to 1: 1 while its page rests, falling to 0 as the page
 * turns away or arranging starts. Read only in draw and layer blocks: it changes every frame of a swipe.
 */
internal val LocalFuseAmount = staticCompositionLocalOf<() -> Float> { { 1f } }

/** How merged an item on a page [d] pages from the one showing is: fully at rest, none from a fifth of a page away. */
internal fun fuseAmount(d: Float): Float {
    val t = (kotlin.math.abs(d) / .2f).coerceIn(0f, 1f)
    return 1f - t * t * (3f - 2f * t)
}

/**
 * The space a widget has, and the layout that suits it. A widget fills whatever it's given: these say which of its
 * arrangements fits, never how small to shrink.
 */
@Immutable
class WidgetSize(val width: Dp, val height: Dp, private val scale: Float = 1f) {
    val min: Dp get() = min(width, height)
    /** About an app icon's size: just the essential thing. */
    val tiny get() = width < 96.dp && height < 96.dp
    /** One row: a bar. */
    val slim get() = height < 80.dp
    /** One column. */
    val narrow get() = width < 120.dp
    val wide get() = width > height * 1.5f
    val tall get() = height > width * 1.35f
    val roomy get() = width >= 220.dp && height >= 180.dp

    /** A text size that grows with the widget: [k] of its smaller side, within [lo] and [hi], times its text size. */
    fun text(k: Float, lo: Float = 10f, hi: Float = 64f): TextUnit = ((min.value * k).coerceIn(lo, hi) * scale).sp
    /** The same, by its height alone, for one-line layouts. */
    fun textByHeight(k: Float, lo: Float = 10f, hi: Float = 40f): TextUnit = ((height.value * k).coerceIn(lo, hi) * scale).sp
}

/** Widgets are inert in pickers and while arranging. */
internal val LocalWidgetEnabled = staticCompositionLocalOf { true }

/** May run their own looping animations: motion allows it and home is on screen. */
internal val LocalWidgetAmbient = staticCompositionLocalOf { true }

/** Saves a change to one of home's widgets, by id. Nothing in pickers. */
internal val LocalWidgetUpdate = staticCompositionLocalOf<(String, (HomeCell) -> HomeCell) -> Unit> { { _, _ -> } }

/** Opens Zpic's own search (the app pages with the keyboard up), for the search widget. */
internal val LocalOpenSearch = staticCompositionLocalOf<() -> Unit> { {} }

/** True while something covers home completely (the app pages), so what animates on it can rest. */
internal val LocalHomeCovered = androidx.compose.runtime.compositionLocalOf { false }

/**
 * Whether home is on screen, for widgets that animate on their own: none of it runs behind other apps, or behind
 * the app pages.
 */
@Composable
internal fun rememberOnScreen(): Boolean {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state by lifecycle.currentStateFlow.collectAsState()
    return state.isAtLeast(Lifecycle.State.RESUMED) && !LocalHomeCovered.current
}

/**
 * A widget's card: it fills the whole cell, sinks a little under the finger (by the press setting) and lays its
 * content out in the space inside its margin. [onClick] runs on a tap anywhere not taken by a button inside.
 */
@Composable
internal fun WidgetFrame(
    cell: HomeCell, colors: WidgetColors, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null,
    padding: Float = .09f, maxPadding: Dp = 16.dp,
    content: @Composable BoxScope.(WidgetSize) -> Unit,
) {
    val motion = LocalMotion.current
    val enabled = LocalWidgetEnabled.current
    val paint = LocalWidgetPaint.current
    var pressed by remember { mutableStateOf(false) }
    // A long press opens arranging while the finger is still down, which removes the watcher below before it sees the
    // lift: without this the widget stayed sunk until touched again.
    androidx.compose.runtime.LaunchedEffect(enabled) { if (!enabled) pressed = false }
    // A widget is big: it sinks a third as far as an icon does, which reads the same, and comes straight back up:
    // no wobble, nothing liquid inside a widget.
    val depth = (1f - motion.pressScale) * .4f
    val press = animateFloatAsState(if (pressed) 1f else 0f, motion.settle(), label = "press")
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth; val h = maxHeight
        val fused = LocalFusedSides.current
        val radius = widgetRadius(w, h, paint)
        val shape = remember(w, h, paint.radius, fused) { fusedShape(radius, fused) }
        val amount = LocalFuseAmount.current
        val pad = if (colors.surface.alpha <= 0f) 2.dp else min(maxPadding, min(w, h) * padding)
        val scale = cell.textScale()
        val size = remember(w, h, pad, scale) { WidgetSize(w - pad * 2, h - pad * 2, scale) }
        BoxWithConstraints(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    val v = press.value
                    scaleX = 1f - v * depth; scaleY = 1f - v * depth
                }
                // Fused, the corners follow how merged it is, frame by frame, in the layer: nothing recomposes as pages turn.
                .then(if (fused != 0 && colors.surface.alpha > 0f) Modifier.graphicsLayer { this.shape = fusedShape(radius, fused, amount()); clip = true }.background(colors.surface)
                else Modifier.widgetSurface(colors, shape, false))
                .then(if (enabled && motion.press) Modifier.pointerInput(Unit) {
                    // Watches the touch without taking it, so the buttons inside still get their taps.
                    try {
                        awaitPointerEventScope {
                            while (true) {
                                val e = awaitPointerEvent(PointerEventPass.Initial)
                                pressed = e.changes.any { it.pressed }
                            }
                        }
                    } finally { pressed = false }
                } else Modifier)
                .then(if (enabled && onClick != null) Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = onClick) else Modifier)
                .padding(pad),
            contentAlignment = Alignment.Center,
        ) { content(size) }
    }
}

/** A tap target inside a widget, with no ripple: the widget's own motion is its feedback. */
@Composable
internal fun Modifier.widgetTap(onClick: () -> Unit): Modifier {
    val enabled = LocalWidgetEnabled.current
    return clickable(remember { MutableInteractionSource() }, null, enabled = enabled, onClick = onClick)
}

/**
 * A shape that morphs, Material 3 Expressive style, from what it was to [target] whenever [target] changes: a
 * circle flowing into a cookie, a cookie into a pill. [spin] turns it as it morphs.
 */
@Composable
internal fun Modifier.morphingShape(target: androidx.graphics.shapes.RoundedPolygon, spin: Float = 0f): Modifier {
    val motion = LocalMotion.current
    val from = remember { arrayOf(target, target) }
    val t = remember { androidx.compose.animation.core.Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(target) {
        if (target !== from[1]) { from[0] = from[1]; from[1] = target; t.snapTo(0f); t.animateTo(1f, motion.settle()) }
    }
    val morph = remember(from[0], from[1]) { androidx.graphics.shapes.Morph(from[0].normalized(), from[1].normalized()) }
    return graphicsLayer {
        val p = t.value
        shape = MorphShape(morph, p.coerceIn(0f, 1f))
        clip = true
        rotationZ = spin * (1f - p.coerceIn(0f, 1f))
    }
}

package com.zpic.launcher.ui

import android.graphics.Matrix
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.toPath
import com.zpic.launcher.ZpicApp
import com.zpic.launcher.data.AppEntry
import com.zpic.launcher.data.GlyphInk
import com.zpic.launcher.data.IconOverride
import com.zpic.launcher.data.IconShape
import com.zpic.launcher.data.IconStyle
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.label
import com.zpic.launcher.icons.IconColors
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.foundation.Canvas

/**
 * A pebble: a smooth stone, a little wider than tall and never quite even, every corner rounded right away so no edge
 * reads as a point. Six points around an oval at slightly different distances, fully smoothed.
 */
internal val Pebble: RoundedPolygon by lazy {
    val radii = floatArrayOf(1f, .9f, .95f, .97f, .88f, .94f)
    val points = FloatArray(12)
    for (i in 0 until 6) {
        val a = Math.toRadians(i * 60.0 + 12.0)
        points[i * 2] = (kotlin.math.cos(a) * radii[i] * 1.08).toFloat()
        points[i * 2 + 1] = (kotlin.math.sin(a) * radii[i] * .92).toFloat()
    }
    RoundedPolygon(points, CornerRounding(.62f, 1f))
}

private fun polygon(shape: IconShape): RoundedPolygon = when (shape) {
    IconShape.Circle -> MaterialShapes.Circle
    IconShape.Squircle -> RoundedPolygon.rectangle(2f, 2f, CornerRounding(0.72f, 1f))
    IconShape.Square -> RoundedPolygon.rectangle(2f, 2f, CornerRounding(0.36f, 0.4f))
    IconShape.Cookie -> MaterialShapes.Cookie9Sided
    IconShape.Clover -> MaterialShapes.Clover4Leaf
    IconShape.Sunny -> MaterialShapes.Sunny
    IconShape.Arch -> MaterialShapes.Arch
    IconShape.Pebble -> Pebble
}.normalized()

private val morphs = HashMap<IconShape, Morph>()

/** Every icon shape can flow into a circle, which is what a press does. */
private fun morphFor(shape: IconShape) = morphs.getOrPut(shape) { Morph(polygon(shape), polygon(IconShape.Circle)) }

/** The icon shape's outline as a path filling a [side] by [side] square at ([x], [y]). */
internal fun iconShapePath(shape: IconShape, x: Float, y: Float, side: Float): androidx.compose.ui.graphics.Path {
    val p = polygon(shape).toPath()
    p.transform(Matrix().apply { setScale(side, side); postTranslate(x, y) })
    return p.asComposePath()
}

/** Shapes with straight sides, which stretch into a strip by joining two ends; the rest are blobs. */
internal val IconShape.stretches get() = this == IconShape.Circle || this == IconShape.Squircle || this == IconShape.Square

/** How round a shelf's corners are joined to the screen's edge, as a share of its thickness: blobs join as a pill. */
internal val IconShape.joinRound get() = when (this) { IconShape.Squircle -> .36f; IconShape.Square -> .2f; else -> .5f }

/** A shape's name as settings show it. */
internal val IconShape.title get() = when (this) {
    IconShape.Circle -> "Circle"; IconShape.Squircle -> "Squircle"; IconShape.Square -> "Rounded square"; IconShape.Cookie -> "Cookie"
    IconShape.Clover -> "Clover"; IconShape.Sunny -> "Sunny"; IconShape.Arch -> "Arch"; IconShape.Pebble -> "Pebble"
}

/**
 * The notification shelf's outline, in the icon shape. A shape with straight sides (circle, squircle, square) makes
 * a strip with that shape's ends, so a squircle icon gets a squircle-ended shelf. A blob (cookie, clover, sunny,
 * arch) puts one bump of its shape around each of the [count] apps, the first and last a half-thickness in from the
 * ends where the shelf lays its icons, joined by a bar as thick as an icon.
 */
class ShelfShape(private val shape: IconShape, private val count: Int, private val horizontal: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val long = if (horizontal) size.width else size.height
        val t = if (horizontal) size.height else size.width
        if (long <= 0f || t <= 0f) return Outline.Rectangle(androidx.compose.ui.geometry.Rect(Offset.Zero, size))
        val side = minOf(t, long)
        val n = if (shape.stretches) 2 else count.coerceAtLeast(2)
        // Centres along the strip: from half a thickness in at one end to half a thickness in at the other.
        val first = side / 2f; val last = long - side / 2f
        val centres = if (last - first < 1f) listOf(long / 2f) else List(n) { i -> first + (last - first) * i / (n - 1) }
        var out = androidx.compose.ui.graphics.Path()
        fun add(p: androidx.compose.ui.graphics.Path) { out = androidx.compose.ui.graphics.Path().apply { op(out, p, androidx.compose.ui.graphics.PathOperation.Union) } }
        centres.forEach { c ->
            val a = c - side / 2f; val b = (t - side) / 2f
            add(if (horizontal) iconShapePath(shape, a, b, side) else iconShapePath(shape, b, a, side))
        }
        if (centres.size > 1) {
            // The bar between the first and last bump: the full thickness for straight-sided shapes, so the ends and
            // the sides meet flush; an icon's thickness for blobs, so their bumps show.
            val bar = if (shape.stretches) t else t * .64f
            val r = if (horizontal) androidx.compose.ui.geometry.Rect(centres.first(), (t - bar) / 2f, centres.last(), (t + bar) / 2f)
            else androidx.compose.ui.geometry.Rect((t - bar) / 2f, centres.first(), (t + bar) / 2f, centres.last())
            add(androidx.compose.ui.graphics.Path().apply { addRect(r) })
        }
        return Outline.Generic(out)
    }

    override fun equals(other: Any?) = other is ShelfShape && other.shape == shape && other.count == count && other.horizontal == horizontal
    override fun hashCode() = (shape.ordinal * 31 + count) * 2 + if (horizontal) 1 else 0
}

class MorphShape(private val morph: Morph, private val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = morph.toPath(progress)
        path.transform(Matrix().apply { setScale(size.width, size.height) })
        return Outline.Generic(path.asComposePath())
    }
}

fun shapeOf(polygon: RoundedPolygon, other: RoundedPolygon, progress: Float): Shape = MorphShape(Morph(polygon, other), progress)

/**
 * ink is what reads on the surface behind the icon. Glyph icons take either the theme colour or
 * white; on a light app page white would vanish, so there the mono option uses ink instead.
 */
@Composable
fun rememberIconColors(ink: Color, glyph: GlyphInk = GlyphInk.Theme, onWallpaper: Boolean = false, bg: Int? = null, fg: Int? = null): IconColors {
    val c = MaterialTheme.colorScheme
    return remember(c, ink, glyph, onWallpaper, bg, fg) {
        val darkBehind = ink.luminance() > .5f
        // On a light background the theme colour is darkened until it reads: in dark theme the primary is a pale tone
        // that all but vanished on a light wallpaper.
        val themed = if (darkBehind) lerp(c.primary, Color.White, .35f) else if (c.primary.luminance() > .3f) lerp(c.primary, Color.Black, .5f) else c.primary
        val mono = if (onWallpaper || darkBehind) Color.White else ink
        // Colours of your own replace the theme's: the background for tonal, surface and two-tone icons, the
        // symbol for every adaptive style including glyph-only.
        // Only one of the two set: the other is made from it, so a dark background never keeps a dark symbol.
        val fgFromBg = bg?.let { b -> Color(b).let { if (it.luminance() > .5f) lerp(it, Color.Black, .78f) else lerp(it, Color.White, .85f) }.toArgb() }
        val bgFromFg = fg?.let { f -> Color(f).let { if (it.luminance() > .5f) lerp(it, Color.Black, .8f) else lerp(it, Color.White, .82f) }.toArgb() }
        @Suppress("NAME_SHADOWING") val fg = fg ?: fgFromBg
        @Suppress("NAME_SHADOWING") val bg = bg ?: bgFromFg
        IconColors(
            bg ?: c.primaryContainer.toArgb(), fg ?: c.onPrimaryContainer.toArgb(),
            bg ?: c.surfaceContainerHigh.toArgb(), fg ?: c.primary.toArgb(),
            fg ?: (if (glyph == GlyphInk.White) mono else themed).toArgb(),
            bg ?: c.tertiaryContainer.toArgb(), fg ?: c.primary.toArgb(), fg?.let { lerpArgb(it, .35f) } ?: c.tertiary.toArgb(),
        )
    }
}

/**
 * The icon colours for these settings: your own icon colours when set, else, with Icons match widgets on, the
 * card colour and accent of the look widgets take, so icons and widgets read as one set; else the theme's.
 */
@Composable
fun rememberIconColors(ink: Color, s: com.zpic.launcher.data.Settings, onWallpaper: Boolean = false): IconColors {
    val scheme = MaterialTheme.colorScheme
    val base = s.baseWidgetLook()
    val match = if (!s.iconMatchWidgets || (s.iconBgColor != null && s.iconFgColor != null)) null else remember(scheme, base, ink) {
        widgetColors(com.zpic.launcher.data.HomeCell("icon", com.zpic.launcher.data.HomeKind.Note, col = 0, row = 0), ink, scheme, base = base).takeIf { it.surface.alpha > .05f }
    }
    return rememberIconColors(ink, s.glyphInk, onWallpaper, bg = s.iconBgColor ?: match?.surface?.toArgb(), fg = s.iconFgColor ?: match?.accent?.toArgb())
}

/** A colour moved part of the way to white, or to black for light ones: the second tone of a two-tone icon. */
private fun lerpArgb(argb: Int, t: Float): Int = Color(argb).let { lerp(it, if (it.luminance() > .5f) Color.Black else Color.White, t).toArgb() }

@Composable
fun AppIcon(
    app: AppEntry,
    settings: Settings,
    sizeDp: Int,
    colors: IconColors,
    modifier: Modifier = Modifier,
    pressed: Boolean = false,
    /** Shown with no name beside it: then the icon says whose it is, to TalkBack and the like. */
    named: Boolean = false,
) {
    val engine = (LocalContext.current.applicationContext as ZpicApp).icons
    val label = app.label(settings)
    val override = settings.iconOverrides[app.key] ?: IconOverride.Auto
    val custom by engine.customVersion.collectAsState()
    // The icon, and whether it came from the icon pack: a pack's icons bring their own shape, but an app the pack
    // doesn't cover gets Zpic's icon and must be cut to shape like any other, not left a square.
    val px = engine.pxFor(sizeDp)
    val loaded by produceState<Pair<ImageBitmap?, Boolean>>(
        engine.peek(app, label, settings.iconStyle, settings.iconPack, px, colors, override, settings.tintPictureIcons, settings.iconDesign) to
            (settings.iconPack != null && override == IconOverride.Auto && engine.peekCovers(settings.iconPack, app) == true),
        app.key, app.installPath, label, settings.iconStyle, settings.iconPack, sizeDp, colors, override, settings.tintPictureIcons, settings.iconDesign, if (override == IconOverride.Custom) custom else 0) {
        val pack = settings.iconPack
        // Already found in the cache, and whether the pack covers it already known: nothing more to load. Each icon
        // scrolling into view loaded it a second time on another thread.
        // Peeked again with what's asked now: the state keeps its old value when these change, which may be another icon.
        val covers = if (pack != null && override == IconOverride.Auto) engine.peekCovers(pack, app) else false
        val cached = if (covers != null) engine.peek(app, label, settings.iconStyle, pack, engine.pxFor(sizeDp), colors, override, settings.tintPictureIcons, settings.iconDesign) else null
        if (cached != null) { value = cached to (covers == true); return@produceState }
        val fromPack = pack != null && override == IconOverride.Auto && engine.packCovers(pack, app)
        value = engine.load(app, label, settings.iconStyle, settings.iconPack, engine.pxFor(sizeDp), colors, override, settings.tintPictureIcons, settings.iconDesign) to fromPack
    }
    val bitmap = loaded.first
    val motion = LocalMotion.current
    // Read only in the layer below, so a press redraws the icon without recomposing it.
    val sink = pressed && motion.press && !motion.reduced
    val morphState = animateFloatAsState(if (sink) 1f else 0f, motion.spatial(), label = "press")
    val scaleState = animateFloatAsState(if (sink) motion.pressScale else 1f, motion.fastSpatial(), label = "scale")
    val morphShape = morphFor(settings.iconShape)
    val clip = override == IconOverride.Custom ||
        (settings.iconStyle != IconStyle.Ghost || override == IconOverride.Original || override == IconOverride.Monogram) && !loaded.second
    // A work app says so, with a small briefcase and in what TalkBack reads: otherwise a work copy and a personal copy
    // of the same app looked and sounded identical everywhere but the text list.
    val description = if (app.isWork) "$label, work" else label
    Box(modifier.then(if (named || app.isWork) Modifier.semantics { contentDescription = description } else Modifier).size(sizeDp.dp)) {
        Box(Modifier.matchParentSize().graphicsLayer {
            val scale = scaleState.value
            scaleX = scale
            scaleY = scale
            if (clip) {
                this.clip = true
                shape = MorphShape(morphShape, morphState.value.coerceIn(0f, 1f))
            }
        }) {
            bitmap?.let { Image(it, null, Modifier.size(sizeDp.dp)) }
            // The edge: a ring along the icon's own shape, following it as a press rounds it off. Inside the clip, so
            // it sits on the icon's rim. In the symbol's colour, softened, so it reads on any plate.
            val edge = settings.iconDesign.edge
            if (clip && edge != com.zpic.launcher.data.IconEdge.None) Canvas(Modifier.matchParentSize()) {
                val w = size.minDimension * if (edge == com.zpic.launcher.data.IconEdge.Bold) .09f else .045f
                val outline = MorphShape(morphShape, morphState.value.coerceIn(0f, 1f)).createOutline(size, layoutDirection, this)
                drawOutline(outline, Color(colors.tonalFg).copy(alpha = .55f), style = androidx.compose.ui.graphics.drawscope.Stroke(w))
            }
        }
        if (app.isWork) Box(
            Modifier.align(Alignment.BottomEnd).size((sizeDp * .38f).dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary).padding((sizeDp * .07f).dp),
            Alignment.Center,
        ) { Icon(Icons.Outlined.Work, null, tint = MaterialTheme.colorScheme.onPrimary) }
    }
}

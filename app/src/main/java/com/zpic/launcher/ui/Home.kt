package com.zpic.launcher.ui

import androidx.compose.ui.graphics.luminance
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zpic.launcher.data.AppEntry
import com.zpic.launcher.data.FavStyle
import com.zpic.launcher.data.HomeAlign
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.label
import com.zpic.launcher.icons.IconColors
import kotlin.math.min

/** What helps text on the wallpaper read (a setting). */
internal val LocalHomeShadow = androidx.compose.runtime.staticCompositionLocalOf { com.zpic.launcher.data.WallText.Shadow }

/** How hard the wallpaper right behind this item makes text to read, 0 (easy) to 1, as measured there. */
internal val LocalInkHelp = androidx.compose.runtime.compositionLocalOf { 0f }

/**
 * The shadow that helps [ink] read, hugging the letters themselves: nothing is drawn on the wallpaper around them.
 * Glow is a halo of the opposite tone that grows with [need]; Shadow, the soft shadow under light text.
 */
internal fun inkShadow(ink: Color, help: com.zpic.launcher.data.WallText, need: Float): Shadow? = when (help) {
    com.zpic.launcher.data.WallText.Plain -> null
    com.zpic.launcher.data.WallText.Shadow -> if (ink.luminance() > .6f) Shadow(Color(0x40000000), blurRadius = 12f) else null
    com.zpic.launcher.data.WallText.Glow -> {
        val k = need.coerceIn(0f, 1f)
        Shadow((if (ink.luminance() > .5f) Color.Black else Color.White).copy(alpha = .22f + .5f * k), blurRadius = 6f + 12f * k)
    }
}

/** Text drawn straight on the wallpaper, with whatever helps it read there. */
@Composable
@androidx.compose.runtime.ReadOnlyComposable
internal fun inkStyle(ink: Color) = TextStyle(color = ink, shadow = inkShadow(ink, LocalHomeShadow.current, LocalInkHelp.current))

@Composable
fun Intention(settings: Settings, ink: Color) {
    Text(
        settings.intention,
        style = inkStyle(ink).merge(MaterialTheme.typography.bodyLarge).copy(color = ink.copy(alpha = .86f)), maxLines = 2,
    )
}

/** Rows share the whole area and text and icons grow with it, so resizing changes what you see. */
@Composable
fun PinnedApps(
    apps: List<AppEntry>, settings: Settings, dots: Set<String>, ink: Color, colors: IconColors, box: DpSize, onLaunch: Launch,
) {
    val favorites = remember(apps, settings.favorites) { settings.favorites.mapNotNull { k -> apps.firstOrNull { it.key == k } } }
    val horizontal = when (settings.align) {
        HomeAlign.Start -> Arrangement.Start
        HomeAlign.Center -> Arrangement.Center
        HomeAlign.End -> Arrangement.End
    }
    if (favorites.isEmpty()) {
        if (LocalHomeEditing.current) Text("Pinned apps. Hold any app and choose Add to pinned list", style = inkStyle(ink).merge(MaterialTheme.typography.bodyMedium).copy(color = ink.copy(alpha = .8f)))
        return
    }
    if (settings.favStyle == FavStyle.Icons) {
        val n = favorites.size
        if (settings.favFlow == com.zpic.launcher.data.FavFlow.Down) {
            // A column down the item, each icon on the side the list is aligned to.
            val icon = min(box.height.value / n * .8f, box.width.value * .8f).toInt().coerceAtLeast(24)
            val side = when (settings.align) { HomeAlign.Start -> Alignment.Start; HomeAlign.Center -> Alignment.CenterHorizontally; HomeAlign.End -> Alignment.End }
            androidx.compose.foundation.layout.Column(Modifier.fillMaxSize(), Arrangement.SpaceEvenly, side) {
                favorites.forEach { PinnedRow(it, settings, settings.dots && it.dotKey in dots, ink, colors, 0f, icon, Arrangement.Center, onLaunch) }
            }
        } else {
            val icon = min(box.width.value / n * .8f, box.height.value * .8f).toInt().coerceAtLeast(24)
            Row(Modifier.fillMaxSize(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                favorites.forEach { PinnedRow(it, settings, settings.dots && it.dotKey in dots, ink, colors, 0f, icon, Arrangement.Center, onLaunch) }
            }
        }
        return
    }
    val rowHeight = box.height.value / favorites.size
    val icon = if (settings.favStyle == FavStyle.IconText) (rowHeight * .78f).toInt().coerceIn(20, 64) else 0
    // Text follows whichever is tighter, the row's height or the room for the longest name, so resizing either
    // way changes what you see: narrower shrinks the names to fit rather than cutting them off.
    val longest = favorites.maxOf { it.label(settings).length }.coerceAtLeast(1)
    val room = box.width.value - (if (icon > 0) icon + 12f else 0f) - 16f
    // Worked out in dp, then given as sp: divided by the font scale, or large text made the names too big for their rows.
    val text = minOf(rowHeight * .5f, room / (longest * .56f)).coerceIn(12f, 44f) / androidx.compose.ui.platform.LocalDensity.current.fontScale
    Column(Modifier.fillMaxSize()) {
        favorites.forEach {
            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.CenterStart) {
                PinnedRow(it, settings, settings.dots && it.dotKey in dots, ink, colors, text, icon, horizontal, onLaunch)
            }
        }
    }
}

@Composable
private fun PinnedRow(
    app: AppEntry, settings: Settings, dot: Boolean, ink: Color, colors: IconColors, textSp: Float, icon: Int,
    horizontal: Arrangement.Horizontal, onLaunch: Launch,
) {
    // The icon after the name puts every icon of a right-aligned list in one straight column along its edge.
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val iconAfter = textSp > 0f && when (settings.favIconSide) {
        com.zpic.launcher.data.IconSide.Auto -> settings.align == HomeAlign.End
        com.zpic.launcher.data.IconSide.Left -> rtl
        com.zpic.launcher.data.IconSide.Right -> !rtl
    }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    Row(
        Modifier.then(if (textSp > 0f) Modifier.fillMaxWidth() else Modifier).onPlaced { coords[0] = it }
            .clickable(source, null, enabled = !LocalHomeEditing.current) { onLaunch(app, coords[0]?.toRect()) },
        horizontalArrangement = horizontal, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon > 0 && !iconAfter) AppIcon(app, settings, icon, colors, pressed = pressed, named = textSp <= 0f)
        if (textSp > 0f) Text(
            app.label(settings), Modifier.weight(1f, fill = false).padding(start = if (icon > 0 && !iconAfter) 12.dp else 0.dp, end = if (iconAfter) 12.dp else 0.dp),
            style = inkStyle(ink).copy(fontSize = textSp.sp), maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (dot) Spacer(Modifier.padding(start = if (iconAfter) 0.dp else 8.dp, end = if (iconAfter) 8.dp else 0.dp).size(6.dp).clip(CircleShape).background(ink))
        if (icon > 0 && iconAfter) AppIcon(app, settings, icon, colors, pressed = pressed, named = false)
    }
}

/** One home cell: icon and optional label, sized to the cell so nothing can ever overlap. */
@Composable
fun SingleApp(app: AppEntry, settings: Settings, dot: Boolean, ink: Color, colors: IconColors, icon: Int, onLaunch: Launch, second: AppEntry? = null) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    Column(
        Modifier.fillMaxSize().onPlaced { coords[0] = it }
            .combinedClickable(source, null, enabled = !LocalHomeEditing.current, onDoubleClick = second?.let { s -> { onLaunch(s, coords[0]?.toRect()) } }) { onLaunch(app, coords[0]?.toRect()) },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box {
            AppIcon(app, settings, icon, colors, pressed = pressed, named = !settings.homeLabels)
            if (dot) Spacer(Modifier.align(Alignment.TopEnd).size(9.dp).clip(CircleShape).background(ink))
        }
        if (settings.homeLabels) Text(app.label(settings), Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp), style = inkStyle(ink).copy(fontSize = settings.homeLabelSize.sp, textAlign = TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

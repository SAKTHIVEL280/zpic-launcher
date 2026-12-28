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
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.setValue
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

/**
 * The pinned list's share of a hold on home. Holding a pinned app and dragging it moves it up or down the list; held
 * and let go without moving, it's home's usual hold ([onHold]: arrange mode with the list picked). [taken] is set while
 * a finger is down on a pinned app, so home doesn't also lift the whole list on that same hold.
 */
internal class PinsHold(val taken: BooleanArray, val onHold: () -> Unit)
internal val LocalPinsHold = androidx.compose.runtime.compositionLocalOf<PinsHold?> { null }

/**
 * The wallpaper's ink right behind a part of an item, given that part's layout: set only when the item's text colour
 * is automatic. On a wallpaper that's black in one place and white in another, each pinned app takes the colour that
 * reads where it sits, rather than the whole list taking one colour that's wrong on half of it.
 */
internal val LocalRowInk = androidx.compose.runtime.compositionLocalOf<((LayoutCoordinates) -> com.zpic.launcher.system.RegionInk?)?> { null }

/** Rows share the whole area and text and icons grow with it, so resizing changes what you see. */
@Composable
fun PinnedApps(
    apps: List<AppEntry>, settings: Settings, dots: Set<String>, ink: Color, colors: IconColors, box: DpSize, onLaunch: Launch,
    /** Icons follow the ink each row finds behind it, unless the list has an icon colour of its own. */
    iconsFollowRows: Boolean = true,
) {
    val favorites = remember(apps, settings.favorites) { val byKey = apps.associateBy { it.key }; settings.favorites.mapNotNull { byKey[it] } }
    val horizontal = when (settings.align) {
        HomeAlign.Start -> Arrangement.Start
        HomeAlign.Center -> Arrangement.Center
        HomeAlign.End -> Arrangement.End
    }
    if (favorites.isEmpty()) {
        if (LocalHomeEditing.current) Text("Pinned apps. Hold any app and choose Add to pinned list", style = inkStyle(ink).merge(MaterialTheme.typography.bodyMedium).copy(color = ink.copy(alpha = .8f)))
        return
    }
    // Dragging to reorder: the order being made, which app is carried and how far it is from its slot.
    val hold = LocalPinsHold.current
    val editing = LocalHomeEditing.current
    val haptics = LocalHaptics.current
    val repo = (LocalContext.current.applicationContext as com.zpic.launcher.ZpicApp).settings
    var order by remember { androidx.compose.runtime.mutableStateOf(favorites) }
    var carried by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var shift by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val latest by androidx.compose.runtime.rememberUpdatedState(favorites)
    val shown = if (carried != null) order else favorites
    val density = androidx.compose.ui.platform.LocalDensity.current
    fun Modifier.reorder(app: AppEntry, stepDp: Float, vertical: Boolean): Modifier {
        if (hold == null || editing) return this
        val step = with(density) { stepDp.dp.toPx() }
        return this
            .then(if (carried == app.key) Modifier.zIndex(1f).graphicsLayer {
                if (vertical) translationY = shift else translationX = shift
                scaleX = 1.06f; scaleY = 1.06f
            } else Modifier)
            // Marks the touch as the list's before home's own hold sees it.
            .pointerInput(hold) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                    hold.taken[0] = true
                    do { val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final) } while (e.changes.any { it.pressed })
                    hold.taken[0] = false
                }
            }
            .pointerInput(app.key, step, vertical, hold) {
                var swapped = false
                var travel = 0f
                detectDragGesturesAfterLongPress(
                    onDragStart = { order = latest; carried = app.key; shift = 0f; swapped = false; travel = 0f; haptics?.longPress() },
                    onDragEnd = {
                        val keys = order.map { it.key }
                        carried = null; shift = 0f
                        if (swapped) {
                            // Apps not shown now (a paused profile, one being reinstalled) keep their place after these.
                            repo.update { s -> s.copy(favorites = keys + s.favorites.filter { it !in keys }) }
                            haptics?.confirm()
                        } else if (travel < viewConfiguration.touchSlop) hold.onHold()
                    },
                    onDragCancel = { carried = null; shift = 0f },
                ) { change, d ->
                    change.consume()
                    val along = if (vertical) d.y else d.x
                    shift += along; travel += kotlin.math.abs(along)
                    val i = order.indexOfFirst { it.key == app.key }
                    val to = when { shift > step / 2 && i in 0 until order.lastIndex -> i + 1; shift < -step / 2 && i > 0 -> i - 1; else -> -1 }
                    if (to >= 0) {
                        order = order.toMutableList().apply { add(to, removeAt(i)) }
                        shift -= (to - i) * step
                        swapped = true
                        haptics?.tick()
                    }
                }
            }
    }
    if (settings.favStyle == FavStyle.Icons) {
        val n = shown.size
        if (settings.favFlow == com.zpic.launcher.data.FavFlow.Down) {
            // A column down the item, each icon on the side the list is aligned to.
            val icon = min(box.height.value / n * .8f, box.width.value * .8f).toInt().coerceAtLeast(24)
            val side = when (settings.align) { HomeAlign.Start -> Alignment.Start; HomeAlign.Center -> Alignment.CenterHorizontally; HomeAlign.End -> Alignment.End }
            androidx.compose.foundation.layout.Column(Modifier.fillMaxSize(), Arrangement.SpaceEvenly, side) {
                shown.forEach { a -> androidx.compose.runtime.key(a.key) { Box(Modifier.reorder(a, box.height.value / n, vertical = true)) { PinnedRow(a, settings, settings.dots && a.dotKey in dots, ink, colors, 0f, icon, Arrangement.Center, onLaunch, iconsFollowRows) } } }
            }
        } else {
            val icon = min(box.width.value / n * .8f, box.height.value * .8f).toInt().coerceAtLeast(24)
            Row(Modifier.fillMaxSize(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                shown.forEach { a -> androidx.compose.runtime.key(a.key) { Box(Modifier.reorder(a, box.width.value / n, vertical = false)) { PinnedRow(a, settings, settings.dots && a.dotKey in dots, ink, colors, 0f, icon, Arrangement.Center, onLaunch, iconsFollowRows) } } }
            }
        }
        return
    }
    val rowHeight = box.height.value / shown.size
    val icon = if (settings.favStyle == FavStyle.IconText) (rowHeight * .78f).toInt().coerceIn(20, 64) else 0
    // Text follows whichever is tighter, the row's height or the room for the longest name, so resizing either
    // way changes what you see: narrower shrinks the names to fit rather than cutting them off.
    val longest = shown.maxOf { it.label(settings).length }.coerceAtLeast(1)
    val room = box.width.value - (if (icon > 0) icon + 12f else 0f) - 16f
    // Worked out in dp, then given as sp: divided by the font scale, or large text made the names too big for their rows.
    val text = minOf(rowHeight * .5f, room / (longest * .56f)).coerceIn(12f, 44f) / density.fontScale
    Column(Modifier.fillMaxSize()) {
        shown.forEach { a ->
            androidx.compose.runtime.key(a.key) {
                Box(Modifier.weight(1f).fillMaxWidth().reorder(a, rowHeight, vertical = true), Alignment.CenterStart) {
                    PinnedRow(a, settings, settings.dots && a.dotKey in dots, ink, colors, text, icon, horizontal, onLaunch, iconsFollowRows)
                }
            }
        }
    }
}

@Composable
private fun PinnedRow(
    app: AppEntry, settings: Settings, dot: Boolean, ink: Color, colors: IconColors, textSp: Float, icon: Int,
    horizontal: Arrangement.Horizontal, onLaunch: Launch, iconsFollowRows: Boolean = true,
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
    // This row's own ink, from the wallpaper right behind it (see LocalRowInk); the list's ink until it's placed.
    val rowInkAt = LocalRowInk.current
    var region by remember { androidx.compose.runtime.mutableStateOf<com.zpic.launcher.system.RegionInk?>(null) }
    // Placed before the item around it on the first pass, the row can't measure where it sits yet: asked again a frame on.
    androidx.compose.runtime.LaunchedEffect(rowInkAt) {
        androidx.compose.runtime.withFrameNanos { }
        region = coords[0]?.let { c -> rowInkAt?.invoke(c) }
    }
    val rowInk = region?.ink ?: ink
    val style = inkStyle(rowInk).let { t -> region?.let { r -> t.copy(shadow = inkShadow(rowInk, LocalHomeShadow.current, r.protect)) } ?: t }
    val rowColors = if (region != null && iconsFollowRows) rememberIconColors(rowInk, settings, onWallpaper = true) else colors
    Row(
        Modifier.then(if (textSp > 0f) Modifier.fillMaxWidth() else Modifier)
            .onPlaced { c -> coords[0] = c; rowInkAt?.invoke(c)?.let { if (it != region) region = it } }
            .clickable(source, null, enabled = !LocalHomeEditing.current) { onLaunch(app, coords[0]?.toRect()) },
        horizontalArrangement = horizontal, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon > 0 && !iconAfter) AppIcon(app, settings, icon, rowColors, pressed = pressed, named = textSp <= 0f)
        if (textSp > 0f) Text(
            app.label(settings), Modifier.weight(1f, fill = false).padding(start = if (icon > 0 && !iconAfter) 12.dp else 0.dp, end = if (iconAfter) 12.dp else 0.dp),
            style = style.copy(fontSize = textSp.sp), maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (dot) Spacer(Modifier.padding(start = if (iconAfter) 0.dp else 8.dp, end = if (iconAfter) 8.dp else 0.dp).size(6.dp).clip(CircleShape).background(rowInk))
        if (icon > 0 && iconAfter) AppIcon(app, settings, icon, rowColors, pressed = pressed, named = false)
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

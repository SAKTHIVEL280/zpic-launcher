package com.zpic.launcher.ui

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.fillMaxHeight
import com.zpic.launcher.data.isFree
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.material.icons.outlined.LockOpen
import com.zpic.launcher.data.mergeTarget
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.graphics.drawscope.scale
import com.zpic.launcher.system.inkFor
import com.zpic.launcher.system.measured
import com.zpic.launcher.system.protection
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import androidx.core.view.drawToBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import android.os.Build
import android.util.SizeF
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.draw.shadow
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.Height
import com.zpic.launcher.data.fitToAspect
import com.zpic.launcher.data.SpanLimits
import android.text.format.DateUtils
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.IconButton
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import com.zpic.launcher.data.ShelfTap
import com.zpic.launcher.data.DockStyle
import androidx.compose.foundation.border
import androidx.compose.material.icons.outlined.ViewWeek
import androidx.compose.foundation.horizontalScroll
import com.zpic.launcher.system.DotsService
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.outlined.Search
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.zpic.launcher.R
import com.zpic.launcher.ZpicApp
import com.zpic.launcher.data.AppEntry
import com.zpic.launcher.data.ClockStyle
import com.zpic.launcher.data.HomeAlign
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.appSpanX
import com.zpic.launcher.data.appSpanY
import com.zpic.launcher.data.drop
import com.zpic.launcher.data.gridOf
import com.zpic.launcher.data.label
import com.zpic.launcher.data.resizedCell
import com.zpic.launcher.icons.IconColors
import com.zpic.launcher.system.SystemActions
import com.zpic.launcher.system.WaitingApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.roundToInt

/** Whether a placed widget can be set up again: it says so itself, and needs a setup screen. */
internal fun canReconfigure(info: AppWidgetProviderInfo?): Boolean =
    info?.configure != null && info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE != 0

/** A widget host whose views report a long press, so a widget can be picked up like anything else. */
class ZpicWidgetHost(context: Context) : AppWidgetHost(context, 2048) {
    var onLongPress: ((Int) -> Unit)? = null
    /** The finger's travel since a held widget was picked up, in screen pixels. */
    var onHoldMove: ((Int, Float, Float) -> Unit)? = null
    /** The finger lifted (true) or the touch was taken away (false) after a hold. */
    var onHoldEnd: ((Int, Boolean) -> Unit)? = null
    override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView =
        ZpicWidgetView(context, { onLongPress?.invoke(appWidgetId) }, { x, y -> onHoldMove?.invoke(appWidgetId, x, y) }, { ok -> onHoldEnd?.invoke(appWidgetId, ok) })
}

// Made only in code, by the widget host, never inflated from a layout.
@android.annotation.SuppressLint("ViewConstructor")
private class ZpicWidgetView(
    context: Context, private val onHold: () -> Unit, private val onHoldMove: (Float, Float) -> Unit, private val onHoldEnd: (Boolean) -> Unit,
) : AppWidgetHostView(context) {
    private val main = Handler(Looper.getMainLooper())
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f; private var downY = 0f; private var held = false
    private var rawX = 0f; private var rawY = 0f
    private val hold = Runnable { held = true; parent?.requestDisallowInterceptTouchEvent(true); onHold() }

    private fun track(e: MotionEvent) {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                held = false; downX = e.x; downY = e.y; rawX = e.rawX; rawY = e.rawY
                main.removeCallbacks(hold)
                main.postDelayed(hold, ViewConfiguration.getLongPressTimeout().toLong())
            }
            // Once held, the same touch carries the widget, as it does any other home item.
            MotionEvent.ACTION_MOVE -> if (held) onHoldMove(e.rawX - rawX, e.rawY - rawY) else if (kotlin.math.hypot(e.x - downX, e.y - downY) > slop) main.removeCallbacks(hold)
            MotionEvent.ACTION_UP -> { main.removeCallbacks(hold); if (held) onHoldEnd(true) }
            MotionEvent.ACTION_CANCEL -> { main.removeCallbacks(hold); if (held) onHoldEnd(false) }
        }
    }

    /** Sees every event while one of the widget's own views handles the touch. */
    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        track(e)
        return held
    }

    /**
     * Sees every event when no view inside the widget wanted the touch. Claiming it keeps the rest of the
     * gesture coming, including the lift: without that, a plain tap on an empty part of a widget never
     * cancelled the hold timer and turned into a long press. Drags still reach the home screen, as Compose
     * passes movement on to it.
     */
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        track(e)
        super.onTouchEvent(e)
        return true
    }

    override fun onDetachedFromWindow() {
        main.removeCallbacks(hold)
        super.onDetachedFromWindow()
    }
}

/** Scales its child to fill the space, so resizing changes the content and not just the frame around it. */
@Composable
fun FitBox(
    modifier: Modifier = Modifier, maxScale: Float = 6f, alignX: Float = 0f, alignY: Float = .5f,
    /** Told the content's own size in px, so arrange mode can resize the item in its shape. */
    onNatural: ((Int, Int) -> Unit)? = null,
    /** Lay text out at the box's width, so it wraps onto more lines instead of shrinking to fit one. */
    wrap: Boolean = false,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, c ->
        // An empty shelf draws nothing, and that has to be a valid state.
        val p = measurables.firstOrNull()?.measure(if (wrap) Constraints(maxWidth = c.maxWidth) else Constraints()) ?: return@Layout layout(c.maxWidth, c.maxHeight) {}
        onNatural?.invoke(p.width, p.height)
        val scale = min(min(c.maxWidth.toFloat() / p.width.coerceAtLeast(1), c.maxHeight.toFloat() / p.height.coerceAtLeast(1)), maxScale)
        layout(c.maxWidth, c.maxHeight) {
            val x = ((c.maxWidth - p.width * scale) * alignX).toInt()
            val y = ((c.maxHeight - p.height * scale) * alignY).toInt()
            p.placeWithLayer(x, y) { scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(0f, 0f) }
        }
    }
}

/** The single source of truth for what the arrange mode is doing right now. */
class HomeEditor {
    var editing by mutableStateOf(false)
    var selected by mutableStateOf<String?>(null)
    var dragged by mutableStateOf<HomeCell?>(null)
    var dragOffset by mutableStateOf(Offset.Zero)
    var resizing by mutableStateOf<HomeCell?>(null)
    /** The page's real size in px, unaffected by the arrange zoom. */
    var pageSize by mutableStateOf(androidx.compose.ui.unit.IntSize.Zero)
    var dragPage by androidx.compose.runtime.mutableIntStateOf(0)
    /** Where in the dragged item the finger is, so edge paging follows the finger rather than the item's middle. */
    var grabX by androidx.compose.runtime.mutableFloatStateOf(0f)
    /** Each scaled item's content size in px, as last laid out. Not state: it's only read when resizing starts. */
    val natural = HashMap<String, Pair<Int, Int>>()

    /** The width-to-height ratio, in cells, that an item's content keeps; 0 if unknown. */
    fun aspect(id: String, cellW: Float, cellH: Float): Float =
        natural[id]?.let { (w, h) -> if (w <= 0 || h <= 0 || cellW <= 0f) 0f else (w.toFloat() / h) * (cellH / cellW) } ?: 0f

    /** How far arranging has zoomed the page out (1 at rest). Handles and the action bar are scaled back up by it. */
    var zoom by androidx.compose.runtime.mutableFloatStateOf(1f)
    /**
     * True while an item picked up from the resting home screen is being carried. Arranging waits to zoom the page
     * out until it's put down: zooming under a still finger left the item trailing away from it.
     */
    var holdZoom by mutableStateOf(false)

    /** An item just added or picked up somewhere: home scrolls to its page once it's laid out there. */
    var reveal by mutableStateOf<String?>(null)

    /** The grid-size control is open: the grid shows, so a change can be seen. */
    var gridPanel by mutableStateOf(false)

    fun open(id: String? = null) { editing = true; selected = id; reveal = id }
    // holdZoom too: left set by a carry that never ended, the next arrange wouldn't zoom out, leaving the page under its bars.
    fun close() { editing = false; selected = null; dragged = null; resizing = null; holdZoom = false; gridPanel = false }
}

/** One widget, or a stack of them you swipe through. */
@Composable
private fun WidgetCell(cell: HomeCell, box: DpSize) {
    val ids = listOf(cell.widgetId) + cell.stack
    if (ids.size == 1) { OneWidget(cell.widgetId, box); return }
    val pager = rememberPagerState { ids.size }
    // Which widget is showing, so Setup and Unstack act on the one you're looking at.
    LaunchedEffect(pager.currentPage, ids) { stackShowing[cell.id] = ids[pager.currentPage.coerceIn(0, ids.lastIndex)] }
    Box(Modifier.fillMaxSize()) {
        HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = !LocalHomeEditing.current) { OneWidget(ids[it], box) }
        // On a small dark pill, so the dots read on a light widget as well as a dark one.
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).clip(CircleShape).background(Color.Black.copy(alpha = .28f)).padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(ids.size) { i -> Spacer(Modifier.size(5.dp).clip(CircleShape).background(Color.White.copy(alpha = if (pager.currentPage == i) .95f else .45f))) }
        }
    }
}

/** The widget each stack is showing, by the stack's id. */
private val stackShowing = androidx.compose.runtime.mutableStateMapOf<String, Int>()

/** Widget views on screen, so a dragged widget can carry a picture of itself instead of a placeholder. */
private val liveWidgets = HashMap<Int, java.lang.ref.WeakReference<android.view.View>>()

/** What a widget looks like right now, or null if it isn't laid out on screen. */
internal fun widgetSnapshot(id: Int): ImageBitmap? = liveWidgets[id]?.get()
    ?.takeIf { it.isAttachedToWindow && it.width > 0 && it.height > 0 }
    ?.let { runCatching { it.drawToBitmap().asImageBitmap() }.getOrNull() }

@Composable
private fun OneWidget(id: Int, box: DpSize) {
    val context = LocalContext.current
    val app = context.applicationContext as ZpicApp
    // Read again whenever apps change: a widget whose app was mid-update when this first ran comes back by itself.
    val installed by app.apps.apps.collectAsState()
    val info = remember(id, installed) { AppWidgetManager.getInstance(context).getAppWidgetInfo(id) }
    if (info == null) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), Alignment.Center) {
            Text("Widget unavailable", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        return
    }
    val smallest = remember(info) { info.spec(context).smallestContent() }
    AndroidView(
        factory = { c ->
            // The widget sits in a frame the size of its cell. When the cell is smaller than the widget can draw at,
            // the widget is laid out at a size it fits and scaled down into the cell, as Android's own launcher does:
            // squeezing it instead cut off its edges and rounded corners, and crushed its text.
            FrameLayout(c).apply {
                val widget = app.widgetHost.createView(c.applicationContext, id, info)
                widget.pivotX = 0f; widget.pivotY = 0f
                addView(widget, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
                liveWidgets[id] = java.lang.ref.WeakReference(this)
            }
        },
        update = { frame ->
            val view = frame.getChildAt(0) as AppWidgetHostView
            val d = frame.resources.displayMetrics.density
            // The host's margin stays: widgets made before Android 12 count on it to keep off their neighbours.
            val needW = smallest.first + view.paddingLeft + view.paddingRight
            val needH = smallest.second + view.paddingTop + view.paddingBottom
            val (k, w, h) = widgetFit(box.width.value * d, box.height.value * d, needW.toFloat(), needH.toFloat())
            // Each size sent wakes the widget's app to lay itself out again, so only a real change is sent.
            val key = Triple(box, w, h)
            if (view.getTag(R.id.widget_size) != key) {
                view.setTag(R.id.widget_size, key)
                view.layoutParams = FrameLayout.LayoutParams(w, h)
                view.scaleX = k; view.scaleY = k
                // The size the widget really has to draw in, in dp (Android takes the margin off itself). Android 12+
                // widgets pick their layout from this exact size; the old min/max form makes many choose a smaller one.
                val wd = w / d; val hd = h / d
                if (Build.VERSION.SDK_INT >= 31) view.updateAppWidgetSize(Bundle(), listOf(SizeF(wd, hd)))
                else { @Suppress("DEPRECATION") view.updateAppWidgetSize(Bundle(), wd.toInt(), hd.toInt(), wd.toInt(), hd.toInt()) }
            }
        },
        // No clip or frame of our own: widgets draw their own shape and background, exactly as their app designed them.
        modifier = Modifier.fillMaxSize(),
    )
}

/** The readable ink for a rectangle of the page (in page pixels), from the measured wallpaper; null if unknown. */
internal val LocalInkAt = staticCompositionLocalOf<(Rect) -> com.zpic.launcher.system.RegionInk?> { { null } }

/** How far an item's edge is from the screen's side, so the shelf can reach it: the page's margin and the item's own. */
internal val LocalShelfReach = staticCompositionLocalOf { 20.dp }

/**
 * How far home's shelves are joined to the screen's side, 0 to 1: 1 while the page is at rest, falling to 0 as soon as
 * it moves (and while arranging), so a join melts back into its shelf before the page slides. Read when drawing only.
 */
internal val LocalShelfMelt = staticCompositionLocalOf<() -> Float> { { 0f } }

/**
 * Whether something is moving home as a whole right now (a swipe pulling it, the app pages coming over it, its settle on
 * return): read in a derived state, so joined shelves melt back into plain pills the same way a page turn makes them,
 * rather than being pulled away from the screen's edge with a gap.
 */
internal val LocalHomeShifted = staticCompositionLocalOf<() -> Boolean> { { false } }

/** The space between home's grid and the sides of the screen. */
internal val HOME_SIDE_MARGIN = 16.dp

/**
 * Home's pages reach out over the side margins to the glass (each page pads itself back in): a page clips only at the
 * screen's sides, so a shelf joined to the edge draws within its own page and slides with it, never onto the next.
 */
private fun Modifier.pagesToTheGlass() = layout { m, c ->
    val e = HOME_SIDE_MARGIN.roundToPx()
    val wide = c.maxWidth + e * 2
    val p = m.measure(c.copy(minWidth = wide, maxWidth = wide))
    layout(c.maxWidth, p.height) { p.place(-e, 0) }
}

/** Quintic ease with no speed at either end, so a phase starts and stops without a kink. */
private fun smoother(x: Float): Float { val k = x.coerceIn(0f, 1f); return k * k * k * (k * (k * 6f - 15f) + 10f) }

/** How far a joined shelf has slid toward the screen's side at melt [t]: all the way by the time it's .6 joined. */
internal fun shelfSlide(reach: Float, t: Float): Float = reach * smoother(t / .6f)

/**
 * A shelf ([w] by [h] px where the grid puts it) joined to the screen's side [reach] px away, at melt [t] (0 to 1).
 * First the pill slides out until it touches the glass; then its end (or, upright, its side) spreads flat on the glass,
 * the corners there curving outward along the edge like a tab grown out of it. At 0 it's the plain pill; the free end
 * always stays round. Joined both ways (a shelf the full width), it stretches to both sides instead of sliding. [round]:
 * how round its corners are, as a share of its thickness (a half for a pill).
 */
internal fun joinedShelf(w: Float, h: Float, horizontal: Boolean, left: Boolean, right: Boolean, reach: Float, t: Float, round: Float = .5f): androidx.compose.ui.graphics.Path {
    val both = left && right
    val slide = shelfSlide(reach, t)
    val dx = if (both) 0f else if (left) -slide else slide
    val x0 = dx - if (both) slide else 0f
    val x1 = w + dx + if (both) slide else 0f
    val thick = if (horizontal) h else w
    // Its corners as round as its shape's: a pill's half its thickness, a squircle's or square's less.
    val r = thick * round.coerceIn(.08f, .5f)
    val body = androidx.compose.ui.graphics.Path().apply { addRoundRect(RoundRect(x0, 0f, x1, h, CornerRadius(r))) }
    // Starts before the slide has finished, so one motion runs into the next rather than stopping between them.
    val u = smoother((t - .4f) / .6f)
    if (u <= .001f || (!left && !right)) return body
    // The part on the glass: from the edge in to the middle of the round end, spreading from the middle as it joins.
    val half = (if (horizontal) r else h / 2f) * u
    val top = h / 2f - half; val bottom = h / 2f + half
    val f = (r * .85f * u).coerceAtLeast(.5f)
    val join = androidx.compose.ui.graphics.Path()
    fun arc(cx: Float, cy: Float, rad: Float, start: Float, sweep: Float) =
        join.arcTo(Rect(cx - rad, cy - rad, cx + rad, cy + rad), start, sweep, false)
    if (left) {
        val e = x0; val c = x0 + r
        join.moveTo(e, top - f); arc(e + f, top - f, f, 180f, -90f)
        join.lineTo(c, top); join.lineTo(c, bottom); join.lineTo(e + f, bottom)
        arc(e + f, bottom + f, f, 270f, -90f); join.close()
    }
    if (right) {
        val e = x1; val c = x1 - r
        join.moveTo(e, top - f); arc(e - f, top - f, f, 0f, 90f)
        join.lineTo(c, top); join.lineTo(c, bottom); join.lineTo(e - f, bottom)
        arc(e - f, bottom + f, f, 270f, 90f); join.close()
    }
    return androidx.compose.ui.graphics.Path.combine(androidx.compose.ui.graphics.PathOperation.Union, body, join)
}

/** Shelf taps go up to the home screen, which shows the notifications above everything else. */
internal val LocalShelfPeek = staticCompositionLocalOf<(AppEntry) -> Unit> { {} }

/** A count sitting on an icon's corner, with the digits optically centred in the circle. */
@Composable
internal fun CountBadge(count: Int, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val text = if (count > 9) "9+" else "$count"
    Box(
        modifier.height(18.dp).widthIn(min = 18.dp).clip(CircleShape).background(scheme.primary).padding(horizontal = 4.dp),
        Alignment.Center,
    ) {
        Text(
            text, color = scheme.onPrimary, fontSize = 10.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 1,
            // Default font padding and line height push small digits below the circle's centre.
            style = TextStyle(
                lineHeight = 10.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
            ),
        )
    }
}

/**
 * Apps with something waiting, inside the shelf's pill: icons [iconPx] across, [pitchPx] apart middle to middle, the row
 * (or column) centred, so the first and last sit centred in the pill's round ends.
 */
@Composable
private fun NotificationShelf(waiting: List<Pair<AppEntry, WaitingApp>>, s: Settings, colors: IconColors, horizontal: Boolean, onLaunch: Launch, iconPx: Float, pitchPx: Float) {
    val scheme = MaterialTheme.colorScheme
    val editing = LocalHomeEditing.current
    val peek = LocalShelfPeek.current
    val density = LocalDensity.current
    if (waiting.isEmpty() && !editing) return
    val ordered = if (s.shelfNewestFirst) waiting else waiting.reversed()
    val icon = with(density) { iconPx.toDp() }
    val gap = with(density) { (pitchPx - iconPx).coerceAtLeast(0f).toDp() }
    val content: @Composable () -> Unit = {
        if (waiting.isEmpty()) Text("Shelf", color = scheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(6.dp))
        ordered.take(if (horizontal) 6 else 5).forEach { (app, w) ->
            val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
            Box(Modifier.size(icon)) {
                AppIcon(
                    app, s, icon.value.toInt().coerceAtLeast(8), colors, named = true,
                    modifier = Modifier.align(Alignment.Center).onPlaced { coords[0] = it }.clickable(remember { MutableInteractionSource() }, null, enabled = !editing) {
                        if (s.shelfTap == ShelfTap.Peek) peek(app) else onLaunch(app, coords[0]?.toRect())
                    },
                )
                // On the icon's corner, in the room the round end leaves around it.
                if (w.count > 1) CountBadge(w.count, Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp))
            }
        }
    }
    if (horizontal) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) { content() }
    else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) { content() }
}

/** One app's notifications, read in place. Tap one to open it, or clear it. */
@Composable
internal fun NotificationPeek(app: AppEntry, w: WaitingApp, s: Settings, colors: IconColors, onLaunch: Launch, onClose: () -> Unit) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val appear by entrance(.9f, 1f)
    BackHandler(onBack = onClose)
    val notes = if (s.shelfNewestFirst) w.notes else w.notes.reversed()
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = .4f)).pointerInput(Unit) { detectTapGestures { onClose() } }
            // A swipe here is meant for this card: it mustn't reach home and open the app pages, or pull the shade, under it.
            .pointerInput(Unit) { detectDragGestures { change, _ -> change.consume() } }.padding(24.dp),
        Alignment.Center,
    ) {
        Surface(
            Modifier.fillMaxWidth().heightIn(max = 560.dp).graphicsLayer { scaleX = appear; scaleY = appear }.pointerInput(Unit) { detectTapGestures { } },
            shape = RoundedCornerShape(32.dp), color = scheme.surfaceContainerHigh.copy(alpha = if (s.surfaceStyle == com.zpic.launcher.data.SurfaceStyle.Blur) .84f else 1f),
        ) {
            Column(Modifier.padding(vertical = 20.dp)) {
                Row(Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app, s, 36, colors)
                    Text(app.label(s), Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    androidx.compose.material3.FilledTonalButton({ onLaunch(app, null); onClose() }) { Text("Open app") }
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    notes.forEach { n -> key(n.key) { NoteCard(n, app, s, onOpen = {
                        // Through the launch gate like any other way in: a distracting app, or one at its daily limit, gets
                        // its pause (and the open is counted). The notification itself opened it straight past both.
                        val day = com.zpic.launcher.data.LaunchGate.day()
                        if (com.zpic.launcher.data.LaunchGate.decide(s, app.key, day) != com.zpic.launcher.data.Gate.Open || !DotsService.open(context, n)) onLaunch(app, null)
                        else (context.applicationContext as com.zpic.launcher.ZpicApp).settings.update { com.zpic.launcher.data.LaunchGate.record(it, app.key, day, System.currentTimeMillis()) }
                        onClose()
                    }) } }
                }
                if (notes.size > 1) androidx.compose.material3.OutlinedButton({ notes.forEach { DotsService.dismiss(it.key) }; onClose() }, Modifier.align(Alignment.End).padding(end = 12.dp, top = 8.dp)) { Text("Clear all") }
            }
        }
    }
}

/**
 * One notification in the peek. Its text shows four lines; a longer one has a toggle that unfolds the rest in place,
 * the card growing smoothly to fit (and folding back the same way), instead of ending in "…". Tapping the card opens
 * the notification, as before.
 */
@Composable
private fun NoteCard(n: com.zpic.launcher.system.ShelfNote, app: AppEntry, s: Settings, onOpen: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var open by rememberSaveable(n.key) { mutableStateOf(false) }
    // Known once the text is laid out: whether four lines cut it short. Kept once true, so the toggle can fold it back.
    var long by remember(n.key, n.text) { mutableStateOf(false) }
    val turn by androidx.compose.animation.core.animateFloatAsState(if (open) 180f else 0f, androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "chevron")
    // Unfolded past the bottom of the list, it scrolls into view once it has grown, rather than open out of sight.
    val bring = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    LaunchedEffect(open) { if (open) { kotlinx.coroutines.delay(330); bring.bringIntoView() } }
    Row(
        Modifier.fillMaxWidth().bringIntoViewRequester(bring).clip(RoundedCornerShape(20.dp)).background(scheme.surfaceContainerHighest)
            .clickable(onClick = onOpen)
            // The card follows its text's height with an even, unhurried ease: no overshoot, nothing bouncing.
            .animateContentSize(androidx.compose.animation.core.tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(n.title.ifBlank { app.label(s) }, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleSmall, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(" · " + DateUtils.getRelativeTimeSpanString(n.time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1)
            }
            if (n.text.isNotBlank()) Text(
                n.text, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                maxLines = if (open) Int.MAX_VALUE else 4, overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (it.hasVisualOverflow) long = true },
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            IconButton({ DotsService.dismiss(n.key) }) { Icon(Icons.Outlined.Close, "Clear", Modifier.size(18.dp), tint = scheme.onSurfaceVariant) }
            if (long) IconButton({ open = !open }) {
                Icon(Icons.Outlined.ExpandMore, if (open) "Show less" else "Show all", Modifier.size(22.dp).graphicsLayer { rotationZ = turn }, tint = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun FolderTile(cell: HomeCell, apps: List<AppEntry>, s: Settings, ink: Color, colors: IconColors, icon: Int, onOpen: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val editing = LocalHomeEditing.current
    val inside = remember(cell.apps, apps) { cell.apps.mapNotNull { k -> apps.firstOrNull { it.key == k } }.take(4) }
    val mini = (icon * .38f).toInt().coerceAtLeast(14)
    Column(
        Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, enabled = !editing, onClick = onOpen),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(icon.dp).clip(RoundedCornerShape(icon.dp * .3f)).background(cell.bg?.let { Color(it) } ?: scheme.surfaceContainerHigh.copy(alpha = .86f)), Alignment.Center) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                inside.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { row.forEach { AppIcon(it, s, mini, colors) } }
                }
            }
        }
        if (s.homeLabels) Text(cell.title, Modifier.padding(top = 4.dp), style = inkStyle(ink).copy(fontSize = s.homeLabelSize.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CellContent(
    cell: HomeCell, box: DpSize, apps: List<AppEntry>, s: Settings, dots: Set<String>, waiting: List<Pair<AppEntry, WaitingApp>>, ink: Color,
    colors: IconColors, resumeTick: Int, icon: Int, onLaunch: Launch, onMenu: (AppEntry) -> Unit, onFolder: (HomeCell) -> Unit,
    onNatural: ((Int, Int) -> Unit)? = null,
) {
    val editing = LocalHomeEditing.current
    when (cell.kind) {
        HomeKind.Clock -> {
            // A wide cell reads better on one line, so the clock reflows instead of floating in space.
            // The clock re-lays itself out for its frame: stacked in a tall one, on one line in a wide one, so
            // stretching either edge makes the digits bigger instead of leaving empty space beside them.
            // Only the default designs switch (an Outline or Bold hour stays what was chosen), and only when the frame
            // clearly suits the other: a stacked clock in a wide strip, an inline one in a tall column.
            val plain = s.clockDesign() == clockDesigns[s.clock]?.firstOrNull()
            val wide = box.width > box.height * 2f
            val tall = box.height > box.width * 1.5f
            val face = when {
                wide && plain && s.clock == ClockStyle.Stacked -> s.copy(clock = ClockStyle.Inline)
                tall && plain && s.clock == ClockStyle.Inline -> s.copy(clock = ClockStyle.Stacked)
                box.width > box.height * 1.4f && s.clock == ClockStyle.Analog -> s.copy(showDate = false, showAlarm = false, showBattery = false)
                else -> s
            }
            // Only the time adapts to the frame; the date and other lines keep their size (the small clock stays small).
            ClockFace(face, ink, resumeTick, s.clockAlignment().horizontal(), frame = box, onNatural = onNatural)
        }
        HomeKind.Intention -> if (s.intention.isNotBlank()) FitBox(maxScale = 2f, alignX = alignOf(s.align), wrap = true) { Intention(s, ink) }
        else if (editing) Text("Today's intention. Tap Edit to write it", color = ink.copy(alpha = .7f), fontSize = 13.sp)
        HomeKind.Pins -> PinnedApps(apps, s, dots, ink, colors, box, onLaunch)
        HomeKind.Widget -> WidgetCell(cell, box)
        HomeKind.App -> apps.firstOrNull { it.key == cell.app }?.let { a ->
            // Its own icon colour: the background of tonal, surface and two-tone icons, the symbol of glyph-only ones.
            val own = remember(colors, cell.bg) { cell.bg?.let { b -> appIconColors(colors, b) } ?: colors }
            SingleApp(a, s, s.dots && a.dotKey in dots, ink, own, icon, onLaunch, s.appDouble[a.key]?.let { k -> apps.firstOrNull { it.key == k } })
        }
        in com.zpic.launcher.data.ZPIC_WIDGETS -> BuiltInWidget(cell, box, ink, s, resumeTick = resumeTick)
        HomeKind.Folder -> FolderTile(cell, apps, s, ink, colors, icon) { onFolder(cell) }
        HomeKind.Shelf -> {
            // A wide cell gets a row; the alignment runs along whichever way the shelf grows.
            val horizontal = shelfHorizontal(s, box.width.value, box.height.value)
            // Only as big as what's waiting: one app is a small pill against its edge, more grow it along the strip.
            // While arranging, the whole strip shows, so it can be found and sized.
            if (waiting.isNotEmpty() || editing) {
                val density = LocalDensity.current
                val layout = with(density) { shelfLayout(box.width.toPx(), box.height.toPx(), if (editing && waiting.isEmpty()) 0 else waiting.size, horizontal, alignOf(s.shelfAlign), density.density) }
                val pill = layout.pill
                // Grows and shrinks with a spring as notifications come and go.
                val motion = LocalMotion.current
                val w by androidx.compose.animation.core.animateFloatAsState(pill.width, motion.layout(), label = "shelfW")
                val h by androidx.compose.animation.core.animateFloatAsState(pill.height, motion.layout(), label = "shelfH")
                val x by androidx.compose.animation.core.animateFloatAsState(pill.left, motion.layout(), label = "shelfX")
                val y by androidx.compose.animation.core.animateFloatAsState(pill.top, motion.layout(), label = "shelfY")
                // Against the left or right side of home, the shelf reaches the screen's edge and flows into it there: a
                // flat side on the glass, the corners where it meets curving outward along the edge. Not while arranging,
                // where it shows as it sits on the grid.
                val cols = s.homeColumns
                val bodyW = with(density) { box.width.toPx() }
                val joinLeft = s.shelfJoinEdge && !editing && cell.col == 0 && pill.left < 1f
                val joinRight = s.shelfJoinEdge && !editing && cell.col + cell.spanX >= cols && pill.right > bodyW - 1f
                val fill = cell.bg?.let { Color(it) } ?: tonalSurface(MaterialTheme.colorScheme)
                val reach = with(density) { LocalShelfReach.current.toPx() }
                val melt = LocalShelfMelt.current
                val joined = joinLeft || joinRight
                val shape = s.shelfShape ?: s.iconShape
                Box(Modifier.fillMaxSize()) {
                    Box(
                        Modifier.absoluteOffset { IntOffset(x.roundToInt(), y.roundToInt()) }.size(with(density) { w.toDp() }, with(density) { h.toDp() })
                            // Joined, the shelf draws past its own bounds out to the glass (its page reaches the screen's
                            // side, see pagesToTheGlass), and its icons slide with it toward the edge.
                            .then(
                                if (joined) Modifier.drawBehind { drawPath(joinedShelf(size.width, size.height, horizontal, joinLeft, joinRight, reach, melt(), shape.joinRound), fill) }
                                    .graphicsLayer { translationX = if (joinLeft && joinRight) 0f else shelfSlide(reach, melt()) * if (joinLeft) -1f else 1f }
                                else Modifier.clip(ShelfShape(shape, (if (editing && waiting.isEmpty()) 0 else waiting.size).coerceAtMost(if (horizontal) 6 else 5), horizontal)).background(fill),
                            ),
                    ) {
                        NotificationShelf(waiting, s, colors, horizontal, onLaunch, layout.icon, layout.pitch)
                    }
                }
            }
        }
        else -> Unit
    }
}

/**
 * The smallest one of Zpic's own items can be, in fine cells. Zpic's widgets have no minimum: each lays itself out
 * for whatever it's given, down to a single half-space, so they fill any gap. Only the clock and the pinned list,
 * which scale their text, need two apps' width. Android widgets bring their own limits.
 */
internal fun builtInMinimum(cell: HomeCell, cols: Int, rows: Int): Pair<Int, Int> {
    val ax = appSpanX(cols); val ay = appSpanY(rows)
    // The shelf, too: a one-row strip of it is exactly what a five-column home wants.
    if (cell.kind.isBuiltInWidget || cell.kind == HomeKind.Shelf) return 1 to 1
    val (w, h) = when (cell.kind) {
        HomeKind.Clock, HomeKind.Pins -> 2 to 1
        // One line of text is enough for an intention, so its height is a single fine row.
        HomeKind.Intention -> return (ax * 2).coerceAtMost(cols) to 1
        else -> 1 to 1
    }
    return (ax * w).coerceAtMost(cols) to (ay * h).coerceAtMost(rows)
}

/** How a selected item may be resized: Android widgets by what they declare, the rest by what they can draw at. */
private fun limitsFor(sel: HomeCell, editor: HomeEditor, context: Context, cwPx: Float, chPx: Float, cols: Int, rows: Int, s: Settings): SpanLimits {
    if (sel.kind == HomeKind.Widget) return widgetLimits(AppWidgetManager.getInstance(context).getAppWidgetInfo(sel.widgetId)?.spec(context), cwPx, chPx, cols, rows, sel)
    val (minX, minY) = builtInMinimum(sel, cols, rows)
    // Content that scales to fit its frame resizes in its own shape on a corner; anything that lays itself out is free.
    return SpanLimits(minX = minX, minY = minY, aspect = if (sel.kind.scalesToFit(s)) editor.aspect(sel.id, cwPx, chPx) else 0f)
}

/** Items whose content scales evenly to fit its frame, so their frame should keep the content's shape: the clock, unless it fills its frame. */
internal fun HomeKind.scalesToFit(s: Settings) = this == HomeKind.Clock && s.clockFit == com.zpic.launcher.data.ClockFit.Shape

/** Whether a shelf of this size lays its apps out in a row. */
internal fun shelfHorizontal(s: Settings, w: Float, h: Float) = when (s.shelfLayout) {
    com.zpic.launcher.data.ShelfLayout.Row -> true
    com.zpic.launcher.data.ShelfLayout.Column -> false
    com.zpic.launcher.data.ShelfLayout.Auto -> w > h
}

/** Where the shelf's pill sits in its cell (px), how big its icons are and how far apart their middles are. */
internal data class ShelfGeometry(val pill: Rect, val icon: Float, val pitch: Float)

/**
 * The shelf in its cell of [w] by [h] px: a pill the full thickness of the strip and just long enough for [count] apps
 * (the whole strip for 0, while arranging), placed along it by [align] (0 start, 1 end). Its ends reach a
 * half-thickness past the first and last icons' middles, so those sit centred in the round ends: with a fixed margin
 * instead, icons in a thick shelf were crowded into its curves. Icons grow with the strip, up to 56 dp, and close up
 * (then shrink) only when there's no length left.
 */
internal fun shelfLayout(w: Float, h: Float, count: Int, horizontal: Boolean, align: Float, density: Float): ShelfGeometry {
    val cross = if (horizontal) h else w
    val long = if (horizontal) w else h
    val shown = count.coerceAtMost(if (horizontal) 6 else 5)
    val thick = minOf(cross, long)
    var icon = minOf(thick * .6f, 56f * density).coerceAtLeast(minOf(16f * density, thick * .8f))
    var pitch = icon + 14f * density
    if (shown > 1) {
        val most = (long - thick) / (shown - 1)
        if (pitch > most) { pitch = most.coerceAtLeast(0f); icon = minOf(icon, (pitch - 4f * density).coerceAtLeast(8f * density)) }
    }
    val length = if (shown == 0) long else ((shown - 1) * pitch + thick).coerceIn(thick, long)
    val start = (long - length) * align
    val pill = if (horizontal) Rect(start, 0f, start + length, h) else Rect(0f, start, w, start + length)
    return ShelfGeometry(pill, icon, pitch)
}

/** Where the shelf's pill sits in its cell of [w] by [h] px (see [shelfLayout]). */
internal fun shelfPill(w: Float, h: Float, count: Int, horizontal: Boolean, align: Float, density: Float): Rect =
    shelfLayout(w, h, count, horizontal, align, density).pill

internal fun alignOf(a: HomeAlign) = when (a) {
    HomeAlign.Start -> 0f
    HomeAlign.Center -> .5f
    HomeAlign.End -> 1f
}


/** Handles a selected item can be pulled by: the four edges (one axis each), then the four corners (both). */
private val edges = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1, -1 to -1, 1 to -1, -1 to 1, 1 to 1)

/**
 * The selection's resize handles, drawn over the whole page so they're never clipped by the item.
 * Each grab area stays where the drag started while the visible handle follows the new edge: a target
 * that moved under the finger would feed its own movement back into the drag and make the size jitter.
 */
@Composable
private fun ResizeFrame(
    saved: HomeCell, items: List<HomeCell>, cw: Float, ch: Float, pageW: Float, pageH: Float, cols: Int, rows: Int,
    limits: SpanLimits, editor: HomeEditor, onCommit: (HomeCell) -> Unit, onTapAt: (Offset) -> Unit, limitsNow: () -> SpanLimits,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    val latestItems by rememberUpdatedState(items)
    val latestCell by rememberUpdatedState(saved)
    val latestLimitsNow by rememberUpdatedState(limitsNow)
    val shown = editor.resizing?.takeIf { it.id == saved.id } ?: saved
    // A pull asking for more than fits: said on the size chip, so a resize that stops isn't taken for one that's stuck.
    var blocked by remember { mutableStateOf(false) }
    // The page is drawn zoomed out while arranging; handles are scaled back up so they stay finger-sized.
    val inv = 1f / editor.zoom.coerceIn(.4f, 1f)
    val half = with(density) { 24.dp.toPx() } * inv
    fun anchor(c: HomeCell, sx: Int, sy: Int, inset: Float = half): Offset {
        val l = c.col * cw; val t = c.row * ch; val r = (c.col + c.spanX) * cw; val b = (c.row + c.spanY) * ch
        val x = when (sx) { -1 -> l; 1 -> r; else -> (l + r) / 2 }
        val y = when (sy) { -1 -> t; 1 -> b; else -> (t + b) / 2 }
        // Kept a finger's width inside the page, so a handle at the edge is still fully grabbable.
        return Offset(x.coerceIn(inset, (pageW - inset).coerceAtLeast(inset)), y.coerceIn(inset, (pageH - inset).coerceAtLeast(inset)))
    }
    // Edges stretch one way; corners resize both, and keep a clock's shape while doing it.
    edges.filter { (sx, sy) -> (sx == 0 || limits.canX) && (sy == 0 || limits.canY) }.forEach { (sx, sy) ->
        // The visible handle sits on the real edge; only its grab area is pulled inside the page.
        val knob = anchor(shown, sx, sy, inset = with(density) { 6.dp.toPx() } * inv)
        val vertical = sx != 0 && sy == 0
        val corner = sx != 0 && sy != 0
        Box(Modifier.offset { IntOffset((knob.x - half).roundToInt(), (knob.y - half).roundToInt()) }.size(48.dp * inv), Alignment.Center) {
            Box(
                Modifier.size((if (corner) 16.dp else if (vertical) 10.dp else 40.dp) * inv, (if (corner) 16.dp else if (vertical) 40.dp else 10.dp) * inv)
                    .shadow(3.dp, CircleShape).clip(CircleShape).background(Color.White).border(2.dp, scheme.primary, CircleShape),
            )
        }
        // On a small item the four grab areas would cover all of it, leaving nothing to move it by; there they sit
        // mostly outside the edge instead.
        val small = corner || (if (sx != 0) saved.spanX * cw < half * 4 else saved.spanY * ch < half * 4)
        val grab = anchor(saved, sx, sy).let { if (small) Offset(it.x + sx * half * .9f, it.y + sy * half * .9f) else it }
        Box(
            Modifier.offset { IntOffset((grab.x - half).roundToInt(), (grab.y - half).roundToInt()) }.size(48.dp * inv)
                // A tap on a handle's grab area, which can sit over a neighbour, still reaches what's under it.
                .pointerInput(grab) { detectTapGestures { p -> onTapAt(Offset(grab.x - half + p.x, grab.y - half + p.y)) } }
                .pointerInput(saved.id, sx, sy, cw, ch) {
                    var dx = 0f; var dy = 0f
                    var base = latestCell
                    var dragLimits = limits
                    // However the drag ends, even by this being cancelled under it, the resize ends with it: left set, the
                    // pages couldn't be swiped and the item stayed half-resized.
                    try { detectDragGestures(
                        onDragStart = { dx = 0f; dy = 0f; blocked = false; base = latestCell; dragLimits = latestLimitsNow(); editor.resizing = latestCell; haptics?.tick() },
                        onDragEnd = { editor.resizing?.let(onCommit); editor.resizing = null; blocked = false; haptics?.confirm() },
                        onDragCancel = { editor.resizing = null; blocked = false },
                    ) { change, delta ->
                        change.consume()
                        dx += delta.x; dy += delta.y
                        val tx = (dx / cw).roundToInt(); val ty = (dy / ch).roundToInt()
                        // A pull past what fits lands on the largest change that does, each direction on its own: a corner
                        // blocked one way still resizes the other way, and a fast pull isn't ignored.
                        var next: HomeCell? = null; var best = -1
                        for (bx in 0..kotlin.math.abs(tx)) for (by in 0..kotlin.math.abs(ty)) {
                            if (bx + by <= best) continue
                            resizedCell(latestItems, base, Integer.signum(tx) * bx, Integer.signum(ty) * by, sx, sy, cols, rows, dragLimits)?.let { next = it; best = bx + by }
                        }
                        if (next != null && next != editor.resizing) { haptics?.tick(); editor.resizing = next }
                        val stopped = best < kotlin.math.abs(tx) + kotlin.math.abs(ty)
                        if (stopped && !blocked) haptics?.confirm()
                        blocked = stopped
                    } } finally { if (editor.resizing?.id == saved.id) editor.resizing = null; blocked = false }
                },
        )
    }
    // The size while resizing, so you can match two items without counting dots.
    if (editor.resizing?.id == saved.id) {
        val top = shown.row * ch
        val chipH = with(density) { 36.dp.toPx() }
        val y = if (top - chipH - half > 0f) top - chipH - half / 2 else (shown.row + shown.spanY) * ch + half / 2
        val mid = (shown.col + shown.spanX / 2f) * cw
        // Centred over the item but kept inside the page, so a long label at an edge isn't cut off.
        Box(Modifier.layout { m, c ->
            val p = m.measure(androidx.compose.ui.unit.Constraints(maxWidth = c.maxWidth))
            layout(c.maxWidth, c.maxHeight.takeIf { it != androidx.compose.ui.unit.Constraints.Infinity } ?: p.height) {
                p.place((mid - p.width / 2f).coerceIn(0f, (pageW - p.width).coerceAtLeast(0f)).roundToInt(), y.roundToInt())
            }
        }) {
            Surface(shape = CircleShape, color = if (blocked) scheme.errorContainer else scheme.inverseSurface, shadowElevation = 6.dp) {
                Text(
                    spanLabel(shown.spanX, shown.spanY, cols, rows) + if (blocked) " · no more room" else "",
                    Modifier.padding(horizontal = 14.dp, vertical = 8.dp), color = if (blocked) scheme.onErrorContainer else scheme.inverseOnSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun ContextPill(actions: List<Triple<ImageVector, String, () -> Unit>>) {
    val haptics = LocalHaptics.current
    // Labels when they fit; icons alone (still named for TalkBack) when they don't, so no label is ever cut off at the
    // edge, as "Remove" was beside a folder on a narrow page. Scrolling sideways stays as the last resort.
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints {
    val labelled = remember(actions.map { it.second }, density) {
        with(density) { actions.sumOf { (_, label, _) -> measurer.measure(label, androidx.compose.ui.text.TextStyle(fontSize = 13.sp)).size.width.toDp().value.toDouble() + 12 + 12 + 18 + 6 }.dp } + 12.dp + 16.dp
    }
    val compact = actions.size >= 4 || (constraints.hasBoundedWidth && labelled > maxWidth)
    Surface(Modifier.padding(horizontal = 8.dp), shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest, shadowElevation = 8.dp) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            actions.forEach { (icon, label, run) ->
                Row(
                    Modifier.clip(CircleShape).clickable(onClickLabel = label) { haptics?.tick(); run() }.padding(horizontal = if (compact) 11.dp else 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, label.takeIf { compact }, Modifier.size(if (compact) 20.dp else 18.dp), tint = MaterialTheme.colorScheme.onSurface)
                    if (!compact) {
                        Spacer(Modifier.size(6.dp))
                        CappedText { Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 1) }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun PageCanvas(
    page: Int, items: List<HomeCell>, editor: HomeEditor, apps: List<AppEntry>, s: Settings, dots: Set<String>, waiting: List<Pair<AppEntry, WaitingApp>>,
    ink: Color, colors: IconColors, resumeTick: Int, onLaunch: Launch, onMenu: (AppEntry) -> Unit, onFolder: (HomeCell) -> Unit,
    onCommit: (HomeCell) -> Unit, onDrop: (HomeCell) -> Unit, pillFor: (HomeCell) -> List<Triple<ImageVector, String, () -> Unit>>,
) {
    val motion = LocalMotion.current
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cwPx = constraints.maxWidth.toFloat() / s.homeColumns
        val chPx = constraints.maxHeight.toFloat() / s.homeRows
        val cw = with(density) { cwPx.toDp() }; val ch = with(density) { chPx.toDp() }
        val live = editor.dragged
        // The grid, shown only while you're doing something: an item picked, moved or resized, or the grid's size open.
        // Left idle, arranging shows the home screen as it is, with nothing drawn over the wallpaper. Each app space
        // (the columns and rows in Settings, one app each) is a faint slot, fainter still while an item is only picked;
        // while something moves or resizes, dots mark the half steps a widget can also take. In the page's text
        // colour, so it reads on any wallpaper.
        val guiding = editor.editing && (live != null || editor.resizing != null)
        val picked = editor.editing && (editor.selected != null || editor.gridPanel)
        val slotsState = animateFloatAsState(if (guiding) 1f else if (picked) .6f else 0f, motion.effects(), label = "slots")
        val stepsState = animateFloatAsState(if (guiding) 1f else 0f, motion.effects(), label = "steps")
        val ax = appSpanX(s.homeColumns); val ay = appSpanY(s.homeRows)
        Canvas(Modifier.fillMaxSize()) {
            val slots = slotsState.value
            if (slots <= 0f) return@Canvas
            val inset = 5.dp.toPx(); val r = 14.dp.toPx(); val line = 1.dp.toPx()
            val sw = ax * cwPx; val sh = ay * chPx
            for (c in 0 until s.homeColumns / ax) for (row in 0 until s.homeRows / ay) {
                val tl = Offset(c * sw + inset, row * sh + inset)
                val size = androidx.compose.ui.geometry.Size(sw - inset * 2, sh - inset * 2)
                drawRoundRect(ink.copy(alpha = .05f * slots), tl, size, androidx.compose.ui.geometry.CornerRadius(r))
                drawRoundRect(ink.copy(alpha = .18f * slots), tl, size, androidx.compose.ui.geometry.CornerRadius(r), style = androidx.compose.ui.graphics.drawscope.Stroke(line))
            }
            val steps = stepsState.value
            if (steps > 0f) for (c in 1 until s.homeColumns) for (row in 1 until s.homeRows) {
                drawCircle(ink.copy(alpha = .6f * steps), 1.6.dp.toPx(), Offset(c * cwPx, row * chPx))
            }
        }
        // Where the item will land, shown while dragging so a drop is never a surprise.
        if (live != null && editor.dragPage == page) {
            val wantC = ((live.col * cwPx + editor.dragOffset.x) / cwPx).roundToInt()
            val wantR = ((live.row * chPx + editor.dragOffset.y) / chPx).roundToInt()
            // Asks the real drop logic, so the preview can't disagree with where the item lands.
            val landed = remember(wantC, wantR, page, items) {
                val probe = snappedDrop(items, live.copy(page = page, col = wantC, row = wantR), s.homeColumns, s.homeRows)
                drop(items, probe, s.homeColumns, s.homeRows).firstOrNull { it.id == live.id }
            }
            val tc = landed?.col ?: wantC.coerceIn(0, s.homeColumns - live.spanX)
            val tr = landed?.row ?: wantR.coerceIn(0, s.homeRows - live.spanY)
            val at by animateIntOffsetAsState(IntOffset((tc * cwPx).roundToInt(), (tr * chPx).roundToInt()), motion.settle(), label = "target")
            val merging = remember(wantC, wantR, page, items) { mergeTarget(items, live.copy(page = page, col = wantC, row = wantR), s.homeColumns, s.homeRows) }
            if (merging != null) {
                // A drop here joins what's underneath, so that is what's marked, with what will happen.
                val label = when { live.kind == HomeKind.Widget -> "Stack"; merging.kind == HomeKind.Folder -> "Add to folder"; else -> "Make folder" }
                Box(
                    Modifier.offset { IntOffset((merging.col * cwPx).roundToInt(), (merging.row * chPx).roundToInt()) }.size(cw * merging.spanX, ch * merging.spanY)
                        .padding(2.dp).border(3.dp, scheme.primary, RoundedCornerShape(20.dp)),
                    Alignment.TopCenter,
                ) {
                    // Wider than a small target if it needs to be, so the label is never cut to a word.
                    Surface(Modifier.padding(top = 4.dp).wrapContentWidth(unbounded = true), shape = CircleShape, color = scheme.primary) {
                        Text(label, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), color = scheme.onPrimary, fontSize = 12.sp, maxLines = 1)
                    }
                }
            } else Box(Modifier.offset { at }.size(cw * live.spanX, ch * live.spanY).padding(4.dp).clip(RoundedCornerShape(20.dp)).background(scheme.primaryContainer.copy(alpha = .4f)))
        }
        items.filter { it.page == page }.forEach { base ->
        // Keyed by id: when an item before it goes, each one keeps its own state, and a widget keeps its live view.
        key(base.id) {
            val cell = if (editor.resizing?.id == base.id) editor.resizing!! else base
            val selected = editor.selected == base.id
            val isDragged = live?.id == base.id
            // Items sit exactly in their cells. Only the one being resized glides between grid steps, with no
            // overshoot: animating every item here is what once made the page bounce on every move.
            val resizingMe = editor.resizing?.id == base.id
            val target = IntOffset((cell.col * cwPx).roundToInt(), (cell.row * chPx).roundToInt())
            val targetSize = androidx.compose.ui.unit.IntSize((cell.spanX * cwPx).roundToInt(), (cell.spanY * chPx).roundToInt())
            val at by animateIntOffsetAsState(target, if (resizingMe && !motion.reduced) motion.settle() else androidx.compose.animation.core.snap(), label = "at")
            val sizePx by androidx.compose.animation.core.animateIntSizeAsState(targetSize, if (resizingMe && !motion.reduced) motion.settle() else androidx.compose.animation.core.snap(), label = "size")
            val size = with(density) { DpSize(sizePx.width.toDp(), sizePx.height.toDp()) }
            val grabbed by rememberUpdatedState(base)
            Box(
                Modifier.offset { at }.size(size)
                    .graphicsLayer { alpha = if (isDragged) 0f else 1f }
                    .then(
                        if (s.lockLayout) Modifier else Modifier.pointerInput(base.id, cwPx, chPx) {
                            var moved = false
                            var mine = false
                            // Ended however the carry ends, even by this handler being cancelled mid-drag (the item left
                            // its page, home recomposed): a lifted item left set stayed invisible and froze the pages.
                            try { detectDragGesturesAfterLongPress(
                                onDragStart = { at ->
                                    // Already arranging: the overlay owns this touch, and two owners would double every move.
                                    mine = !editor.editing
                                    if (!mine) return@detectDragGesturesAfterLongPress
                                    haptics?.longPress(); moved = false
                                    editor.holdZoom = true
                                    editor.open(grabbed.id); editor.dragged = grabbed; editor.dragOffset = Offset.Zero; editor.dragPage = grabbed.page; editor.grabX = at.x
                                },
                                onDragEnd = {
                                    if (!mine) return@detectDragGesturesAfterLongPress
                                    val d = editor.dragged
                                    if (d != null && moved) onDrop(d.copy(page = editor.dragPage, col = ((d.col * cwPx + editor.dragOffset.x) / cwPx).roundToInt(), row = ((d.row * chPx + editor.dragOffset.y) / chPx).roundToInt()))
                                    editor.dragged = null; editor.holdZoom = false
                                },
                                onDragCancel = { if (mine) { editor.dragged = null; editor.holdZoom = false } },
                            ) { change, delta ->
                                if (!mine) return@detectDragGesturesAfterLongPress
                                change.consume()
                                if (delta.getDistance() > 0f) moved = true
                                editor.dragOffset += delta
                            } } finally { if (mine && editor.dragged?.id == base.id) { editor.dragged = null; editor.holdZoom = false } }
                        },
                    ),
            ) {
                // Text-like items get a little inset, so they never touch the page edge or sit under the resize handles.
                val inset = cell.kind in setOf(HomeKind.Clock, HomeKind.Pins, HomeKind.Intention)
                val pad = if (inset) DpSize(10.dp, 6.dp) else if (cell.kind.isBuiltInWidget || cell.kind == HomeKind.Shelf) DpSize(4.dp, 4.dp) else DpSize(0.dp, 0.dp)
                // Text sitting straight on the wallpaper takes its colour from the wallpaper right behind it, and a
                // soft shade when even the better colour isn't readable enough there (busy or mid-tone areas).
                // Items with nothing to show yet (no pinned apps, no intention) get no shade either.
                val empty = (cell.kind == HomeKind.Pins && s.favorites.isEmpty()) || (cell.kind == HomeKind.Intention && s.intention.isBlank())
                val onWallpaper = !empty && (cell.kind in setOf(HomeKind.Clock, HomeKind.Pins, HomeKind.Intention) || (cell.kind.isBuiltInWidget && cell.currentLook(s.baseWidgetLook()) == WidgetLook.Clear))
                val region = if (onWallpaper) LocalInkAt.current(Rect(at.x.toFloat(), at.y.toFloat(), at.x + cell.spanX * cwPx, at.y + cell.spanY * chPx)) else null
                // An item's own text colour, when it has one, wins over the colour picked for the wallpaper behind it.
                val itemInk = cell.tint?.let { Color(it) } ?: s.homeTextColor?.let { Color(it) } ?: region?.ink ?: ink
                val protectState = animateFloatAsState(region?.protect ?: 0f, motion.effects(), label = "protect")
                Canvas(Modifier.matchParentSize()) {
                    val protect = protectState.value
                    if (protect <= .02f) return@Canvas
                    val shade = if (itemInk.luminance() > .5f) Color.Black else Color.White
                    val a = .42f * protect
                    val area = this.size
                    // Fades out inside the item's own edges: drawn larger, the shade was cut off at them in a hard line.
                    scale(area.width / area.height.coerceAtLeast(1f), 1f) {
                        drawCircle(Brush.radialGradient(0f to shade.copy(alpha = a), .55f to shade.copy(alpha = a * .7f), 1f to Color.Transparent, center = center, radius = area.height * .5f), area.height * .5f)
                    }
                }
                Box(Modifier.padding(horizontal = pad.width, vertical = pad.height)) {
                    // The grid is placed left to right in every language; what's in each item reads in the phone's own direction.
                    CompositionLocalProvider(LocalLayoutDirection provides LocalContentDirection.current, LocalShelfReach provides (HOME_SIDE_MARGIN + pad.width)) {
                        if (cell.kind.isBuiltInWidget) CappedText { CellContent(cell, DpSize(size.width - pad.width * 2, size.height - pad.height * 2), apps, s, dots, waiting, itemInk, colors, resumeTick, homeIconSize(s, cell.spanX, cell.spanY, cw, ch), onLaunch, onMenu, onFolder) { w, h -> editor.natural[cell.id] = w to h } }
                        else CellContent(cell, DpSize(size.width - pad.width * 2, size.height - pad.height * 2), apps, s, dots, waiting, itemInk, colors, resumeTick, homeIconSize(s, cell.spanX, cell.spanY, cw, ch), onLaunch, onMenu, onFolder) { w, h -> editor.natural[cell.id] = w to h }
                    }
                }
                if (editor.editing) {
                    // Launcher items show their bounds only while something is being arranged, with the grid: left
                    // idle, the page looks just as home does. Widgets already show their own edges, so they get
                    // nothing on top beyond the selected frame.
                    val frame = RoundedCornerShape(16.dp)
                    val widget = cell.kind == HomeKind.Widget
                    Box(
                        Modifier.matchParentSize().padding(2.dp).clip(frame)
                            .then(
                                when {
                                    selected -> Modifier.border(2.dp, scheme.primary, frame).then(if (widget) Modifier else Modifier.background(scheme.primary.copy(alpha = .14f)))
                                    widget -> Modifier
                                    // In the page's text colour, so the outline shows on a light wallpaper as well as a dark one.
                                    else -> Modifier.drawBehind {
                                        val k = slotsState.value
                                        if (k > 0f) {
                                            val r = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()); val w = 1.dp.toPx()
                                            drawRoundRect(ink.copy(alpha = .07f * k), cornerRadius = r)
                                            drawRoundRect(ink.copy(alpha = .32f * k), Offset(w / 2, w / 2), androidx.compose.ui.geometry.Size(this.size.width - w, this.size.height - w), r, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
                                        }
                                    }
                                },
                            )
                            .pointerInput(base.id) { detectTapGestures { haptics?.tick(); editor.selected = if (editor.selected == base.id) null else base.id } }
                            .pointerInput(base.id, cwPx, chPx, s.lockLayout) {
                                if (s.lockLayout) return@pointerInput
                                // The selected item moves at a touch. Others wait for a short hold, so a swipe that starts
                                // on top of an item still turns the page. Decided per touch, from whether it's selected
                                // then: picking an item up selects it, and that mustn't restart (and so cancel) the drag.
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val now = editor.selected == grabbed.id
                                    var first = Offset.Zero
                                    val go = if (now) awaitTouchSlopOrCancellation(down.id) { c, over -> c.consume(); first = over }
                                    else awaitLongPressOrCancellation(down.id)
                                    if (go == null) return@awaitEachGesture
                                    editor.selected = grabbed.id; editor.dragged = grabbed; editor.dragOffset = first; editor.dragPage = grabbed.page; editor.grabX = down.position.x
                                    if (now) haptics?.tick() else haptics?.longPress()
                                    try {
                                        val finished = drag(go.id) { c -> editor.dragOffset += c.positionChange(); c.consume() }
                                        val d = editor.dragged
                                        if (finished && d != null) {
                                            onDrop(d.copy(page = editor.dragPage, col = ((d.col * cwPx + editor.dragOffset.x) / cwPx).roundToInt(), row = ((d.row * chPx + editor.dragOffset.y) / chPx).roundToInt()))
                                            haptics?.confirm()
                                        }
                                    } finally {
                                        // Also when cancelled mid-drag, so a lifted item is never left hanging.
                                        if (editor.dragged?.id == base.id) editor.dragged = null
                                    }
                                }
                            },
                    )
                }
            }
                }
        }
        // An empty page while arranging says what to do with it, rather than show nothing at all.
        if (editor.editing && live == null && items.none { it.page == page }) Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
            Text(
                "This page is empty.\nAdd apps or widgets with the buttons below, or drag something here.",
                color = ink.copy(alpha = .85f), fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        // The action pill sits by the item, above it unless it's at the top of the page.
        val sel = items.firstOrNull { it.id == editor.selected && it.page == page }
        if (sel != null && live == null && editor.editing && sel.resizable && !s.lockLayout) {
            // Keyed on the style too: a new style can need more room. The clock's shape is read again as each drag
            // starts, since its face may have just switched between one line and two.
            val limits = remember(sel.id, sel.widgetId, sel.style, sel.spanX, sel.spanY, cwPx, chPx, s.homeColumns, s.homeRows) {
                limitsFor(sel, editor, context, cwPx, chPx, s.homeColumns, s.homeRows, s)
            }
            ResizeFrame(
                sel, items, cwPx, chPx, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), s.homeColumns, s.homeRows, limits, editor, onCommit,
                onTapAt = { p ->
                    editor.selected = items.firstOrNull { it.page == page && p.x >= it.col * cwPx && p.x < (it.col + it.spanX) * cwPx && p.y >= it.row * chPx && p.y < (it.row + it.spanY) * chPx }?.id
                },
            ) {
                limitsFor(sel, editor, context, cwPx, chPx, s.homeColumns, s.homeRows, s)
            }
        }
        // Hidden while resizing, so it never sits on top of the edge being dragged.
        if (sel != null && live == null && editor.resizing == null) {
            // Room for the pill plus the frame's edge handle between it and the item.
            val inv = 1f / editor.zoom.coerceIn(.4f, 1f)
            val pill = with(density) { 68.dp.toPx() } * inv
            val band = with(density) { 48.dp.toPx() } * inv
            val maxY = (constraints.maxHeight - pill).coerceAtLeast(0f)
            val top = sel.row * chPx; val bottom = (sel.row + sel.spanY) * chPx
            // How much of the other items a pill at y would cover, by area: the pill takes the clearer side.
            fun covers(y: Float): Float {
                val others = items.filter { it.page == page && it.id != sel.id }.sumOf { o ->
                    val overlap = (minOf(y + band, (o.row + o.spanY) * chPx) - maxOf(y, o.row * chPx)).coerceAtLeast(0f)
                    (overlap * o.spanX * cwPx).toDouble()
                }.toFloat()
                // The selected item's own top and bottom handles count double: covering them hides how to resize it.
                val handles = listOf(top, bottom).sumOf { edge ->
                    ((minOf(y + band, edge + band / 2) - maxOf(y, edge - band / 2)).coerceAtLeast(0f) * constraints.maxWidth * 2f).toDouble()
                }.toFloat()
                return others + handles
            }

            val aboveY = (top - pill).coerceIn(0f, maxY)
            val belowY = (bottom + with(density) { 28.dp.toPx() }).coerceIn(0f, maxY)
            val candidates = buildList {
                if (sel.row > 0) add(aboveY)
                add(belowY)
                // Both sides crowded: over the item's own top edge, covering only itself.
                if (bottom - top > pill * 2) add((top + with(density) { 28.dp.toPx() }).coerceIn(0f, maxY))
            }
            val y = candidates.minBy { covers(it) }
            // Centred on the item, kept on the page.
            var pillW by remember { androidx.compose.runtime.mutableIntStateOf(0) }
            val centre = (sel.col + sel.spanX / 2f) * cwPx
            // Drawn at its real size over the zoomed-out page, and never wider than the page looks.
            val shownW = pillW * inv
            val px = (centre - shownW / 2f).coerceIn(0f, (constraints.maxWidth - shownW).coerceAtLeast(0f))
            Box(
                Modifier.offset { IntOffset(px.roundToInt(), y.roundToInt()) }.widthIn(max = with(density) { (constraints.maxWidth / inv).toDp() })
                    .graphicsLayer { scaleX = inv; scaleY = inv; transformOrigin = TransformOrigin(0f, 0f) }.onSizeChanged { pillW = it.width },
            ) { ContextPill(pillFor(sel)) }
        }
    }
}

private fun homeIconSize(s: Settings, spanX: Int, spanY: Int, cw: Dp, ch: Dp): Int {
    val w = cw.value * spanX; val h = ch.value * spanY
    return min(s.iconSize.toFloat(), min(w * .72f, (h - if (s.homeLabels) 24f else 0f) * .9f)).toInt().coerceAtLeast(24)
}

/** One flat action, like the row a phone shows under its own home screen. */
@Composable
private fun EditAction(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val haptics = LocalHaptics.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val motion = LocalMotion.current
    val press by animateFloatAsState(if (pressed) .88f else 1f, motion.settle(), label = "action")
    Column(
        modifier.graphicsLayer { scaleX = press; scaleY = press }.clickable(source, null) { haptics?.tick(); onClick() }.padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(Color.White.copy(alpha = .16f)), Alignment.Center) {
            Icon(icon, null, Modifier.size(24.dp), tint = Color.White)
        }
        CappedText { Text(label, Modifier.padding(top = 6.dp), fontSize = 12.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** Columns and rows of app spaces, a step at a time, applied at once so the page and its dots show the result. */
@Composable
private fun GridSteppers(cols: Int, rows: Int, onChange: (Int, Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHaptics.current
    @Composable
    fun Stepper(label: String, value: Int, range: IntRange, set: (Int) -> Unit, modifier: Modifier) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), fontSize = 13.sp, color = scheme.onSurface, maxLines = 1)
            IconButton({ haptics?.tick(); set(value - 1) }, enabled = value > range.first) { Icon(Icons.Outlined.Remove, "Fewer $label".lowercase().replaceFirstChar { it.uppercase() }) }
            Text("$value", Modifier.widthIn(min = 20.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            IconButton({ haptics?.tick(); set(value + 1) }, enabled = value < range.last) { Icon(Icons.Outlined.Add, "More $label".lowercase().replaceFirstChar { it.uppercase() }) }
        }
    }
    Surface(shape = RoundedCornerShape(24.dp), color = scheme.surfaceContainerHigh.copy(alpha = .96f), shadowElevation = 4.dp) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 8.dp)) {
            Row {
                Stepper("Columns", cols, com.zpic.launcher.data.MIN_STEP_COLS / 2..com.zpic.launcher.data.MAX_STEP_COLS / 2, { onChange(it, rows) }, Modifier.weight(1f))
                Spacer(Modifier.size(8.dp))
                Stepper("Rows", rows, com.zpic.launcher.data.MIN_STEP_ROWS / 2..com.zpic.launcher.data.MAX_STEP_ROWS / 2, { onChange(cols, it) }, Modifier.weight(1f))
            }
            Text("Each slot is one app space. Widgets can also take half a space.", fontSize = 12.sp, lineHeight = 16.sp, color = scheme.onSurfaceVariant, modifier = Modifier.padding(end = 12.dp))
        }
    }
}

@Composable
private fun PageChip(icon: ImageVector, label: String, on: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHaptics.current
    Row(
        Modifier.clip(CircleShape).background(if (on) scheme.primaryContainer else scheme.surfaceContainerHigh.copy(alpha = .9f))
            .clickable { haptics?.tick(); onClick() }.padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = if (on) scheme.onPrimaryContainer else scheme.onSurface)
        Spacer(Modifier.size(6.dp))
        Text(label, fontSize = 12.sp, color = if (on) scheme.onPrimaryContainer else scheme.onSurface, maxLines = 1)
    }
}

@Composable
internal fun FolderPopup(
    cell: HomeCell, apps: List<AppEntry>, s: Settings, colors: IconColors, editing: Boolean, onLaunch: Launch, editable: Boolean = true,
    onRemove: (String) -> Unit, onRename: (String) -> Unit, onClose: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotion.current
    val haptics = LocalHaptics.current
    var renaming by remember { mutableStateOf(false) }
    val appear by entrance(.9f, 1f)
    BackHandler(onBack = onClose)
    val inside = remember(cell.apps, apps) { cell.apps.mapNotNull { k -> apps.firstOrNull { it.key == k } } }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = .4f)).pointerInput(Unit) { detectTapGestures { onClose() } }
            // A swipe here is meant for this card: it mustn't reach home and open the app pages, or pull the shade, under it.
            .pointerInput(Unit) { detectDragGestures { change, _ -> change.consume() } }.padding(24.dp),
        Alignment.Center,
    ) {
        Surface(
            Modifier.fillMaxWidth().graphicsLayer { scaleX = appear; scaleY = appear }.pointerInput(Unit) { detectTapGestures { } },
            shape = RoundedCornerShape(32.dp), color = scheme.surfaceContainerHigh.copy(alpha = if (s.surfaceStyle == com.zpic.launcher.data.SurfaceStyle.Blur) .84f else 1f),
        ) {
            Column(Modifier.padding(20.dp)) {
                // With the layout locked, a folder opens and launches but doesn't change.
                Text(cell.title, Modifier.fillMaxWidth().clickable(enabled = editable) { renaming = true }.padding(bottom = 16.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                // However many apps it holds, the folder stays on screen and scrolls.
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                inside.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                        row.forEach { a ->
                            Column(
                                Modifier.weight(1f).combinedClickable(
                                    remember { MutableInteractionSource() }, null,
                                    onLongClickLabel = if (editable) "Remove from folder" else null,
                                    onLongClick = if (editable) { { haptics?.longPress(); onRemove(a.key) } } else null,
                                ) { onLaunch(a, null); onClose() },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                AppIcon(a, s, 52, colors)
                                Text(a.label(s), Modifier.padding(top = 4.dp), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = scheme.onSurface)
                            }
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                }
                Text(if (editable) "Hold an app to take it out. Tap the name to rename." else "Layout is locked", Modifier.padding(top = 4.dp), fontSize = 12.sp, color = scheme.onSurfaceVariant)
            }
        }
    }
    if (renaming) RenameDialog(cell.title, { renaming = false }) { onRename(it); renaming = false }
}

@Composable
fun RenameDialog(title: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(title) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Folder name") },
        text = { OutlinedTextField(text, { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton({ onSave(text.trim().ifEmpty { "Folder" }) }) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun HomePages(
    apps: List<AppEntry>, s: Settings, dots: Set<String>, waiting: List<WaitingApp>, ink: Color, iconColors: IconColors, resumeTick: Int,
    home: Int, modePage: Int, editor: HomeEditor, onLaunch: Launch, onMenu: (AppEntry) -> Unit,
    onAddWidget: (Int) -> Unit, onWallpaper: () -> Unit, onCustomize: () -> Unit, onSettingsPage: (String) -> Unit, onConfigure: (HomeCell) -> Unit,
    modifier: Modifier = Modifier,
    /** A sideways drag past the first or last page: how far past (right positive), and whether it has just ended. */
    onEdgeSwipe: ((Float, Boolean) -> Unit)? = null,
    /** Where the finger is on the pages, window px, as it moves: the edge swipe's hint shows above it. */
    onEdgeFinger: ((Offset) -> Unit)? = null,
    /** Counts Home presses made on home, each of which goes back to the main page. */
    toMain: Int = 0,
) {
    val context = LocalContext.current
    val app = context.applicationContext as ZpicApp
    val repo = app.settings
    val arrangement = app.home
    val motion = LocalMotion.current
    val haptics = LocalHaptics.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val items = remember(s.grid, s.widgetId, s.homeColumns, s.homeRows) { gridOf(s) }
    val pages = remember(s.grid, s.widgetId, s.homeColumns, s.homeRows, s.homePages) { arrangement.pageCount(s) }
    val pager = rememberPagerState(initialPage = s.homeMain.coerceIn(0, pages - 1)) { pages }
    LaunchedEffect(modePage) { if (modePage in 0 until pages) pager.animateScrollToPage(modePage, animationSpec = motion.settle()) }
    LaunchedEffect(toMain) { if (toMain > 0) pager.animateScrollToPage(s.homeMain.coerceIn(0, pages - 1), animationSpec = motion.settle()) }
    BackHandler(editor.editing) { editor.close() }
    // The drag the pages can't use: past the first page or the last. Reported for the side swipes' gestures.
    val edgeSwipe by androidx.compose.runtime.rememberUpdatedState(onEdgeSwipe)
    val edgeFinger by androidx.compose.runtime.rememberUpdatedState(onEdgeFinger)
    // The pages' own space, to put the finger in the window's.
    val pagesSpace = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    val edge = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            var pulled = 0f
            var active = false
            /** How far the finger itself has travelled sideways since it went down, px. */
            var net = 0f
            /*
             * What's reported is the pull, but never more than the finger's own travel the same way: drawn back, the
             * page's stretch takes the drag before this hears of it, so the pull alone stayed at its furthest and a
             * swipe brought back still ran its gesture on letting go.
             */
            fun reported() = if (pulled == 0f || (net > 0f) != (pulled > 0f)) 0f else pulled.sign * minOf(kotlin.math.abs(pulled), kotlin.math.abs(net))
            override fun onPostScroll(consumed: Offset, available: Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): Offset {
                if (source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput && available.x != 0f) { pulled += available.x; active = true; edgeSwipe?.invoke(reported(), false) }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                if (active) { edgeSwipe?.invoke(reported(), true); pulled = 0f; active = false }
                return androidx.compose.ui.unit.Velocity.Zero
            }
            /** The finger moved: the reported pull follows it back. */
            fun moved(x: Float) { net = x; if (active) edgeSwipe?.invoke(reported(), false) }
        }
    }

    var folder by remember { mutableStateOf<String?>(null) }
    var peeking by remember { mutableStateOf<String?>(null) }
    var addSheet by remember { mutableStateOf(false) }
    var dockSheet by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<HomeCell?>(null) }
    var styling by remember { mutableStateOf<HomeCell?>(null) }
    // A note being written and a countdown being set, opened by tapping the widget itself.
    var noting by remember { mutableStateOf<HomeCell?>(null) }
    var counting by remember { mutableStateOf<HomeCell?>(null) }
    // Home also closes anything open over the home screen, as the system launcher does.
    LaunchedEffect(home) { if (home > 0) { folder = null; peeking = null; addSheet = false; dockSheet = false; renaming = null; styling = null } }
    var deleting by remember { mutableStateOf<Int?>(null) }
    // The grid's size, changed right on the page you're arranging, with the dots following as you go.
    var gridOpen by remember { mutableStateOf(false) }
    LaunchedEffect(editor.editing) { if (!editor.editing) gridOpen = false }
    LaunchedEffect(gridOpen) { editor.gridPanel = gridOpen }
    var quick by remember { mutableStateOf<HomeKind?>(null) }
    var colouring by remember { mutableStateOf<HomeCell?>(null) }
    var clockColouring by remember { mutableStateOf(false) }
    // Home closes every sheet and question on home, not only some of them.
    LaunchedEffect(home) { if (home > 0) { quick = null; colouring = null; clockColouring = false; deleting = null } }
    // Done on an empty page goes back to the main one, rather than leave home showing nothing.
    LaunchedEffect(editor.editing) {
        if (!editor.editing && items.none { it.page == pager.currentPage } && pager.currentPage != s.homeMain) {
            pager.animateScrollToPage(s.homeMain.coerceIn(0, pages - 1), animationSpec = motion.settle())
        }
    }
    // Leaving home (an app opened, the screen off) ends arranging, as the system launcher does.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val watch = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_STOP) editor.close() }
        lifecycle.lifecycle.addObserver(watch)
        onDispose { lifecycle.lifecycle.removeObserver(watch) }
    }
    // The selection belongs to its page: turning to another lets go of it, so the hint and the item's actions never
    // speak for something you can't see.
    LaunchedEffect(pager.settledPage) {
        val sel = editor.selected ?: return@LaunchedEffect
        if (editor.dragged == null && editor.reveal == null && items.firstOrNull { it.id == sel }?.page != pager.settledPage) editor.selected = null
    }
    // Something just added or picked lands in view, whichever page it went to.
    LaunchedEffect(editor.reveal, items) {
        val id = editor.reveal ?: return@LaunchedEffect
        val c = items.firstOrNull { it.id == id } ?: return@LaunchedEffect
        editor.reveal = null
        if (c.page != pager.currentPage) { delay(120); pager.animateScrollToPage(c.page, animationSpec = motion.settle()) }
    }
    val undo by arrangement.undoable.collectAsState()
    // Says what Undo brings back.
    val undoLabel = undo?.let { c ->
        when (c.kind) {
            HomeKind.App -> apps.firstOrNull { it.key == c.app }?.label(s) ?: "app"
            HomeKind.Folder -> c.title.ifBlank { "folder" }
            HomeKind.Widget -> "widget"
            HomeKind.Clock -> "clock"
            HomeKind.Pins -> "pinned list"
            HomeKind.Intention -> "intention"
            HomeKind.Shelf -> "shelf"
            else -> if (c.kind.isBuiltInWidget) c.kind.widgetName().lowercase() else "item"
        }
    }.orEmpty()
    val shown = remember(waiting, apps, s.shelfExcluded) {
        waiting.mapNotNull { w -> apps.firstOrNull { it.dotKey == w.dotKey && it.key !in s.shelfExcluded }?.let { it to w } }
    }
    // Arrange mode fits the page exactly between its top bar and bottom toolbar, measured on this screen,
    // so nothing at the bottom of the page ends up hidden (and stuck) under the toolbar on any phone shape.
    // Animated values are read only in layer and draw blocks below, so animating them never re-runs the pages.
    val zoomT = animateFloatAsState(if (editor.editing && !editor.holdZoom) 1f else 0f, motion.settle(), label = "zoom")
    var frame by remember { mutableStateOf(Rect.Zero) }
    var screen by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    // Positions are measured within home itself, not on the screen: home is scaled and moved as a whole while the app
    // pages open and apps launch, and measured on the screen every item redrew on every frame of that.
    var outer by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    fun local(c: androidx.compose.ui.layout.LayoutCoordinates): Rect = outer?.takeIf { it.isAttached }?.localBoundingBoxOf(c) ?: c.boundsInRoot()
    val wallpaper = rememberWallpaper()
    val luma = wallpaper.measured(s.wallLuma)
    val fallback = if (luma == null) wallpaper.protection() * (1f - s.wallpaperDim * 2f).coerceAtLeast(0f) else 0f
    val inkAt: (Rect) -> com.zpic.launcher.system.RegionInk? = remember(luma, frame, screen, s.wallpaperDim, fallback, ink) {
        { r ->
            if (luma == null) com.zpic.launcher.system.RegionInk(ink, fallback).takeIf { fallback > 0f }
            else if (screen.width <= 0 || screen.height <= 0) null
            else luma.inkFor(Rect((frame.left + r.left) / screen.width, (frame.top + r.top) / screen.height, (frame.left + r.right) / screen.width, (frame.top + r.bottom) / screen.height), s.wallpaperDim)
        }
    }
    var topBarBottom by remember { mutableFloatStateOf(0f) }
    var toolbarTop by remember { mutableFloatStateOf(0f) }
    val gap = with(LocalDensity.current) { 12.dp.toPx() }
    val room = toolbarTop - topBarBottom - gap * 2
    val measured = frame.height > 0f && topBarBottom > 0f && room > 0f
    // Eased, so the page settles into a new size rather than snapping when the top bar grows a line (Undo, the grid).
    val fit by animateFloatAsState(if (measured) (room / frame.height).coerceIn(.55f, .9f) else .8f, motion.settle(), label = "fit")
    val shiftY by animateFloatAsState(if (measured) topBarBottom + gap + (room - frame.height * fit) / 2 - frame.top else frame.height * .1f, motion.settle(), label = "shift")
    val zoomAt = { 1f + (fit - 1f) * zoomT.value }
    SideEffect { editor.zoom = if (editor.editing && !editor.holdZoom) fit else 1f }
    var pageWidth by remember { mutableFloatStateOf(1f) }
    var pageRect by remember { mutableStateOf(Rect.Zero) }

    // The undo window: once it passes without Undo, the removal is final (and a widget's binding is released).
    LaunchedEffect(undo) {
        val c = undo ?: return@LaunchedEffect
        delay(5000)
        arrangement.settle(c)
    }
    val pillFor = { c: HomeCell ->
        buildList<Triple<ImageVector, String, () -> Unit>> {
            when (c.kind) {
                // Changed in a sheet over home, like Zpic's widgets, so arranging carries on where it was.
                HomeKind.Clock -> {
                    add(Triple(Icons.Outlined.Tune, "Style") { quick = HomeKind.Clock }); add(Triple(Icons.Outlined.Palette, "Colour") { clockColouring = true })
                    // Right here while arranging: the time growing evenly, or stretching taller to fill the frame.
                    val stretching = s.clockFit == com.zpic.launcher.data.ClockFit.Fill
                    add(Triple(if (stretching) Icons.Outlined.FitScreen else Icons.Outlined.Height, if (stretching) "Keep shape" else "Stretch") {
                        haptics?.tick(); repo.update { it.copy(clockFit = if (stretching) com.zpic.launcher.data.ClockFit.Shape else com.zpic.launcher.data.ClockFit.Fill) }
                    })
                }
                HomeKind.Pins -> add(Triple(Icons.Outlined.Edit, "Edit") { quick = HomeKind.Pins })
                HomeKind.Intention -> add(Triple(Icons.Outlined.Edit, "Edit") { quick = HomeKind.Intention })
                HomeKind.Shelf -> add(Triple(Icons.Outlined.Tune, "Options") { quick = HomeKind.Shelf })
                HomeKind.Widget -> {
                    // A stack acts on the widget it's showing.
                    val shown = stackShowing[c.id]?.takeIf { it == c.widgetId || it in c.stack } ?: c.widgetId
                    if (c.stack.isNotEmpty() && !s.lockLayout) add(Triple(Icons.Outlined.Remove, "Unstack") { arrangement.unstack(c.id, shown) })
                    if (canReconfigure(AppWidgetManager.getInstance(context).getAppWidgetInfo(shown))) add(Triple(Icons.Outlined.Tune, "Setup") { onConfigure(c.copy(widgetId = shown)) })
                }
                in com.zpic.launcher.data.ZPIC_WIDGETS -> {
                    add(Triple(Icons.Outlined.Palette, "Style") { styling = c })
                    if (c.kind == HomeKind.Note && c.noteStyle() != NoteStyle.Voice) add(Triple(Icons.Outlined.Edit, "Write") { noting = c })
                    if (c.kind == HomeKind.Countdown) add(Triple(Icons.Outlined.Edit, "Date") { counting = c })
                }
                HomeKind.Folder -> add(Triple(Icons.Outlined.DriveFileRenameOutline, "Rename") { renaming = c })
                HomeKind.App -> apps.firstOrNull { it.key == c.app }?.let { a -> add(Triple(Icons.Outlined.Info, "Options") { onMenu(a) }) }
                else -> Unit
            }
            if (c.resizable && !s.lockLayout) {
                // One tap to use the whole width, the usual fix for a widget sitting in a strip of empty space.
                val cw = pageWidth / s.homeColumns
                val ch = editor.pageSize.height.toFloat().coerceAtLeast(1f) / s.homeRows
                val canWiden = c.kind != HomeKind.Widget ||
                    widgetLimits(AppWidgetManager.getInstance(context).getAppWidgetInfo(c.widgetId)?.spec(context), cw, ch, s.homeColumns, s.homeRows, c).let { it.canX && it.maxX >= s.homeColumns }
                if (c.kind.scalesToFit(s)) {
                    // Trims the empty space beside or under a clock, leaving the frame the shape of what's in it.
                    val (minX, minY) = builtInMinimum(c, s.homeColumns, s.homeRows)
                    fitToAspect(arrangement.items, c, editor.aspect(c.id, cw, ch), s.homeColumns, s.homeRows, minX, minY)?.let { fitted ->
                        val roomy = if (s.clock == com.zpic.launcher.data.ClockStyle.Words) fitted.copy(spanY = (fitted.spanY + 1).coerceAtMost(s.homeRows - fitted.row)).takeIf { isFree(arrangement.items, it) } ?: fitted else fitted
                        add(Triple(Icons.Outlined.FitScreen, "Fit") { haptics?.confirm(); arrangement.replace(roomy) })
                    }
                } else if (canWiden && !(c.col == 0 && c.spanX == s.homeColumns)) {
                    if (arrangement.canWiden(c)) add(Triple(Icons.Outlined.SwapHoriz, "Full width") { haptics?.confirm(); arrangement.widen(c.id) })
                    // Still offered when something is beside it, saying why it can't, rather than silently missing.
                    else add(Triple(Icons.Outlined.SwapHoriz, "Full width") { SystemActions.toast(context, "Something is beside it on this row. Move that first.") })
                }
            }
            // Its own colours: the label or text for apps, folders, the pinned list, intention and shelf, and a folder's tile.
            if (c.kind in setOf(HomeKind.App, HomeKind.Folder, HomeKind.Pins, HomeKind.Intention, HomeKind.Shelf)) {
                add(Triple(Icons.Outlined.Palette, "Colour") { colouring = c })
            }
            if (!s.lockLayout) add(Triple(Icons.Outlined.Delete, if (c.kind == HomeKind.Widget && c.stack.isNotEmpty()) "Remove stack" else "Remove") { arrangement.remove(c.id); editor.selected = null })
        }
    }

    // Remembered: a static local given a new value re-runs everything below it, and this one was new every time.
    val peek = remember(haptics) { { a: AppEntry -> haptics?.tick(); peeking = a.key } }
    val widgetUpdate = remember(arrangement) { { id: String, f: (HomeCell) -> HomeCell -> arrangement.change(id, f) } }
    val noteEditor = remember { { c: HomeCell -> noting = c } }
    val countdownEditor = remember { { c: HomeCell -> counting = c } }
    // Shelves join the screen's side only while the page is at rest and nothing moves home: as a page or home itself
    // starts to move they melt back in quickly, and once it settles they melt out again (see joinedShelf).
    val shifted = LocalHomeShifted.current
    val settled by remember(shifted) { androidx.compose.runtime.derivedStateOf { !pager.isScrollInProgress && kotlin.math.abs(pager.currentPageOffsetFraction) < .002f && !shifted() } }
    // Joins wait a beat after things settle (a swipe's end or a page's last pixel flickers the state), and melt back at
    // once. Both are springs, which carry their speed when interrupted, so turning round mid-way never jerks.
    val wantsJoin = settled && !editor.editing
    var join by remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(wantsJoin) {
        if (wantsJoin) kotlinx.coroutines.delay(90)
        join = wantsJoin
    }
    val meltState = animateFloatAsState(
        if (join) 1f else 0f,
        if (join) androidx.compose.animation.core.spring(androidx.compose.animation.core.Spring.DampingRatioNoBouncy, 170f)
        else androidx.compose.animation.core.spring(androidx.compose.animation.core.Spring.DampingRatioNoBouncy, 900f),
        label = "melt",
    )
    val shelfMelt = remember { { meltState.value } }
    CompositionLocalProvider(
        LocalHomeEditing provides editor.editing, LocalInkAt provides inkAt, LocalShelfPeek provides peek,
        LocalWidgetUpdate provides widgetUpdate, LocalNoteEditor provides noteEditor, LocalCountdownEditor provides countdownEditor,
        LocalShelfMelt provides shelfMelt,
    ) {
        Box(modifier.fillMaxSize().onGloballyPositioned { outer = it }) {
        // Everything but the page is dimmed, so the page reads as a card and its edges are obvious.
        val dimState = animateFloatAsState(if (editor.editing) .62f else 0f, motion.settle(), label = "dim")
        // Tapping the dimmed area around the page finishes arranging.
        // Tapping the dimmed area around the page lets go of the selection, or with nothing selected, finishes arranging.
        Canvas(Modifier.fillMaxSize().then(if (editor.editing) Modifier.pointerInput(Unit) { detectTapGestures { if (editor.selected != null) editor.selected = null else editor.close() } } else Modifier)) {
            val dim = dimState.value
            if (dim <= 0f) return@Canvas
            val r = 28.dp.toPx() * zoomAt()
            val hole = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, size.width, size.height))
                addRoundRect(RoundRect(pageRect, CornerRadius(r)))
            }
            drawPath(hole, Color.Black.copy(alpha = dim))
        }
        // A folder or a notification card open over home frosts what's behind it.
        val frost = animateFloatAsState(if ((folder != null || peeking != null) && s.blurOn) 1f else 0f, motion.effects(), label = "frost")
        Column(Modifier.fillMaxSize().graphicsLayer {
            val f = frost.value
            renderEffect = if (f > .01f) androidx.compose.ui.graphics.BlurEffect(f * 24.dp.toPx(), f * 24.dp.toPx(), androidx.compose.ui.graphics.TileMode.Decal) else null
        }.statusBarsPadding().navigationBarsPadding()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = HOME_SIDE_MARGIN).padding(top = 8.dp, bottom = 4.dp)) {
                // Home's grid is placed left to right in every language, so dragging right always moves an item right.
                CompositionLocalProvider(LocalContentDirection provides LocalLayoutDirection.current, LocalLayoutDirection provides LayoutDirection.Ltr) {
                BoxWithConstraints(
                    Modifier.fillMaxSize()
                        // Watches the finger's own sideways travel (taking nothing) for the edge swipe, see edge.
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                edge.net = 0f
                                do {
                                    val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                    e.changes.firstOrNull { it.id == down.id }?.let {
                                        // Where first, so the hint the move below may raise already knows it.
                                        val space = pagesSpace[0]
                                        if (space != null && space.isAttached) edgeFinger?.invoke(space.localToRoot(it.position))
                                        edge.moved(it.position.x - down.position.x)
                                    }
                                } while (e.changes.any { it.pressed })
                            }
                        }
                        .nestedScroll(edge).onGloballyPositioned { pagesSpace[0] = it; frame = local(it); screen = it.findRootCoordinates().size }
                        .graphicsLayer { val z = zoomAt(); scaleX = z; scaleY = z; translationY = shiftY * zoomT.value; transformOrigin = TransformOrigin(.5f, 0f) }
                        .onGloballyPositioned { pageRect = local(it) },
                ) {
                    pageWidth = constraints.maxWidth.toFloat()
                    val measured = androidx.compose.ui.unit.IntSize(constraints.maxWidth, constraints.maxHeight)
                    SideEffect { editor.pageSize = measured }
                    // Nearby pages stay composed, so their widgets aren't rebuilt (a binder call and a layout each) every
                    // time a swipe brings them back; all of them while something is carried between pages.
                    HorizontalPager(pager, Modifier.fillMaxSize().pagesToTheGlass(), userScrollEnabled = pages > 1 && editor.dragged == null && editor.resizing == null, beyondViewportPageCount = if (editor.dragged != null) pages else (pages - 1).coerceIn(1, 4)) { page ->
                        Box(
                            Modifier.fillMaxSize()
                                // The page effect, read in the layer only, so a swipe between pages never recomposes them.
                                // Arranging always slides plainly, so items carried between pages stay where they look.
                                .then(if (motion.pageEffect == com.zpic.launcher.data.PageEffect.Slide || motion.reduced) Modifier else Modifier.graphicsLayer {
                                    if (editor.editing) return@graphicsLayer
                                    pageEffect(motion.pageEffect, ((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceIn(-1f, 1f))
                                })
                                .padding(horizontal = HOME_SIDE_MARGIN)
                                .then(
                                    if (editor.editing) Modifier.pointerInput(Unit) { detectTapGestures { editor.selected = null } } else Modifier,
                                ),
                        ) {
                            PageCanvas(
                                page, items, editor, apps, s, dots, shown, ink, iconColors, resumeTick, onLaunch, onMenu, { folder = it.id },
                                onCommit = { c -> arrangement.replace(c) },
                                onDrop = { raw ->
                                    haptics?.confirm()
                                    val c = snappedDrop(arrangement.items, raw, s.homeColumns, s.homeRows)
                                    val joins = mergeTarget(arrangement.items, c, s.homeColumns, s.homeRows)
                                    arrangement.move(c)
                                    // A full page sends it on, which would otherwise look like the drop was lost.
                                    val landed = arrangement.items.firstOrNull { it.id == c.id }
                                    if (landed != null && landed.page != c.page) SystemActions.toast(context, "No room on that page, so it went to page ${landed.page + 1}")
                                    // A new folder is named straight away, rather than left as "Folder".
                                    if (joins?.kind == HomeKind.App) arrangement.items.firstOrNull { it.kind == HomeKind.Folder && c.app in it.apps && joins.app in it.apps }?.let { renaming = it }
                                },
                                pillFor = pillFor,
                            )
                        }
                    }
                    // The lifted copy floats above every page, so it can travel between them.
                    val d = editor.dragged
                    if (d != null) {
                        val cw = constraints.maxWidth.toFloat() / s.homeColumns; val ch = constraints.maxHeight.toFloat() / s.homeRows
                        val density = LocalDensity.current
                        val size = with(density) { DpSize((d.spanX * cw).toDp(), (d.spanY * ch).toDp()) }
                        val lift by entrance(1f, 1.06f)
                        Box(
                            Modifier.offset { IntOffset((d.col * cw + editor.dragOffset.x).roundToInt(), (d.row * ch + editor.dragOffset.y).roundToInt()) }
                                .size(size).graphicsLayer { scaleX = lift; scaleY = lift; alpha = .92f },
                        ) {
                            // A dragged widget is a picture of itself, taken as it was lifted.
                            val shot = remember(d.id) { if (d.kind == HomeKind.Widget) widgetSnapshot(d.widgetId) else null }
                            if (d.kind == HomeKind.Widget) {
                                if (shot != null) Image(shot, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                                else Box(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(scheme.surfaceContainerHigh), Alignment.Center) {
                                    Icon(Icons.Outlined.Widgets, null, tint = scheme.onSurfaceVariant)
                                }
                            } else CompositionLocalProvider(LocalLayoutDirection provides LocalContentDirection.current) {
                                CellContent(d, size, apps, s, dots, shown, ink, iconColors, resumeTick, homeIconSize(s, d.spanX, d.spanY, with(density) { cw.toDp() }, with(density) { ch.toDp() }), onLaunch, onMenu, onFolder = {})
                            }
                        }
                    }
                }
                }
                // Hold a lifted item at a side to carry it to the next page.
                LaunchedEffect(editor.dragged?.id) {
                    var armed = true
                    while (editor.dragged != null) {
                        delay(450)
                        val d = editor.dragged ?: break
                        val cw = pageWidth / s.homeColumns
                        // Where the finger is, not the item's middle: a wide item grabbed by one end still pages at the edge.
                        val x = d.col * cw + editor.dragOffset.x + editor.grabX
                        val dir = when { x < cw * .5f -> -1; x > pageWidth - cw * .5f -> 1; else -> 0 }
                        val to = pager.currentPage + dir
                        if (dir == 0) armed = true
                        if (dir == 1 && armed && to == arrangement.pageCount()) {
                            // Past the last page, a new empty page opens to carry it to.
                            armed = false
                            haptics?.tick()
                            arrangement.addPage()
                            kotlinx.coroutines.withTimeoutOrNull(1000) { androidx.compose.runtime.snapshotFlow { pager.pageCount }.first { it > to } }
                            editor.dragPage = to
                            pager.animateScrollToPage(to, animationSpec = motion.settle())
                        } else if (dir != 0 && armed && to in 0 until arrangement.pageCount()) {
                            armed = false
                            haptics?.tick()
                            editor.dragPage = to
                            pager.animateScrollToPage(to, animationSpec = motion.settle())
                        }
                    }
                }
            }
            if (pages > 1 && s.pageDots == com.zpic.launcher.data.PageDots.Dots) Row(Modifier.align(Alignment.CenterHorizontally).padding(vertical = 6.dp).graphicsLayer { alpha = if (editor.editing) 0f else 1f }, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(pages) { i ->
                    val on = pager.currentPage == i
                    val w by animateFloatAsState(if (on) 18f else 6f, motion.settle(), label = "pip")
                    Spacer(Modifier.size(w.dp, 6.dp).clip(CircleShape).background(ink.copy(alpha = if (on) .95f else .45f)))
                }
            }
            // A thin track with a sliding segment, following the swipe as it happens.
            if (pages > 1 && s.pageDots == com.zpic.launcher.data.PageDots.Line) Box(
                Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp).size(width = 96.dp, height = 3.dp).clip(CircleShape).background(ink.copy(alpha = .25f))
                    .graphicsLayer { alpha = if (editor.editing) 0f else 1f },
            ) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(1f / pages).graphicsLayer {
                    translationX = (pager.currentPage + pager.currentPageOffsetFraction) * size.width
                }.clip(CircleShape).background(ink.copy(alpha = .95f)))
            }
            if (s.showDock) Dock(apps, s, iconColors, onLaunch, onMenu, editor.editing)
        }
        // Arranging controls float over a page that stays exactly the same size underneath.
        AnimatedVisibility(editor.editing, Modifier.fillMaxSize(), enter = fadeIn(motion.effects()), exit = fadeOut(motion.effects())) {
            Box(Modifier.fillMaxSize()) {
                // Only as tall as the toolbar needs, so the bottom of the page isn't dimmed as if disabled.
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(150.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .62f)))))
                Column(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)
                        .onGloballyPositioned { topBarBottom = local(it).bottom },
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    // The chips wrap onto a second line rather than run off a narrow screen; Done is measured first, so
                    // it always has its room.
                    androidx.compose.foundation.layout.FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (undo != null) UndoChip(undoLabel) { arrangement.undo() }
                        // Locked, nothing can move, so say so and offer the way out right here.
                        if (s.lockLayout) PageChip(Icons.Outlined.LockOpen, "Layout locked: unlock", true) { repo.update { it.copy(lockLayout = false) } }
                        // With one page there's nothing to choose between.
                        if (pages > 1) PageChip(Icons.Outlined.Home, if (s.homeMain == pager.currentPage) "Main page" else "Make main", s.homeMain == pager.currentPage) { arrangement.makeMain(pager.currentPage) }
                        // Which page this is: the page dots are hidden while arranging.
                        if (pages > 1) Text("${pager.currentPage + 1} / $pages", Modifier.align(Alignment.CenterVertically).padding(horizontal = 4.dp), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        // A locked layout keeps its pages as they are too.
                        if (!s.lockLayout) PageChip(Icons.Outlined.Add, "Add page") {
                            val added = arrangement.addPage()
                            // Turned to once the pager has it: scrolled to too soon, the turn was clamped and seemed to do nothing.
                            scope.launch {
                                kotlinx.coroutines.withTimeoutOrNull(1000) { androidx.compose.runtime.snapshotFlow { pager.pageCount }.first { it > added } }
                                pager.animateScrollToPage(added, animationSpec = motion.settle())
                            }
                        }
                        if (pages > 1 && !s.lockLayout) PageChip(Icons.Outlined.Delete, "Delete page") { deleting = pager.currentPage }
                        // The grid as you see it: app spaces across by down, the same numbers Settings shows.
                        PageChip(Icons.Outlined.GridView, "Grid ${s.homeColumns / 2} × ${s.homeRows / 2}", gridOpen) { gridOpen = !gridOpen }
                    }
                    Spacer(Modifier.size(8.dp))
                    Button({ haptics?.confirm(); editor.close() }) { Text("Done") }
                }
                AnimatedVisibility(gridOpen && !s.lockLayout, enter = fadeIn(motion.effects()) + androidx.compose.animation.expandVertically(), exit = fadeOut(motion.effects()) + androidx.compose.animation.shrinkVertically()) {
                    GridSteppers(s.homeColumns / 2, s.homeRows / 2) { c, r -> arrangement.setGrid(cols = c * 2, rows = r * 2) }
                }
                }
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp).padding(bottom = 12.dp)) {
                    // Undo sits in the top bar while arranging, where it covers nothing.
                    // Always one line tall, so the page's fit doesn't jump as the hint changes.
                    Text(
                        when { s.lockLayout -> "Layout is locked"; editor.selected != null -> "Drag handles to resize, or drag to move"; else -> "Tap to change, hold to move" },
                        Modifier.fillMaxWidth().padding(bottom = 4.dp).onGloballyPositioned { toolbarTop = local(it).top },
                        color = Color.White.copy(alpha = .85f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    Row(Modifier.fillMaxWidth()) {
                        EditAction(Icons.Outlined.Wallpaper, "Wallpaper", Modifier.weight(1f), onWallpaper)
                        EditAction(Icons.Outlined.Widgets, "Widgets", Modifier.weight(1f)) { onAddWidget(pager.currentPage) }
                        EditAction(Icons.Outlined.AddCircleOutline, "Add", Modifier.weight(1f)) { addSheet = true }
                        EditAction(Icons.Outlined.ViewWeek, "Dock", Modifier.weight(1f)) { dockSheet = true }
                        EditAction(Icons.Outlined.Settings, "Settings", Modifier.weight(1f), onCustomize)
                    }
                }
            }
        }
        }
        // Undo stays on offer for its whole window, even after Done.
        Box(Modifier.fillMaxSize(), Alignment.BottomCenter) {
            AnimatedVisibility(
                undo != null && !editor.editing, Modifier.navigationBarsPadding().padding(bottom = 112.dp),
                enter = fadeIn(motion.effects()), exit = fadeOut(motion.effects()),
            ) { UndoChip(undoLabel) { arrangement.undo() } }
        }
        deleting?.let { at ->
            val count = items.count { it.page == at }
            val go = {
                deleting = null
                if (arrangement.deletePage(at)) scope.launch { delay(120); pager.animateScrollToPage((at - 1).coerceAtLeast(0), animationSpec = motion.settle()) }
                else SystemActions.toast(context, "There's no room for its items on the other pages. Remove some of them first.")
                Unit
            }
            if (count == 0) LaunchedEffect(at) { go() }
            else AlertDialog(
                onDismissRequest = { deleting = null },
                title = { Text("Delete page ${at + 1}?") },
                text = { Text("Its $count item${if (count == 1) "" else "s"} move to page ${if (at == 0) 1 else at}, wherever there's room.") },
                confirmButton = { TextButton(go) { Text("Delete") } },
                dismissButton = { TextButton({ deleting = null }) { Text("Cancel") } },
            )
        }
        folder?.let { id ->
            items.firstOrNull { it.id == id }?.let { cell ->
                FolderPopup(
                    cell, apps, s, iconColors, editor.editing, onLaunch, editable = !s.lockLayout,
                    onRemove = { key ->
                        arrangement.takeOutOfFolder(id, key)
                        // A folder down to one app turns back into it, so there's nothing left to show open.
                        if (arrangement.items.none { it.id == id && it.kind == HomeKind.Folder }) folder = null
                    },
                    onRename = { t -> arrangement.rename(id, t) },
                    onClose = { folder = null },
                )
            }
        }
        peeking?.let { key ->
            // Live, so clearing a notification updates the card and clearing the last one closes it.
            val live = shown.firstOrNull { it.first.key == key }
            if (live == null || live.second.notes.isEmpty()) LaunchedEffect(Unit) { peeking = null }
            else NotificationPeek(live.first, live.second, s, iconColors, onLaunch) { peeking = null }
        }
        styling?.let { c ->
            val live = items.firstOrNull { it.id == c.id }
            if (live == null) styling = null
            // A style that needs more room grows the item into it, when there's room around it.
            else {
                // Its real size on home, so the sheet's preview has its shape.
                val density = LocalDensity.current
                val box = with(density) { DpSize((editor.pageSize.width.toFloat() / s.homeColumns * live.spanX).toDp(), (editor.pageSize.height.toFloat() / s.homeRows * live.spanY).toDp()) }
                // Every design fits any size, so a new one never needs more room.
                WidgetStyleSheet(live, box, s, ink, { styling = null }) { n -> arrangement.replace(n) }
            }
        }
        renaming?.let { c -> RenameDialog(c.title, { renaming = null }) { t -> arrangement.rename(c.id, t); renaming = null } }
        if (clockColouring) ColorPickerSheet(
            "Clock colour", s.clockColor.takeIf { s.clockTint == com.zpic.launcher.data.ClockTint.Custom }, { clockColouring = false },
            autoLabel = "Wallpaper colour", inUse = s.clockColor,
            live = { c -> repo.update { it.copy(clockTint = com.zpic.launcher.data.ClockTint.Custom, clockColor = c) } },
        ) { c ->
            clockColouring = false
            repo.update { if (c == null) it.copy(clockTint = com.zpic.launcher.data.ClockTint.Wallpaper) else it.copy(clockTint = com.zpic.launcher.data.ClockTint.Custom, clockColor = c) }
        }
        colouring?.let { c ->
            val live = items.firstOrNull { it.id == c.id }
            if (live == null) colouring = null
            else ItemColorSheet(live, { colouring = null }) { n -> arrangement.replace(n) }
        }
        quick?.let { k ->
            QuickSheet(k, apps, s, onMore = {
                quick = null; editor.close()
                onSettingsPage(when (k) { HomeKind.Clock -> "Clock"; HomeKind.Shelf -> "Notifications"; else -> "Home screen" })
            }) { quick = null }
        }
        if (addSheet) AddToHomeSheet(apps, s, items, pager.currentPage, { addSheet = false }, { dockSheet = true; addSheet = false }) { added ->
            addSheet = false
            // Whatever was just added is shown and selected (home scrolls to its page), so it's never out of sight.
            added.singleOrNull()?.let { id -> editor.open(id) }
            if (added.size > 1) {
                val placed = arrangement.items.filter { it.id in added }
                placed.firstOrNull()?.let { editor.reveal = it.id }
                // Several apps can spill past a full page; say where they went.
                val spilled = placed.map { it.page }.distinct().filter { it != pager.currentPage }
                if (spilled.isNotEmpty()) SystemActions.toast(context, "Added ${placed.size} apps. Some went to page ${spilled.joinToString { "${it + 1}" }}, as this one is full.")
            }

        }
        if (dockSheet) DockSheet(apps, s, { dockSheet = false }) { keys -> repo.update { it.copy(dock = keys, showDock = keys.isNotEmpty()) }; dockSheet = false }
        noting?.let { c ->
            val live = items.firstOrNull { it.id == c.id }
            if (live == null) noting = null else NoteEditorSheet(live, { noting = null }) { n -> arrangement.replace(n); noting = null }
        }
        counting?.let { c ->
            val live = items.firstOrNull { it.id == c.id }
            if (live == null) counting = null else CountdownEditor(live, { counting = null }) { n -> arrangement.replace(n); counting = null }
        }
    }
}

/**
 * One home page's look as it moves past: [o] is how far it is from the middle, -1 (a page's width to the right) to 1
 * (to the left). The pager moves every page by its offset; an effect that keeps a page in place undoes that.
 */
internal fun androidx.compose.ui.graphics.GraphicsLayerScope.pageEffect(effect: com.zpic.launcher.data.PageEffect, o: Float) {
    val a = kotlin.math.abs(o)
    if (effect == com.zpic.launcher.data.PageEffect.Slide) return
    // A page a whole page away or more stays in its own place, off screen, and hidden. Moved over the page showing,
    // as Depth and Fade move it, it lingered there faintly at rest, and could even take taps meant for that page.
    if (a >= .999f) { alpha = 0f; return }
    when (effect) {
        com.zpic.launcher.data.PageEffect.Slide -> Unit
        // Pages lift away and come forward from the depth, both ways, gone entirely once a page away.
        com.zpic.launcher.data.PageEffect.Depth -> {
            translationX = size.width * o * .7f
            val k = 1f - .14f * a; scaleX = k; scaleY = k
            alpha = (1f - a * 1.15f).coerceAtLeast(0f)
        }
        com.zpic.launcher.data.PageEffect.Fade -> { translationX = size.width * o; alpha = (1f - a * 1.3f).coerceAtLeast(0f) }
        // The page leaving stays put and sinks; the next one slides over it, like cards on a pile.
        com.zpic.launcher.data.PageEffect.Stack -> if (o > 0f) {
            translationX = size.width * o
            val k = 1f - .1f * a; scaleX = k; scaleY = k
            alpha = 1f - a
        }
        // Both pages stay put: the one leaving grows a little as it fades, the one coming settles in from smaller.
        com.zpic.launcher.data.PageEffect.Zoom -> {
            translationX = size.width * o
            val k = if (o > 0f) 1f + .12f * a else 1f - .12f * a; scaleX = k; scaleY = k
            alpha = (1f - a * 1.25f).coerceAtLeast(0f)
        }
        com.zpic.launcher.data.PageEffect.Carousel -> {
            cameraDistance = 14f * density
            transformOrigin = TransformOrigin(if (o > 0f) 1f else 0f, .5f)
            rotationY = -32f * o
            val k = 1f - .06f * a; scaleX = k; scaleY = k
        }
    }
}

/** Most a dock can hold. Its icons shrink a little to fit; past about seven it scrolls sideways. */
const val DOCK_MAX = 12

/**
 * Text that grows with the phone's text size only so far: what sits in a fixed box (toolbar labels, Zpic's widgets)
 * was cut off or squashed at large sizes. Everywhere else text follows the setting fully.
 */
@Composable
internal fun CappedText(most: Float = 1.15f, content: @Composable () -> Unit) {
    val d = LocalDensity.current
    if (d.fontScale <= most) content()
    else CompositionLocalProvider(LocalDensity provides androidx.compose.ui.unit.Density(d.density, most), content = content)
}

/** Quick changes to one of home's own items, made in a sheet over home so arranging carries on. */
@Composable
private fun QuickSheet(kind: HomeKind, apps: List<AppEntry>, s: Settings, onMore: () -> Unit, onDismiss: () -> Unit) {
    val repo = (LocalContext.current.applicationContext as ZpicApp).settings
    val scheme = MaterialTheme.colorScheme
    androidx.compose.material3.ModalBottomSheet(onDismiss, sheetState = rememberFullSheetState()) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            @Composable fun heading(t: String) = Text(t, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.headlineSmall)
            @Composable fun section(t: String) = Text(t, Modifier.padding(top = 12.dp, bottom = 4.dp), style = MaterialTheme.typography.labelLarge, color = scheme.primary)
            when (kind) {
                HomeKind.Clock -> {
                    heading("Clock")
                    section("Colour")
                    var picking by remember { mutableStateOf(false) }
                    val tints = listOf(
                        com.zpic.launcher.data.ClockTint.Wallpaper to "Wallpaper colour", com.zpic.launcher.data.ClockTint.Ink to "White or black",
                        com.zpic.launcher.data.ClockTint.Primary to "Theme primary", com.zpic.launcher.data.ClockTint.Secondary to "Theme secondary",
                        com.zpic.launcher.data.ClockTint.Tertiary to "Theme tertiary",
                    )
                    tints.forEach { (t, name) -> PickRow(name, s.clockTint == t) { repo.update { it.copy(clockTint = t) } } }
                    PickRow(if (s.clockTint == com.zpic.launcher.data.ClockTint.Custom) "My own colour: ${hexOf(s.clockColor)}" else "My own colour", s.clockTint == com.zpic.launcher.data.ClockTint.Custom) { picking = true }
                    if (picking) ColorPickerSheet("Clock colour", s.clockColor, { picking = false }, autoLabel = null, live = { c -> repo.update { it.copy(clockTint = com.zpic.launcher.data.ClockTint.Custom, clockColor = c) } }) { c ->
                        picking = false
                        if (c != null) repo.update { it.copy(clockTint = com.zpic.launcher.data.ClockTint.Custom, clockColor = c) }
                    }
                    section("Style")
                    com.zpic.launcher.data.ClockStyle.entries.forEach { c -> PickRow(c.title, s.clock == c) { repo.update { it.copy(clock = c) } } }
                    val designs = clockDesigns[s.clock].orEmpty()
                    if (designs.size > 1) {
                        section("Design")
                        designs.forEach { d -> PickRow(d, s.clockDesign() == d) { repo.update { it.copy(clockVariants = it.clockVariants + (it.clock.name to d)) } } }
                    }

                }
                HomeKind.Intention -> {
                    heading("Today's intention")
                    var text by remember { mutableStateOf(s.intention) }
                    OutlinedTextField(
                        text, { text = it; repo.update { c -> c.copy(intention = it) } }, Modifier.fillMaxWidth(),
                        placeholder = { Text("The one thing that matters today") }, maxLines = 2,
                    )
                    Button(onDismiss, Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Done") }
                }
                HomeKind.Pins -> {
                    heading("Pinned apps")
                    val picked = remember { androidx.compose.runtime.mutableStateListOf<String>().apply { addAll(s.favorites) } }
                    AppChecklist(apps, s, picked, Modifier.heightIn(max = 420.dp))
                    Button({
                        // Kept in their order; newly picked ones go at the end.
                        repo.update { it.copy(favorites = it.favorites.filter { k -> k in picked } + picked.filter { k -> k !in it.favorites }) }
                        onDismiss()
                    }, Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(if (picked.isEmpty()) "Save (none pinned)" else "Save ${picked.size} apps") }
                }
                HomeKind.Shelf -> {
                    heading("Notification shelf")
                    section("Tapping an app")
                    PickRow("Shows its notifications", s.shelfTap == com.zpic.launcher.data.ShelfTap.Peek) { repo.update { it.copy(shelfTap = com.zpic.launcher.data.ShelfTap.Peek) } }
                    PickRow("Opens the app", s.shelfTap == com.zpic.launcher.data.ShelfTap.Open) { repo.update { it.copy(shelfTap = com.zpic.launcher.data.ShelfTap.Open) } }
                    section("Order")
                    PickRow("Newest first", s.shelfNewestFirst) { repo.update { it.copy(shelfNewestFirst = true) } }
                    PickRow("Oldest first", !s.shelfNewestFirst) { repo.update { it.copy(shelfNewestFirst = false) } }
                }
                else -> Unit
            }
            androidx.compose.material3.FilledTonalButton(onMore, Modifier.padding(top = 8.dp)) { Text("More settings") }
        }
    }
}

/** Icon colours for one app: [bg] as the icon's background, with a symbol that reads on it; glyph-only icons take [bg] itself. */
internal fun appIconColors(base: IconColors, bg: Int): IconColors {
    val c = Color(bg)
    val on = (if (c.luminance() > .5f) androidx.compose.ui.graphics.lerp(c, Color.Black, .78f) else androidx.compose.ui.graphics.lerp(c, Color.White, .85f)).toArgb()
    return base.copy(tonalBg = bg, tonalFg = on, surfaceBg = bg, surfaceFg = on, ghostFg = bg, duoBg = bg, duoA = on, duoB = androidx.compose.ui.graphics.lerp(Color(on), c, .4f).toArgb())
}

/** One home item's own colours: its text, and for a folder its tile. Each can go back to automatic. */
@Composable
private fun ItemColorSheet(cell: HomeCell, onDismiss: () -> Unit, onChange: (HomeCell) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var picking by remember { mutableStateOf<String?>(null) }
    val what = when (cell.kind) { HomeKind.App -> "App label"; HomeKind.Folder -> "Folder"; HomeKind.Pins -> "Pinned apps"; HomeKind.Intention -> "Intention"; else -> "Shelf" }
    androidx.compose.material3.ModalBottomSheet(onDismiss, sheetState = rememberFullSheetState()) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("$what colours", Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.headlineSmall)
            @Composable fun row(label: String, color: Int?, key: String) = Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { picking = key }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(32.dp).clip(CircleShape).background(color?.let { Color(it) } ?: scheme.surfaceVariant).border(1.dp, scheme.outline, CircleShape))
                Column(Modifier.padding(start = 16.dp)) {
                    Text(label, style = MaterialTheme.typography.bodyLarge)
                    Text(color?.let { hexOf(it) } ?: "Automatic", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
            if (cell.kind != HomeKind.Shelf) row(if (cell.kind == HomeKind.App || cell.kind == HomeKind.Folder) "Label" else "Text", cell.tint, "tint")
            if (cell.kind == HomeKind.Folder) row("Tile", cell.bg, "bg")
            if (cell.kind == HomeKind.App) row("Icon", cell.bg, "bg")
            if (cell.kind == HomeKind.App) Text("Full colour icons keep their own colours; every other icon style takes this one.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            if (cell.kind == HomeKind.Shelf) row("Background", cell.bg, "bg")
            Text("All of home's text can change colour at once under Settings, Look and feel, Your colours.", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
    when (picking) {
        "tint" -> ColorPickerSheet("${if (cell.kind == HomeKind.App || cell.kind == HomeKind.Folder) "Label" else "Text"} colour", cell.tint, { picking = null }, live = { c -> onChange(cell.copy(tint = c)) }) { c -> picking = null; onChange(cell.copy(tint = c)) }
        "bg" -> ColorPickerSheet(when (cell.kind) { HomeKind.Shelf -> "Shelf colour"; HomeKind.App -> "Icon colour"; else -> "Tile colour" }, cell.bg, { picking = null }, withAlpha = true, live = { c -> onChange(cell.copy(bg = c)) }) { c -> picking = null; onChange(cell.copy(bg = c)) }
    }
}

@Composable
private fun PickRow(label: String, on: Boolean, onPick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).selectable(on, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onPick).padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.RadioButton(on, null, Modifier.padding(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

/** The phone's own layout direction, for what's inside home items: the grid itself is always left to right. */
internal val LocalContentDirection = staticCompositionLocalOf { LayoutDirection.Ltr }

/**
 * Where a dropped app or folder settles: onto the app-sized grid, so icons line up in rows and columns. Anything
 * dropped onto what it would join (an app onto an app, a widget onto a widget) stays exactly where it was let go.
 */
internal fun snappedDrop(items: List<HomeCell>, c: HomeCell, cols: Int, rows: Int): HomeCell {
    if (c.kind != HomeKind.App && c.kind != HomeKind.Folder) return c
    if (mergeTarget(items, c, cols, rows) != null) return c
    val ax = appSpanX(cols); val ay = appSpanY(rows)
    return c.copy(col = ((c.col.toFloat() / ax).roundToInt() * ax).coerceIn(0, (cols - c.spanX).coerceAtLeast(0)), row = ((c.row.toFloat() / ay).roundToInt() * ay).coerceIn(0, (rows - c.spanY).coerceAtLeast(0)))
}

@Composable
private fun UndoChip(what: String, onUndo: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = CircleShape, color = scheme.inverseSurface, shadowElevation = 6.dp) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Removed $what", color = scheme.inverseOnSurface, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 180.dp))
            TextButton(onUndo) { Text("Undo", color = scheme.inversePrimary) }
        }
    }
}


@Composable
private fun Dock(
    apps: List<AppEntry>, s: Settings, colors: IconColors, onLaunch: Launch, onMenu: (AppEntry) -> Unit, editing: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val docked = remember(apps, s.dock) { s.dock.mapNotNull { k -> apps.firstOrNull { it.key == k } }.take(DOCK_MAX) }
    val panels = s.dockPanelList
    val motion = LocalMotion.current
    if (docked.isEmpty() && !s.dockSearch && panels.isEmpty() && !s.dockMusic) return
    val openSearch = LocalOpenSearch.current
    var panel by remember { mutableStateOf<DockPanel?>(null) }
    if (editing && panel != null) panel = null
    BackHandler(enabled = panel != null) { panel = null }
    // What's playing and the music player, kept as one item for the dock: it isn't on home's grid.
    val musicCell = remember { HomeCell("dock-music", HomeKind.Media, col = 0, row = 0, style = MusicStyle.Bar.name) }
    val background = when (s.dockStyle) {
        DockStyle.Plain -> Modifier
        DockStyle.Pill -> Modifier.clip(RoundedCornerShape(percent = 50)).background(s.dockColor?.let { Color(it) } ?: scheme.surfaceContainerHigh.copy(alpha = .72f * s.surfaceAlpha)).padding(vertical = 10.dp)
        DockStyle.Bar -> Modifier.clip(RoundedCornerShape(28.dp)).background(s.dockColor?.let { Color(it) } ?: scheme.surfaceContainerHigh.copy(alpha = .86f * s.surfaceAlpha)).padding(vertical = 14.dp)
    }
    // While arranging, the toolbar sits where the dock is, so the dock keeps its space (the page mustn't
    // resize) but steps aside. It's edited from the toolbar's Dock button instead.
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp).graphicsLayer { alpha = if (editing) 0f else 1f },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The panel and the music strip float over home just above the dock: they take no room from the page, so
        // home's items never shrink or move as they come and go.
        Box(Modifier.fillMaxWidth().layout { m, c ->
            val p = m.measure(c.copy(minHeight = 0, maxHeight = Constraints.Infinity))
            layout(p.width, 0) { p.place(0, -p.height) }
        }) {
            Column(Modifier.fillMaxWidth()) {
                DockPanelArea(panel, s) { panel = null }
                if (s.dockMusic && !editing) Box(Modifier.padding(bottom = 8.dp).animateContentSize(motion.layout())) { MusicWidget(musicCell, scheme.onSurface, s, dock = true) }
            }
        }
        val row = Modifier.fillMaxWidth().then(background)
        // The tap handlers outlive recompositions, so they call the latest launch, with the current pauses and limits.
        val launch by rememberUpdatedState(onLaunch)
        val menu by rememberUpdatedState(onMenu)
        val dockIcon: @Composable (AppEntry, Int) -> Unit = { a, size ->
            val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
            Box(
                Modifier.onPlaced { coords[0] = it }
                    .then(if (editing) Modifier else Modifier.combinedClickable(remember { MutableInteractionSource() }, null, onLongClick = { menu(a) }) { launch(a, coords[0]?.toRect()) }),
            ) { AppIcon(a, s, size, colors, named = true) }
        }
        // Icons shrink a little so the whole dock fits on screen; it scrolls only when they'd get too small to tap.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
        val slots = (docked.size + (if (s.dockSearch) 1 else 0) + panels.size).coerceAtLeast(1)
        val roomy = (maxWidth - 24.dp - 8.dp * (slots + 1)) / slots
        val size = minOf(s.iconSize.coerceAtMost(56), roomy.value.toInt())
        val scrolls = size < 40
        val shown = if (scrolls) s.iconSize.coerceAtMost(56) else size
        val icon: @Composable (AppEntry) -> Unit = { a -> dockIcon(a, shown) }
        // The search button: an icon's size, shape and tonal colours, so it sits with the apps as one of them.
        val search: @Composable () -> Unit = {
            Box(
                Modifier.size(shown.dp).clip(RoundedCornerShape(shown.dp * .3f)).background(Color(colors.tonalBg))
                    .then(if (editing) Modifier else Modifier.clickable(remember { MutableInteractionSource() }, null) { openSearch() })
                    .semantics { contentDescription = "Search" },
                Alignment.Center,
            ) { Icon(Icons.Outlined.Search, null, Modifier.size((shown * .46f).dp), tint = Color(colors.tonalFg)) }
        }
        val extras: @Composable () -> Unit = { panels.forEach { p -> DockPanelButton(p, panel == p, shown, colors, editing) { panel = if (panel == p) null else p } } }
        if (scrolls) Row(
            row.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically,
        ) { docked.forEach { icon(it) }; if (s.dockSearch) search(); extras() }
        else Row(row, horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) { docked.forEach { icon(it) }; if (s.dockSearch) search(); extras() }
        }
    }
}

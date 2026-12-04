package com.zpic.launcher.ui

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Build
import com.zpic.launcher.data.SpanLimits
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/*
 * Widgets describe their size in two ways: pixel minimums (every Android version) and, since Android 12,
 * a default size in launcher cells plus resize limits. Zpic's grid is finer than a launcher's, so both
 * are translated into Zpic cells here. Getting this wrong is what leaves widgets floating in empty space.
 *
 * An axis the widget can't be resized along keeps the widget's own size on it. Rounding that up to whole
 * launcher cells is what gave a one-line search bar three rows of empty space it could never shrink out of.
 */

/** Launcher cells a widget's targetCellWidth/Height are written against: a typical 4-wide, 5-tall phone grid. */
private const val LAUNCHER_COLS = 4f
private const val LAUNCHER_ROWS = 5f

/** What a widget declares about its size: pixels, launcher cells, and which ways it may be resized. */
data class WidgetSpec(
    val minWidth: Int,
    val minHeight: Int,
    val minResizeWidth: Int = 0,
    val minResizeHeight: Int = 0,
    val maxResizeWidth: Int = 0,
    val maxResizeHeight: Int = 0,
    val targetCellWidth: Int = 0,
    val targetCellHeight: Int = 0,
    val resizeX: Boolean = true,
    val resizeY: Boolean = true,
    /**
     * The margin Android's widget host puts around this widget, left plus right and top plus bottom, in px. The sizes
     * above are for the widget's own content, so its cell must be this much bigger: leaving it out is what gave a
     * widget at its smallest size 16 dp less than it needs, cutting off its bottom edge and rounded corners.
     */
    val padW: Int = 0,
    val padH: Int = 0,
)

/** The widget's own declaration, read once from the system, with the margin the host will give it. */
fun AppWidgetProviderInfo.spec(context: Context): WidgetSpec {
    val s = Build.VERSION.SDK_INT >= 31
    val pad = runCatching { AppWidgetHostView.getDefaultPaddingForWidget(context, provider, null) }.getOrNull()
    return WidgetSpec(
        minWidth = minWidth, minHeight = minHeight,
        minResizeWidth = minResizeWidth, minResizeHeight = minResizeHeight,
        maxResizeWidth = if (s) maxResizeWidth else 0, maxResizeHeight = if (s) maxResizeHeight else 0,
        targetCellWidth = if (s) targetCellWidth else 0, targetCellHeight = if (s) targetCellHeight else 0,
        resizeX = resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0,
        resizeY = resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0,
        padW = pad?.let { it.left + it.right } ?: 0, padH = pad?.let { it.top + it.bottom } ?: 0,
    )
}

/** The smallest content size, in px, the widget can draw itself at: its resize minimum where it resizes. */
fun WidgetSpec.smallestContent(): Pair<Int, Int> =
    (if (resizeX && minResizeWidth in 1 until minWidth) minResizeWidth else minWidth) to
        (if (resizeY && minResizeHeight in 1 until minHeight) minResizeHeight else minHeight)

private fun Int.cellsOf(px: Float) = ceil(this / px.coerceAtLeast(1f)).toInt()

/** The widget's own size along one axis, in Zpic cells: what it draws at when nobody resizes it. */
private fun natural(minPx: Int, targetCells: Int, cell: Float, count: Int, launcher: Float): Int =
    if (minPx > 0) minPx.cellsOf(cell).coerceIn(1, count)
    else (targetCells * count / launcher).roundToInt().coerceIn(1, count)

/** The size a new widget starts at, columns to rows: what it asks for, never smaller than it can render. */
fun widgetStartSpan(spec: WidgetSpec?, cellW: Float, cellH: Float, cols: Int, rows: Int): Pair<Int, Int> {
    if (spec == null) return cols to (rows / 4).coerceAtLeast(1)
    fun axis(contentPx: Int, target: Int, resizable: Boolean, cell: Float, count: Int, launcher: Float, pad: Int): Int {
        val minPx = if (contentPx > 0) contentPx + pad else 0
        val own = natural(minPx, target, cell, count, launcher)
        // Fixed along this axis: exactly its own size, as the system launcher would draw it.
        if (!resizable) return own
        if (target > 0) return (target * count / launcher).roundToInt().coerceIn(own, count)
        // Older widgets only give a minimum, written for a launcher's big cells. Round up to whole launcher cells
        // the way the system launcher does; the user can shrink it, since this axis resizes.
        return (minPx.cellsOf(cell * count / launcher) * count / launcher).roundToInt().coerceIn(own, count)
    }
    var x = axis(spec.minWidth, spec.targetCellWidth, spec.resizeX, cellW, cols, LAUNCHER_COLS, spec.padW)
    val y = axis(spec.minHeight, spec.targetCellHeight, spec.resizeY, cellH, rows, LAUNCHER_ROWS, spec.padH)
    // Three launcher cells of four leaves a one-cell gap nothing fits in, so take the whole width.
    if (spec.resizeX && x >= cols * 3 / 4) x = cols
    // Never wider or taller than the widget allows itself to be stretched.
    val most = widgetLimits(spec, cellW, cellH, cols, rows)
    return x.coerceAtMost(most.maxX.coerceAtLeast(1)) to y.coerceAtMost(most.maxY.coerceAtLeast(1))
}

/**
 * How far the user may resize a widget, from its own resize mode and limits. [current] is the widget as
 * placed: one placed taller or wider than its own size on an axis it can't resize may still shrink back to it.
 */
fun widgetLimits(spec: WidgetSpec?, cellW: Float, cellH: Float, cols: Int, rows: Int, current: com.zpic.launcher.data.HomeCell? = null): SpanLimits {
    if (spec == null) return SpanLimits()
    // Every size a widget declares is for its content; its cell also holds the host's margin around it.
    val ownX = natural(if (spec.minWidth > 0) spec.minWidth + spec.padW else 0, spec.targetCellWidth, cellW, cols, LAUNCHER_COLS)
    val ownY = natural(if (spec.minHeight > 0) spec.minHeight + spec.padH else 0, spec.targetCellHeight, cellH, rows, LAUNCHER_ROWS)
    val minX = if (!spec.resizeX) ownX else ((if (spec.minResizeWidth > 0) spec.minResizeWidth else spec.minWidth) + spec.padW).cellsOf(cellW).coerceIn(1, cols)
    val minY = if (!spec.resizeY) ownY else ((if (spec.minResizeHeight > 0) spec.minResizeHeight else spec.minHeight) + spec.padH).cellsOf(cellH).coerceIn(1, rows)
    val maxX = when {
        !spec.resizeX -> ownX
        spec.maxResizeWidth > 0 -> floor((spec.maxResizeWidth + spec.padW) / cellW).toInt().coerceIn(minX, cols)
        else -> cols
    }
    val maxY = when {
        !spec.resizeY -> ownY
        spec.maxResizeHeight > 0 -> floor((spec.maxResizeHeight + spec.padH) / cellH).toInt().coerceIn(minY, rows)
        else -> rows
    }
    return SpanLimits(
        minX, minY, maxX, maxY,
        canX = spec.resizeX || (current != null && current.spanX > ownX),
        canY = spec.resizeY || (current != null && current.spanY > ownY),
    )
}

/** A size as people say it: rows first, then columns. */
/** A size in app spaces, the unit people can see on the screen, rather than the fine grid's cells: "3 × 1½ apps". */
fun spanLabel(spanX: Int, spanY: Int, cols: Int, rows: Int): String {
    fun apps(span: Int, unit: Int): String {
        val v = span.toFloat() / unit.coerceAtLeast(1)
        val whole = kotlin.math.floor(v + .01f).toInt()
        val rest = v - whole
        return when {
            rest < .2f -> "$whole"
            rest < .7f -> if (whole == 0) "½" else "$whole½"
            else -> "${whole + 1}"
        }
    }
    return "${apps(spanX, com.zpic.launcher.data.appSpanX(cols))} × ${apps(spanY, com.zpic.launcher.data.appSpanY(rows))} apps"
}

/**
 * How to show a widget in a cell of [cellW] x [cellH] px when it needs at least [needW] x [needH] px to draw itself:
 * the scale (at most 1) and the size, in px, to lay it out at. Scaled, that size fills the cell exactly, so the widget
 * keeps its proportions and is never cut off or squeezed. A cell big enough is used as it is.
 */
fun widgetFit(cellW: Float, cellH: Float, needW: Float, needH: Float): Triple<Float, Int, Int> {
    val k = minOf(1f, if (needW > 0f) cellW / needW else 1f, if (needH > 0f) cellH / needH else 1f).coerceAtLeast(.25f)
    return Triple(k, (cellW / k).roundToInt().coerceAtLeast(1), (cellH / k).roundToInt().coerceAtLeast(1))
}

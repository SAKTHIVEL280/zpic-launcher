package com.zpic.launcher.ui

import android.appwidget.AppWidgetProviderInfo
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
)

/** The widget's own declaration, read once from the system. */
fun AppWidgetProviderInfo.spec(): WidgetSpec {
    val s = Build.VERSION.SDK_INT >= 31
    return WidgetSpec(
        minWidth = minWidth, minHeight = minHeight,
        minResizeWidth = minResizeWidth, minResizeHeight = minResizeHeight,
        maxResizeWidth = if (s) maxResizeWidth else 0, maxResizeHeight = if (s) maxResizeHeight else 0,
        targetCellWidth = if (s) targetCellWidth else 0, targetCellHeight = if (s) targetCellHeight else 0,
        resizeX = resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0,
        resizeY = resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0,
    )
}

private fun Int.cellsOf(px: Float) = ceil(this / px.coerceAtLeast(1f)).toInt()

/** The widget's own size along one axis, in Zpic cells: what it draws at when nobody resizes it. */
private fun natural(minPx: Int, targetCells: Int, cell: Float, count: Int, launcher: Float): Int =
    if (minPx > 0) minPx.cellsOf(cell).coerceIn(1, count)
    else (targetCells * count / launcher).roundToInt().coerceIn(1, count)

/** The size a new widget starts at, columns to rows: what it asks for, never smaller than it can render. */
fun widgetStartSpan(spec: WidgetSpec?, cellW: Float, cellH: Float, cols: Int, rows: Int): Pair<Int, Int> {
    if (spec == null) return cols to (rows / 4).coerceAtLeast(1)
    fun axis(minPx: Int, target: Int, resizable: Boolean, cell: Float, count: Int, launcher: Float): Int {
        val own = natural(minPx, target, cell, count, launcher)
        // Fixed along this axis: exactly its own size, as the system launcher would draw it.
        if (!resizable) return own
        if (target > 0) return (target * count / launcher).roundToInt().coerceIn(own, count)
        // Older widgets only give a minimum, written for a launcher's big cells. Round up to whole launcher cells
        // the way the system launcher does; the user can shrink it, since this axis resizes.
        return (minPx.cellsOf(cell * count / launcher) * count / launcher).roundToInt().coerceIn(own, count)
    }
    var x = axis(spec.minWidth, spec.targetCellWidth, spec.resizeX, cellW, cols, LAUNCHER_COLS)
    val y = axis(spec.minHeight, spec.targetCellHeight, spec.resizeY, cellH, rows, LAUNCHER_ROWS)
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
    val ownX = natural(spec.minWidth, spec.targetCellWidth, cellW, cols, LAUNCHER_COLS)
    val ownY = natural(spec.minHeight, spec.targetCellHeight, cellH, rows, LAUNCHER_ROWS)
    val minX = if (!spec.resizeX) ownX else (if (spec.minResizeWidth > 0) spec.minResizeWidth else spec.minWidth).cellsOf(cellW).coerceIn(1, cols)
    val minY = if (!spec.resizeY) ownY else (if (spec.minResizeHeight > 0) spec.minResizeHeight else spec.minHeight).cellsOf(cellH).coerceIn(1, rows)
    val maxX = when {
        !spec.resizeX -> ownX
        spec.maxResizeWidth > 0 -> floor(spec.maxResizeWidth / cellW).toInt().coerceIn(minX, cols)
        else -> cols
    }
    val maxY = when {
        !spec.resizeY -> ownY
        spec.maxResizeHeight > 0 -> floor(spec.maxResizeHeight / cellH).toInt().coerceIn(minY, rows)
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

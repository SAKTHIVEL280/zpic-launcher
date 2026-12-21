package com.zpic.launcher.data

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

enum class HomeKind { Clock, Pins, Intention, Widget, App, Folder, Shelf, Media, Battery, Calendar, Search, Agenda, Timer, Note, WorldClock, Countdown, Actions, Glance, Storage, Photo, ScreenTime, Games }

/** Zpic's own widgets: drawn by Zpic, sized freely, styled and coloured from the launcher's theme. */
val ZPIC_WIDGETS = setOf(
    HomeKind.Media, HomeKind.Battery, HomeKind.Calendar, HomeKind.Search, HomeKind.Agenda, HomeKind.Timer,
    HomeKind.Note, HomeKind.WorldClock, HomeKind.Countdown, HomeKind.Actions, HomeKind.Glance,
    HomeKind.Storage, HomeKind.Photo, HomeKind.ScreenTime, HomeKind.Games,
)
val HomeKind.isZpicWidget get() = this in ZPIC_WIDGETS

/** A rectangle of grid cells on one page. Items never overlap and always sit on the grid. */
@Serializable
data class HomeCell(
    val id: String,
    /** Defaulted so an item of a kind this version doesn't know (saved by a newer one) reads as an empty app, not a failure. */
    val kind: HomeKind = HomeKind.App,
    val page: Int = 0,
    val col: Int,
    val row: Int,
    val spanX: Int = 1,
    val spanY: Int = 1,
    val widgetId: Int = -1,
    val app: String? = null,
    val apps: List<String> = emptyList(),
    val title: String = "",
    val stack: List<Int> = emptyList(),
    /** For built-in widgets: which design, and which background, by name. Empty means the default. */
    val style: String = "",
    val look: String = "",
    /** For Zpic's widgets: a text colour and a background colour of your own, as ARGB. Null keeps the look's. */
    val tint: Int? = null,
    val bg: Int? = null,
    /** For Zpic's widgets: their corner radius in dp. Null keeps each design's own. */
    val radius: Int? = null,
    /**
     * For Zpic's widgets: their own options and content, by name: the accent, background strength and text size every
     * widget has, and what each keeps (a note's text, a timer's end, a world clock's city). See WidgetKit.
     */
    val opts: Map<String, String> = emptyMap(),
) {
    val resizable get() = kind != HomeKind.App && kind != HomeKind.Folder
}

/**
 * Home's grid is made of app spaces, each split in two both ways so widgets can be sized in half steps. An app takes
 * exactly one space, two steps by two, at every grid size: sized as a fraction of the page instead, an app took one
 * and a half spaces on some grids and stopped lining up with anything.
 */
fun appSpanX(cols: Int) = if (cols >= 6) 2 else 1
fun appSpanY(rows: Int) = if (rows >= 8) 2 else 1

/** Grid steps, in the even counts that make whole app spaces, within what home allows. */
fun evenSteps(v: Int, min: Int, max: Int) = (v + v % 2).coerceIn(min, max)
const val MIN_STEP_COLS = 6
const val MAX_STEP_COLS = 16
const val MIN_STEP_ROWS = 8
const val MAX_STEP_ROWS = 20

/**
 * Apps and folders put back on whole app spaces, a space each, the rest left where they are; anything that no longer
 * fits finds the nearest free room. Null when everything is already on the grid.
 */
fun alignedToAppSpaces(items: List<HomeCell>, cols: Int, rows: Int): List<HomeCell>? {
    val ax = appSpanX(cols); val ay = appSpanY(rows)
    fun off(c: HomeCell) = (c.kind == HomeKind.App || c.kind == HomeKind.Folder) && (c.spanX != ax || c.spanY != ay || c.col % ax != 0 || c.row % ay != 0)
    if (items.none(::off)) return null
    val keep = items.filterNot(::off)
    val moved = items.filter(::off).map { c ->
        c.copy(spanX = ax, spanY = ay, col = ((c.col.toFloat() / ax).roundToInt() * ax).coerceIn(0, cols - ax), row = ((c.row.toFloat() / ay).roundToInt() * ay).coerceIn(0, rows - ay))
    }
    return fitted(keep + moved, cols, rows)
}

/** Saved layouts from the coarse 5 by 6 grid: every cell splits in two, so nothing visibly moves. */
fun migrateGrid(s: Settings): Settings {
    if (s.gridScaled) return s
    val grid = s.grid ?: return s.copy(gridScaled = true)
    val cols = if (s.homeColumns == 10) 10 else s.homeColumns * 2
    val rows = if (s.homeRows == 12) 12 else s.homeRows * 2
    return s.copy(
        gridScaled = true, homeColumns = cols, homeRows = rows,
        grid = grid.map { it.copy(col = it.col * 2, row = it.row * 2, spanX = it.spanX * 2, spanY = it.spanY * 2) },
    )
}

fun defaultGrid(s: Settings): List<HomeCell> {
    val c = s.homeColumns; val r = s.homeRows
    val tall = r / 3
    return buildList {
        add(HomeCell("clock", HomeKind.Clock, col = 0, row = 0, spanX = (c * 3 / 5).coerceAtLeast(2), spanY = tall))
        if (s.widgetId != -1) add(HomeCell("w${s.widgetId}", HomeKind.Widget, col = 0, row = tall, spanX = c, spanY = tall, widgetId = s.widgetId))
        add(HomeCell("pins", HomeKind.Pins, col = 0, row = r - tall, spanX = (c * 3 / 5).coerceAtLeast(2), spanY = tall))
    }
}

/** The saved layout, fitted to the current grid so a smaller grid can't push anything off the page. */
fun gridOf(s: Settings): List<HomeCell> {
    val base = s.grid ?: defaultGrid(s)
    return fitted(base, s.homeColumns, s.homeRows)
}

/**
 * The layout moved to a grid of another size, every item keeping its place and size on screen. Each edge is
 * scaled, so neighbours stay neighbours; apps and folders take the new grid's app size, so icons stay uniform.
 * Without this a grid change kept cell counts, which stretched or squashed everything, and could squash a
 * one-row widget below the height it can draw at.
 */
fun regrid(items: List<HomeCell>, fromCols: Int, fromRows: Int, toCols: Int, toRows: Int): List<HomeCell> {
    if (fromCols == toCols && fromRows == toRows) return items
    fun scale(start: Int, span: Int, from: Int, to: Int): Pair<Int, Int> {
        val a = (start.toFloat() * to / from).roundToInt()
        val b = ((start + span).toFloat() * to / from).roundToInt()
        return a to (b - a).coerceAtLeast(1)
    }
    return fitted(
        items.map { c ->
            val (col, sx) = scale(c.col, c.spanX, fromCols, toCols)
            val (row, sy) = scale(c.row, c.spanY, fromRows, toRows)
            // Apps and folders land on a whole app space, never between two.
            if (c.kind == HomeKind.App || c.kind == HomeKind.Folder) {
                val ax = appSpanX(toCols); val ay = appSpanY(toRows)
                c.copy(col = ((col.toFloat() / ax).roundToInt() * ax).coerceIn(0, (toCols - ax).coerceAtLeast(0)), row = ((row.toFloat() / ay).roundToInt() * ay).coerceIn(0, (toRows - ay).coerceAtLeast(0)), spanX = ax, spanY = ay)
            }
            else c.copy(col = col, row = row, spanX = sx, spanY = sy)
        },
        toCols, toRows,
    )
}

fun fitted(items: List<HomeCell>, cols: Int, rows: Int): List<HomeCell> {
    val out = ArrayList<HomeCell>()
    for (raw in items) {
        val sx = raw.spanX.coerceIn(1, cols); val sy = raw.spanY.coerceIn(1, rows)
        val c = raw.copy(spanX = sx, spanY = sy, col = raw.col.coerceIn(0, cols - sx), row = raw.row.coerceIn(0, rows - sy))
        if (isFree(out, c)) out += c
        else {
            val spot = findFree(out, sx, sy, c.page, Int.MAX_VALUE / 2, cols, rows) ?: continue
            out += c.copy(page = spot.first, col = spot.second, row = spot.third)
        }
    }
    return out
}

private fun touches(a: HomeCell, b: HomeCell) = a.page == b.page &&
    a.col < b.col + b.spanX && b.col < a.col + a.spanX && a.row < b.row + b.spanY && b.row < a.row + a.spanY

fun isFree(items: List<HomeCell>, cell: HomeCell): Boolean = items.none { it.id != cell.id && touches(it, cell) }

/** First open spot of this size, searching from a page onward: page, col, row. */
fun findFree(items: List<HomeCell>, spanX: Int, spanY: Int, fromPage: Int, pages: Int, cols: Int, rows: Int): Triple<Int, Int, Int>? {
    val last = minOf(pages.toLong(), fromPage + 64L).toInt()
    for (p in fromPage until last) for (r in 0..rows - spanY) for (c in 0..cols - spanX) {
        val probe = HomeCell("?", HomeKind.App, p, c, r, spanX, spanY)
        if (isFree(items, probe)) return Triple(p, c, r)
    }
    return null
}

private var nextId = System.nanoTime()
fun newId(prefix: String) = "$prefix${nextId++}"

/** Places apps one by one in open cells, on the given page or the pages after it. */
fun addApps(items: List<HomeCell>, keys: List<String>, page: Int, cols: Int, rows: Int): List<HomeCell> {
    var out = items
    for (k in keys) {
        if (out.any { it.app == k || k in it.apps }) continue
        val spot = findFree(out, appSpanX(cols), appSpanY(rows), page, Int.MAX_VALUE / 2, cols, rows) ?: continue
        out = out + HomeCell(newId("a"), HomeKind.App, spot.first, spot.second, spot.third, appSpanX(cols), appSpanY(rows), app = k)
    }
    return out
}

fun addFolder(items: List<HomeCell>, keys: List<String>, title: String, page: Int, cols: Int, rows: Int): List<HomeCell> {
    val rest = items.filter { it.kind != HomeKind.App || it.app !in keys }
    val spot = findFree(rest, appSpanX(cols), appSpanY(rows), page, Int.MAX_VALUE / 2, cols, rows) ?: return items
    return rest + HomeCell(newId("f"), HomeKind.Folder, spot.first, spot.second, spot.third, appSpanX(cols), appSpanY(rows), apps = keys, title = title)
}

/**
 * Dropping an item. On an app, an app makes a folder; on a folder, it joins. Otherwise it takes the
 * cell if free, or the nearest free spot, or goes back where it came from.
 */
/**
 * What a drop would merge [moved] into, if anything: an app dropped on an app or folder joins it, a widget dropped
 * on a widget stacks on it. On a fine grid an item covers several cells, so what counts is where its centre lands.
 */
fun mergeTarget(items: List<HomeCell>, moved: HomeCell, cols: Int, rows: Int): HomeCell? {
    val at = moved.copy(col = moved.col.coerceIn(0, (cols - moved.spanX).coerceAtLeast(0)), row = moved.row.coerceIn(0, (rows - moved.spanY).coerceAtLeast(0)))
    val cx = at.col + at.spanX / 2; val cy = at.row + at.spanY / 2
    fun under(it: HomeCell) = it.id != moved.id && it.page == at.page && cx in it.col until it.col + it.spanX && cy in it.row until it.row + it.spanY
    return when {
        moved.kind == HomeKind.App && moved.app != null -> items.firstOrNull { under(it) && (it.kind == HomeKind.App || it.kind == HomeKind.Folder) }
        moved.kind == HomeKind.Widget -> items.firstOrNull { under(it) && it.kind == HomeKind.Widget }
        else -> null
    }
}

fun drop(items: List<HomeCell>, moved: HomeCell, cols: Int, rows: Int): List<HomeCell> {
    val rest = items.filter { it.id != moved.id }
    val at = moved.copy(col = moved.col.coerceIn(0, cols - moved.spanX), row = moved.row.coerceIn(0, rows - moved.spanY))
    val hit = mergeTarget(rest, moved, cols, rows)
    if (hit != null && moved.kind == HomeKind.App && moved.app != null) {
        when (hit.kind) {
            HomeKind.Folder -> return rest.map { if (it.id == hit.id) it.copy(apps = (it.apps + moved.app).distinct()) else it }
            else -> return rest.filter { it.id != hit.id } + hit.copy(id = newId("f"), kind = HomeKind.Folder, app = null, apps = listOfNotNull(hit.app, moved.app), title = "Folder")
        }
    }
    if (hit != null && moved.kind == HomeKind.Widget) return rest.map { if (it.id == hit.id) it.copy(stack = it.stack + moved.widgetId + moved.stack) else it }

    if (isFree(rest, at)) return rest + at
    var best: HomeCell? = null
    var bestGap = Int.MAX_VALUE
    for (r in 0..rows - at.spanY) for (c in 0..cols - at.spanX) {
        val probe = at.copy(col = c, row = r)
        if (isFree(rest, probe)) {
            val gap = kotlin.math.abs(c - at.col) + kotlin.math.abs(r - at.row)
            if (gap < bestGap) { bestGap = gap; best = probe }
        }
    }
    // No room anywhere on that page: on to the nearest page that has room, as the message after it says. It used to snap
    // back to where it started.
    return if (best != null) rest + best else placeNear(rest, at, cols, rows)
}

/** How far an item may be resized, in grid cells. Widgets bring their own limits; everything else is free. */
/**
 * [aspect], when above zero, is the width-to-height ratio in cells that the item's content keeps. A corner handle
 * then scales the item in that shape, so its content grows with the frame; edge handles still stretch one axis.
 */
data class SpanLimits(
    val minX: Int = 1, val minY: Int = 1, val maxX: Int = Int.MAX_VALUE, val maxY: Int = Int.MAX_VALUE,
    val canX: Boolean = true, val canY: Boolean = true, val aspect: Float = 0f,
)

/**
 * The cell after dragging one edge or corner. signX/signY say which edge moves: -1 left/top, 1 right/bottom,
 * 0 that axis stays put. Returns null when the result would leave the page, break the limits or overlap.
 */
fun resizedCell(
    items: List<HomeCell>, base: HomeCell, dCols: Int, dRows: Int, signX: Int, signY: Int, cols: Int, rows: Int,
    limits: SpanLimits = SpanLimits(),
): HomeCell? {
    var c = base.col; var r = base.row; var sx = base.spanX; var sy = base.spanY
    if (limits.aspect > 0f && signX != 0 && signY != 0) {
        // A corner of an item that keeps its shape: the axis pulled further (for its size) sets the scale, the other
        // follows. The opposite corner stays put. No pull at all changes nothing.
        if (dCols == 0 && dRows == 0) return base
        val wantX = (if (signX > 0) sx + dCols else sx - dCols).coerceAtLeast(1)
        val wantY = (if (signY > 0) sy + dRows else sy - dRows).coerceAtLeast(1)
        val byX = kotlin.math.abs(dCols).toFloat() / sx >= kotlin.math.abs(dRows).toFloat() / sy
        val nx = if (byX) wantX else (wantY * limits.aspect).roundToInt().coerceAtLeast(1)
        val ny = if (byX) (wantX / limits.aspect).roundToInt().coerceAtLeast(1) else wantY
        // Never below the smallest it can draw at, unless it was already smaller.
        if (nx < limits.minX.coerceAtMost(sx) || ny < limits.minY.coerceAtMost(sy)) return null
        if (signX < 0) c += sx - nx
        if (signY < 0) r += sy - ny
        sx = nx; sy = ny

        if (c < 0 || r < 0 || c + sx > cols || r + sy > rows) return null
        return base.copy(col = c, row = r, spanX = sx, spanY = sy).takeIf { isFree(items, it) }
    }
    if (signX != 0 && limits.canX) {
        val want = (if (signX > 0) sx + dCols else sx - dCols).coerceIn(limits.minX.coerceAtMost(sx), limits.maxX.coerceAtLeast(sx))
        if (signX < 0) c += sx - want
        sx = want
    }
    if (signY != 0 && limits.canY) {
        val want = (if (signY > 0) sy + dRows else sy - dRows).coerceIn(limits.minY.coerceAtMost(sy), limits.maxY.coerceAtLeast(sy))
        if (signY < 0) r += sy - want
        sy = want
    }
    if (sx < 1 || sy < 1 || c < 0 || r < 0 || c + sx > cols || r + sy > rows) return null
    return base.copy(col = c, row = r, spanX = sx, spanY = sy).takeIf { isFree(items, it) }
}

/**
 * Puts an item back as close to where it was as the page allows, never merging it into what's there now (that's
 * what dropping onto something does). Its size is first fitted to the grid, which may have changed since.
 */
fun placeNear(items: List<HomeCell>, cell: HomeCell, cols: Int, rows: Int): List<HomeCell> {
    val sx = cell.spanX.coerceIn(1, cols); val sy = cell.spanY.coerceIn(1, rows)
    val at = cell.copy(spanX = sx, spanY = sy, col = cell.col.coerceIn(0, cols - sx), row = cell.row.coerceIn(0, rows - sy))
    if (isFree(items, at)) return items + at
    var best: HomeCell? = null; var bestGap = Int.MAX_VALUE
    for (r in 0..rows - sy) for (c in 0..cols - sx) {
        val probe = at.copy(col = c, row = r)
        val gap = kotlin.math.abs(c - at.col) + kotlin.math.abs(r - at.row)
        if (gap < bestGap && isFree(items, probe)) { bestGap = gap; best = probe }
    }
    best?.let { return items + it }
    val spot = findFree(items, sx, sy, at.page, Int.MAX_VALUE / 2, cols, rows) ?: return items
    return items + at.copy(page = spot.first, col = spot.second, row = spot.third)
}

/**
 * The item trimmed to its content's shape ([aspect], width to height in cells): the same width with the height it
 * needs, or if that doesn't fit, the same height with the width it needs. Null if it already fits or neither does.
 */
fun fitToAspect(items: List<HomeCell>, cell: HomeCell, aspect: Float, cols: Int, rows: Int, minX: Int = 1, minY: Int = 1): HomeCell? {
    if (aspect <= 0f) return null
    // Rounded up, so the content is never made smaller, and once fitted it stays fitted (no Fit offered again).
    val tall = kotlin.math.ceil(cell.spanX / aspect - .05f).toInt().coerceIn(minY.coerceIn(1, rows), rows)
    val wide = kotlin.math.ceil(cell.spanY * aspect - .05f).toInt().coerceIn(minX.coerceIn(1, cols), cols)
    val options = listOf(
        cell.copy(spanY = tall, row = cell.row.coerceAtMost(rows - tall)),
        cell.copy(spanX = wide, col = cell.col.coerceAtMost(cols - wide)),
    )
    return options.firstOrNull { it != cell && it.col + it.spanX <= cols && it.row + it.spanY <= rows && isFree(items, it) && (it.spanX < cell.spanX || it.spanY < cell.spanY) }
}

/** The item stretched across the whole page width at the same height, if nothing is in the way. */
fun fullWidth(items: List<HomeCell>, cell: HomeCell, cols: Int): HomeCell? {
    if (cell.col == 0 && cell.spanX == cols) return null
    return cell.copy(col = 0, spanX = cols).takeIf { isFree(items, it) }
}

/**
 * Removing a page pulls later pages in; what sat on it moves to the page before (the first page's items to the
 * page after). The page receiving them keeps its own arrangement: each moved item takes the nearest free cell.
 */
fun removePage(items: List<HomeCell>, page: Int, cols: Int, rows: Int): List<HomeCell> {
    val into = (page - 1).coerceAtLeast(0)
    val stay = items.filter { it.page != page }.map { if (it.page > page) it.copy(page = it.page - 1) else it }
    val moved = items.filter { it.page == page }.map { it.copy(page = into) }
    return moved.fold(fitted(stay, cols, rows)) { out, m -> placeNear(out, m, cols, rows) }
}

/** A folder down to one app turns back into that app; an empty one goes. */
/**
 * What to do about the app keys home uses ([used]) that aren't [installed]: point one at its app's new launcher entry
 * when the app has exactly one (it switched icons or renamed its activity), drop one that's [gone] for good (uninstalled,
 * or its profile deleted), and leave the rest alone, like an app in a paused work profile, which comes back. A key maps
 * to its new key, or to null to drop it; keys left out stay as they are.
 */
fun appKeyChanges(used: Collection<String>, installed: Collection<String>, gone: (String) -> Boolean): Map<String, String?> = appKeyChanges(used, installed, gone, used)

/** As above, with [onHome] the keys home itself shows: only those count as an app already being there under its new key. */
fun appKeyChanges(used: Collection<String>, installed: Collection<String>, gone: (String) -> Boolean, onHome: Collection<String>): Map<String, String?> {
    fun app(k: String) = k.substringBefore('/') + "#" + k.substringAfterLast('#')
    val have = installed.toHashSet()
    val byApp = installed.groupBy(::app)
    val out = HashMap<String, String?>()
    for (k in used.toSet()) {
        if (k in have) continue
        val same = byApp[app(k)].orEmpty()
        when {
            // Already on home under its new key: the old one is a duplicate now.
            // Only what's on home counts as already there: a new key merely remembered elsewhere (a launch count) isn't.
            same.size == 1 -> out[k] = same[0].takeIf { it !in onHome }
            same.isEmpty() && gone(k) -> out[k] = null
        }
    }
    return out
}

fun withoutFromFolder(items: List<HomeCell>, folderId: String, key: String): List<HomeCell> = items.mapNotNull { c ->
    if (c.id != folderId) return@mapNotNull c
    val left = c.apps - key
    when (left.size) {
        0 -> null
        1 -> c.copy(id = newId("a"), kind = HomeKind.App, app = left[0], apps = emptyList(), title = "")
        else -> c.copy(apps = left)
    }
}

/** The shelf is a home item like any other, so its switch simply adds or removes it. */
fun withShelf(items: List<HomeCell>, on: Boolean, page: Int, cols: Int, rows: Int): List<HomeCell> {
    if (!on) return items.filter { it.kind != HomeKind.Shelf }
    if (items.any { it.kind == HomeKind.Shelf }) return items
    val sx = appSpanX(cols); val sy = appSpanY(rows) * 2
    val spot = findFree(items, sx, sy, page, Int.MAX_VALUE / 2, cols, rows) ?: return items
    return items + HomeCell(newId("shelf"), HomeKind.Shelf, spot.first, spot.second, spot.third, sx, sy)
}

enum class HomePreset(val title: String, val hint: String) {
    Minimal("Minimal", "A clock and your pinned list"),
    Focused("Focused", "Adds your intention and the notification shelf"),
    Stock("Stock", "A compact clock on top, with room for icons"),
}

/** Lays out the clock and text items for a preset. Apps, folders and widgets (Zpic's own too) stay and flow around them. */
fun applyPreset(items: List<HomeCell>, preset: HomePreset, cols: Int, rows: Int, page: Int = 0): List<HomeCell> {
    val wide = (cols * 3 / 5).coerceAtLeast(2)
    val tall = rows / 3
    val sx = appSpanX(cols); val sy = appSpanY(rows)
    val shapes = when (preset) {
        HomePreset.Minimal -> listOf(
            HomeCell("clock", HomeKind.Clock, col = 0, row = 0, spanX = wide, spanY = tall),
            HomeCell("pins", HomeKind.Pins, col = 0, row = rows - tall, spanX = wide, spanY = tall),
        )
        HomePreset.Focused -> listOf(
            HomeCell("clock", HomeKind.Clock, col = 0, row = 0, spanX = wide, spanY = tall),
            HomeCell("intention", HomeKind.Intention, col = 0, row = tall, spanX = cols, spanY = sy),
            HomeCell("pins", HomeKind.Pins, col = 0, row = rows - tall, spanX = wide, spanY = tall),
            HomeCell("shelf", HomeKind.Shelf, col = cols - sx, row = rows - sy * 2, spanX = sx, spanY = sy * 2),
        )
        HomePreset.Stock -> listOf(HomeCell("clock", HomeKind.Clock, col = 0, row = 0, spanX = cols, spanY = sy))
    }.map { sh ->
        // The new shapes keep what each item was given: its own colours, style and look.
        val was = items.firstOrNull { it.kind == sh.kind }
        sh.copy(page = page, tint = was?.tint, bg = was?.bg, style = was?.style.orEmpty(), look = was?.look.orEmpty())
    }
    val kept = items.filter {
        it.kind == HomeKind.App || it.kind == HomeKind.Folder || it.kind == HomeKind.Widget || it.kind.isZpicWidget
    }
    return fitted(shapes + kept, cols, rows)
}

/**
 * Takes a widget back out of a stack, into the nearest free spot: [which], the one showing, or else the last added.
 * The stack keeps the rest, in order.
 */
fun unstack(items: List<HomeCell>, id: String, cols: Int, rows: Int, which: Int? = null): List<HomeCell> {
    val c = items.firstOrNull { it.id == id } ?: return items
    if (c.stack.isEmpty()) return items
    val all = listOf(c.widgetId) + c.stack
    val target = which?.takeIf { it in all } ?: all.last()
    val rest = all - target
    val out = items.map { if (it.id == id) it.copy(widgetId = rest.first(), stack = rest.drop(1)) else it }
    val spot = findFree(out, c.spanX, c.spanY, c.page, Int.MAX_VALUE / 2, cols, rows) ?: return items
    // Its own id, even when it was the stack's first widget, whose id the stack keeps.
    val newId = "w$target".let { base -> if (out.any { it.id == base }) "$base-${all.size}-${rest.size}" else base }
    return out + HomeCell(newId, HomeKind.Widget, spot.first, spot.second, spot.third, c.spanX, c.spanY, widgetId = target)
}

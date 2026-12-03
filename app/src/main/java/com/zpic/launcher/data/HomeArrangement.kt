package com.zpic.launcher.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Gives a widget's binding back to the system once nothing on home shows that widget any more. */
fun interface WidgetBindings {
    fun release(widgetId: Int)
}

/**
 * The home screen's arrangement: its items, pages, main page, and the widget bindings its widgets hold.
 *
 * Every change to home goes through here, whichever screen asks for it, so the rules hold everywhere: items
 * never overlap or leave the grid, pages after a removed one move down (the main page with them), a removed
 * item can be put back until the next removal or until its undo window passes, and a widget's binding is
 * released exactly when its widget is gone for good. Positions are in Zpic's fine grid cells.
 */
class HomeArrangement(private val store: SettingsStore, private val bindings: WidgetBindings) {
    private val now get() = store.settings.value

    /** The items as laid out now, fitted to the grid. */
    val items: List<HomeCell> get() = gridOf(now)

    /** Pages to show: every page with something on it, and at least as many as were asked for. */
    fun pageCount(s: Settings = now): Int = (gridOf(s).maxOfOrNull { it.page + 1 } ?: 1).coerceAtLeast(s.homePages)

    private val pending = MutableStateFlow<HomeCell?>(null)

    /** The item removed last, while it can still be put back. */
    val undoable: StateFlow<HomeCell?> = pending

    private fun edit(change: (List<HomeCell>, Settings) -> List<HomeCell>) = store.update { it.copy(grid = change(gridOf(it), it)) }

    // ---- moving and changing items

    /** Puts an item down where it was dragged: onto an app it makes a folder, onto a folder it joins, onto a widget it stacks. */
    fun move(cell: HomeCell) = edit { g, s -> drop(g, cell, s.homeColumns, s.homeRows) }

    /** Swaps in a changed copy of an item: a new size, style or background. */
    fun replace(cell: HomeCell) = edit { g, _ -> g.map { if (it.id == cell.id) cell else it } }

    fun rename(id: String, title: String) = edit { g, _ -> g.map { if (it.id == id) it.copy(title = title) else it } }

    /** Whether the item can stretch across the whole page width where it is. */
    fun canWiden(cell: HomeCell): Boolean = fullWidth(items, cell, now.homeColumns) != null

    fun widen(id: String) = edit { g, s -> g.map { c -> if (c.id == id) fullWidth(g, c, s.homeColumns) ?: c else c } }

    /** Takes the last widget back out of a stack, into the nearest free spot. */
    fun unstack(id: String) = edit { g, s -> unstack(g, id, s.homeColumns, s.homeRows) }

    /** Takes an app out of a folder and gives it its own cell, on the folder's page if there's room. */
    fun takeOutOfFolder(folderId: String, key: String) = edit { g, s ->
        val page = g.firstOrNull { it.id == folderId }?.page ?: s.homeMain
        addApps(withoutFromFolder(g, folderId, key), listOf(key), page, s.homeColumns, s.homeRows)
    }

    // ---- removing, with undo

    /** Removes an item. It can be put back with [undo] until the next removal or until [settle] is called for it. */
    fun remove(id: String) {
        val gone = items.firstOrNull { it.id == id } ?: return
        // Only the latest removal can be undone, so an earlier one still waiting is final now.
        pending.value?.let(::release)
        pending.value = gone
        edit { g, _ -> g.filter { it.id != id } }
    }

    /** Puts the last removed item back, as close to where it was as the page allows. False if there's nothing to undo. */
    fun undo(): Boolean {
        val back = pending.value ?: return false
        pending.value = null
        // Placed, not dropped: dropping onto whatever took its cell meanwhile would fold it into a folder or stack.
        edit { g, s -> placeNear(g, back, s.homeColumns, s.homeRows) }
        return true
    }

    /** The undo window for [cell] has passed, so it's gone for good. Does nothing if it was undone or another removal came since. */
    fun settle(cell: HomeCell) {
        if (pending.compareAndSet(cell, null)) release(cell)
    }

    private fun release(c: HomeCell) {
        if (c.kind == HomeKind.Widget) (c.stack + c.widgetId).filter { it != -1 }.forEach(bindings::release)
    }

    // ---- adding

    /** Places apps one by one in open cells, on [page] or the pages after it. Returns the new items' ids. */
    fun addApps(keys: List<String>, page: Int = now.homeMain): List<String> {
        var added = emptyList<String>()
        edit { g, s ->
            val next = addApps(g, keys, page, s.homeColumns, s.homeRows)
            added = next.map { it.id } - g.map { it.id }.toSet()
            next
        }
        return added
    }

    /** Groups apps into a new folder, taking them off their own cells. Returns its id, or null if no page had room. */
    fun addFolder(keys: List<String>, title: String, page: Int = now.homeMain): String? {
        var added: String? = null
        edit { g, s ->
            val next = addFolder(g, keys, title, page, s.homeColumns, s.homeRows)
            added = next.firstOrNull { n -> n.kind == HomeKind.Folder && g.none { it.id == n.id } }?.id
            next
        }
        return added
    }

    /**
     * Adds one of Zpic's own items (a clock, the pinned list, a player…) at the largest size up to
     * [spanX]×[spanY] that fits on [page], down to half the width and one app tall. Returns its id.
     */
    fun addElement(kind: HomeKind, spanX: Int, spanY: Int, page: Int): String? {
        val rows = now.homeRows
        return place(HomeCell(newId(kind.name.lowercase()), kind, page, 0, 0, spanX, spanY), page, (spanX / 2).coerceAtLeast(1), appSpanY(rows).coerceAtMost(spanY))
    }

    /**
     * Puts a newly bound widget on [page] at [want] (columns to rows), or the largest size down to [min] that
     * still fits there, so a busy page doesn't send it elsewhere. Only a full page moves it on. If no page has
     * room the binding is released and null comes back; otherwise the new item's id.
     */
    fun placeWidget(widgetId: Int, page: Int, want: Pair<Int, Int>, min: Pair<Int, Int>): String? {
        val id = place(HomeCell("w$widgetId", HomeKind.Widget, page, 0, 0, want.first, want.second, widgetId = widgetId), page, min.first, min.second)
        if (id == null) bindings.release(widgetId)
        return id
    }

    private fun place(cell: HomeCell, page: Int, minX: Int, minY: Int): String? {
        var placed: String? = null
        edit { g, s ->
            val cols = s.homeColumns; val rows = s.homeRows
            val wantX = cell.spanX.coerceIn(1, cols); val wantY = cell.spanY.coerceIn(1, rows)
            val sizes = buildList { for (x in wantX downTo minX.coerceIn(1, wantX)) for (y in wantY downTo minY.coerceIn(1, wantY)) add(x to y) }
                .sortedWith(compareByDescending<Pair<Int, Int>> { it.first * it.second }.thenByDescending { it.first })
            val here = sizes.firstNotNullOfOrNull { (x, y) -> findFree(g, x, y, page, page + 1, cols, rows)?.let { Triple(it, x, y) } }
            val (spot, x, y) = here ?: findFree(g, wantX, wantY, page, Int.MAX_VALUE / 2, cols, rows)?.let { Triple(it, wantX, wantY) } ?: return@edit g
            placed = cell.id
            g + cell.copy(page = spot.first, col = spot.second, row = spot.third, spanX = x, spanY = y)
        }
        return placed
    }

    // ---- pages and whole-screen changes

    /** Adds an empty page at the end and returns its number. */
    fun addPage(): Int {
        var added = 0
        store.update { added = pageCount(it); it.copy(homePages = added + 1) }
        return added
    }

    /** Removes a page; what sat on it moves to the page before. Pages after it move down by one, the main page included. */
    fun deletePage(at: Int) = store.update {
        val pages = pageCount(it)
        if (pages <= 1 || at !in 0 until pages) it
        else {
            val main = if (at < it.homeMain) it.homeMain - 1 else it.homeMain
            it.copy(grid = removePage(gridOf(it), at, it.homeColumns, it.homeRows), homePages = pages - 1, homeMain = main.coerceIn(0, pages - 2))
        }
    }

    /** Changes the grid's density; a dimension left out stays. Everything already placed keeps its place and size on screen. */
    fun setGrid(cols: Int? = null, rows: Int? = null) = store.update {
        val c = cols ?: it.homeColumns; val r = rows ?: it.homeRows
        // A home still on the default layout has no saved grid: the default is built for whatever grid is set.
        it.copy(homeColumns = c, homeRows = r, grid = it.grid?.let { _ -> regrid(gridOf(it), it.homeColumns, it.homeRows, c, r) })
    }

    /** The page the home button returns to. */
    fun makeMain(page: Int) = store.update { it.copy(homeMain = page.coerceIn(0, pageCount(it) - 1)) }

    /** Lays the clock and text items out as [preset] does; apps, folders and widgets stay and flow around them. */
    fun applyPreset(preset: HomePreset) = edit { g, s -> applyPreset(g, preset, s.homeColumns, s.homeRows) }

    /** Adds the notification shelf, or takes it away. */
    fun setShelf(on: Boolean) = edit { g, s -> withShelf(g, on, s.homeMain, s.homeColumns, s.homeRows) }

    /** Puts everything back in its default place, releasing every widget the default layout doesn't show. */
    fun reset() {
        val s = now
        pending.value?.let(::release)
        pending.value = null
        items.filter { it.kind == HomeKind.Widget }.flatMap { it.stack + it.widgetId }.filter { it != -1 && it != s.widgetId }.forEach(bindings::release)
        store.update { it.copy(grid = null, homePages = 1, homeMain = 0) }
    }
}

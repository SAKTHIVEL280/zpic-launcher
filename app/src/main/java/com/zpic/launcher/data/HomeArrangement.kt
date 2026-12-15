package com.zpic.launcher.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest

/** How long a removal can be undone, ms. */
const val UNDO_WINDOW_MS = 5000L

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

    /** The grid's size now, in fine cells. */
    val columns: Int get() = now.homeColumns
    val rows: Int get() = now.homeRows

    /** The layout is locked: nothing on home can be moved, resized or removed. */
    val locked: Boolean get() = now.lockLayout

    /** Pages to show: every page with something on it, and at least as many as were asked for. */
    fun pageCount(s: Settings = now): Int = (gridOf(s).maxOfOrNull { it.page + 1 } ?: 1).coerceAtLeast(s.homePages)

    private val pending = MutableStateFlow<HomeCell?>(null)

    /** The item removed last, while it can still be put back. */
    val undoable: StateFlow<HomeCell?> = pending

    /**
     * The layout as it was on each grid size passed through since the last edit. Converting between sizes rounds,
     * so going 10 × 12 to 4 × 6 and back would otherwise leave things moved; this way the way back is exact.
     */
    private val bySize = HashMap<Pair<Int, Int>, List<HomeCell>>()

    private fun edit(change: (List<HomeCell>, Settings) -> List<HomeCell>) = store.update {
        bySize.clear()
        val grid = change(gridOf(it), it)
        // A page something was put on stays a page, so moving its last item away doesn't make it vanish under you.
        it.copy(grid = grid, homePages = it.homePages.coerceAtLeast(grid.maxOfOrNull { c -> c.page + 1 } ?: 1))
    }

    // ---- moving and changing items

    /** Puts an item down where it was dragged: onto an app it makes a folder, onto a folder it joins, onto a widget it stacks. */
    fun move(cell: HomeCell) = edit { g, s -> drop(g, cell, s.homeColumns, s.homeRows) }

    /** Swaps in a changed copy of an item: a new size, style or background. */
    fun replace(cell: HomeCell) = edit { g, _ -> g.map { if (it.id == cell.id) cell else it } }

    /** Changes one item from its latest state, so a widget saving its own options never overwrites a newer move. */
    fun change(id: String, f: (HomeCell) -> HomeCell) = edit { g, _ -> g.map { if (it.id == id) f(it) else it } }

    /**
     * Swaps in a restyled item, growing it to at least [minX]×[minY] if the new style needs more room: from where it
     * is, toward whichever side is free. False if there was no room to grow it (it keeps its size then).
     */
    fun restyle(cell: HomeCell, minX: Int, minY: Int): Boolean {
        var grown = true
        edit { g, s ->
            val cols = s.homeColumns; val rows = s.homeRows
            val sx = maxOf(cell.spanX, minX).coerceAtMost(cols); val sy = maxOf(cell.spanY, minY).coerceAtMost(rows)
            val rest = g.filter { it.id != cell.id }
            if (sx == cell.spanX && sy == cell.spanY) return@edit rest + cell
            val tries = buildList {
                for (dc in 0..(sx - cell.spanX)) for (dr in 0..(sy - cell.spanY))
                    add(cell.copy(col = (cell.col - dc).coerceIn(0, cols - sx), row = (cell.row - dr).coerceIn(0, rows - sy), spanX = sx, spanY = sy))
            }
            val fit = tries.firstOrNull { isFree(rest, it) }
            if (fit == null) grown = false
            g.map { if (it.id == cell.id) fit ?: cell else it }
        }
        return grown
    }

    /** Changes every item at once, such as giving all Zpic widgets the same colours. */
    fun updateAll(change: (HomeCell) -> HomeCell) = edit { g, _ -> g.map(change) }

    fun rename(id: String, title: String) = edit { g, _ -> g.map { if (it.id == id) it.copy(title = title) else it } }

    /** Whether the item can stretch across the whole page width where it is. */
    fun canWiden(cell: HomeCell): Boolean = fullWidth(items, cell, now.homeColumns) != null

    fun widen(id: String) = edit { g, s -> g.map { c -> if (c.id == id) fullWidth(g, c, s.homeColumns) ?: c else c } }

    /** Takes the last widget back out of a stack, into the nearest free spot. */
    fun unstack(id: String, which: Int? = null) = edit { g, s -> unstack(g, id, s.homeColumns, s.homeRows, which) }

    /** Takes an app out of a folder and gives it its own cell, as close to the folder as there's room. */
    fun takeOutOfFolder(folderId: String, key: String) = edit { g, s ->
        val folder = g.firstOrNull { it.id == folderId }
        val rest = withoutFromFolder(g, folderId, key)
        if (folder == null) addApps(rest, listOf(key), s.homeMain, s.homeColumns, s.homeRows)
        else placeNear(rest, HomeCell(newId("a"), HomeKind.App, folder.page, folder.col, folder.row, appSpanX(s.homeColumns), appSpanY(s.homeRows), app = key), s.homeColumns, s.homeRows)
    }

    /** Whether an app already has a place on home, on its own or in a folder. */
    fun holds(key: String): Boolean = items.any { it.app == key || key in it.apps }

    /** Takes apps that are gone for good off home, out of folders, the dock and the pinned list. */
    /** Every app key home refers to: its apps, the apps in its folders, the dock and the pinned list. */
    /** App keys home itself shows: its cells, the dock, the pinned list. */
    fun homeAppKeys(): Set<String> = now.let { s -> gridOf(s).flatMap { c -> listOfNotNull(c.app) + c.apps }.toSet() + s.dock + s.favorites }

    fun usedAppKeys(): Set<String> = now.let { s ->
        gridOf(s).flatMap { c -> listOfNotNull(c.app) + c.apps }.toSet() + s.dock + s.favorites +
            // Everything else that remembers an app by its key: an app whose launcher entry changed (an update renaming
            // it) used to come out of hiding, lose its pause, its group, folder and slot.
            s.hidden + s.distracting + s.modes.flatMap { it.hidden } + s.drawerFolders.flatMap { it.apps } +
            s.groupOverrides.keys + s.groupAppOrder.values.flatten() + s.customSlots.keys + s.appDouble.keys + s.appDouble.values +
            s.iconOverrides.keys + s.launchCounts.keys + s.openCounts.keys + s.recents.map { it.key }
    }

    /** Applies [appKeyChanges]: each key to its new one, or removed where it maps to null. */
    fun rekeyApps(changes: Map<String, String?>) {
        if (changes.isEmpty()) return
        val drop = changes.filterValues { it == null }.keys
        if (drop.isNotEmpty()) forgetApps { it in drop }
        val moved = changes.mapNotNull { (k, v) -> v?.let { k to it } }.toMap()
        if (moved.isEmpty()) return
        store.update { s ->
            bySize.clear()
            val g = gridOf(s).map { c -> c.copy(app = c.app?.let { moved[it] ?: it }, apps = c.apps.map { moved[it] ?: it }) }
            s.copy(
                grid = if (s.grid == null) null else g,
                dock = s.dock.map { moved[it] ?: it }, favorites = s.favorites.map { moved[it] ?: it },
                renamed = s.renamed.mapKeys { (k, _) -> moved[k] ?: k },
                hidden = s.hidden.map { moved[it] ?: it }.toSet(), distracting = s.distracting.map { moved[it] ?: it }.toSet(),
                modes = s.modes.map { m -> m.copy(hidden = m.hidden.map { moved[it] ?: it }.toSet()) },
                drawerFolders = s.drawerFolders.map { f -> f.copy(apps = f.apps.map { moved[it] ?: it }) },
                groupOverrides = s.groupOverrides.mapKeys { (k, _) -> moved[k] ?: k },
                groupAppOrder = s.groupAppOrder.mapValues { (_, v) -> v.map { moved[it] ?: it } },
                customSlots = s.customSlots.mapKeys { (k, _) -> moved[k] ?: k },
                appDouble = s.appDouble.entries.associate { (k, v) -> (moved[k] ?: k) to (moved[v] ?: v) },
                iconOverrides = s.iconOverrides.mapKeys { (k, _) -> moved[k] ?: k },
                launchCounts = s.launchCounts.mapKeys { (k, _) -> moved[k] ?: k },
                openCounts = s.openCounts.mapKeys { (k, _) -> moved[k] ?: k },
                recents = s.recents.map { r -> r.copy(key = moved[r.key] ?: r.key) },
            )
        }
    }

    fun forgetApps(gone: (String) -> Boolean) = store.update { s ->
        bySize.clear()
        var g = gridOf(s).filter { !(it.kind == HomeKind.App && it.app != null && gone(it.app)) }
        // One app at a time, each time finding the folder afresh: a folder down to one app becomes an app cell with a new
        // id, and the old id then matched nothing, leaving a cell for an app that's gone.
        repeat(200) {
            val f = g.firstOrNull { it.kind == HomeKind.Folder && it.apps.any(gone) } ?: return@repeat
            g = withoutFromFolder(g, f.id, f.apps.first(gone))
        }
        g = g.filter { !(it.kind == HomeKind.App && it.app != null && gone(it.app)) }
        s.copy(grid = if (s.grid == null) null else g, dock = s.dock.filterNot(gone), favorites = s.favorites.filterNot(gone))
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
        // The clock, pinned list, shelf and intention are one of a kind: put back after another was added meanwhile, home
        // had two (sharing one id).
        if (back.kind in setOf(HomeKind.Clock, HomeKind.Pins, HomeKind.Shelf, HomeKind.Intention) && gridOf(store.settings.value).any { it.kind == back.kind }) return false
        // Placed, not dropped: dropping onto whatever took its cell meanwhile would fold it into a folder or stack.
        edit { g, s -> placeNear(g, back, s.homeColumns, s.homeRows) }
        return true
    }

    /** The undo window for [cell] has passed, so it's gone for good. Does nothing if it was undone or another removal came since. */
    fun settle(cell: HomeCell) {
        if (pending.compareAndSet(cell, null)) release(cell)
    }

    /**
     * Keeps the undo window, for as long as it runs: each removal can be undone for [window] ms and is then settled.
     * Run it while home is on screen; a removal made while it isn't running waits until it runs again.
     */
    suspend fun keepUndoWindow(window: Long = UNDO_WINDOW_MS) {
        pending.collectLatest { c -> if (c != null) { delay(window); settle(c) } }
    }

    private fun release(c: HomeCell) {
        if (c.kind != HomeKind.Widget) return
        val ids = (c.stack + c.widgetId).filter { it != -1 }
        ids.forEach(bindings::release)
        // The default layout would otherwise bring back the widget that was just let go.
        if (now.widgetId in ids) store.update { it.copy(widgetId = -1) }
    }

    /** Every widget binding home holds now. */
    fun widgetIds(): Set<Int> = items.filter { it.kind == HomeKind.Widget }.flatMap { it.stack + it.widgetId }.filter { it != -1 }.toSet()

    /** Releases those of [before] that nothing on home shows any more, such as after a restore replaced the layout. */
    fun releaseGone(before: Set<Int>) = (before - widgetIds()).forEach(bindings::release)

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
    fun addElement(kind: HomeKind, spanX: Int, spanY: Int, page: Int, min: Pair<Int, Int>? = null, style: String? = null): String? {
        val rows = now.homeRows
        // Never below [min], the smallest the item can draw everything at; it starts at least that big.
        val minX = maxOf((spanX / 2).coerceAtLeast(1), min?.first ?: 1); val minY = maxOf(appSpanY(rows).coerceAtMost(spanY), min?.second ?: 1)
        return place(HomeCell(newId(kind.name.lowercase()), kind, page, 0, 0, maxOf(spanX, minX), maxOf(spanY, minY), style = style.orEmpty()), page, minX, minY)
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

    /**
     * Removes a page; what sat on it moves to the page before. Pages after it move down by one, the main page
     * included, and deleting the main page makes the page its items went to the main one.
     */
    fun deletePage(at: Int): Boolean {
        var done = false
        bySize.clear()
        store.update {
            val pages = pageCount(it)
            if (pages <= 1 || at !in 0 until pages) return@update it
            val grid = removePage(gridOf(it), at, it.homeColumns, it.homeRows)
            // When the other pages can't take its items they'd spill onto a page again, and it would seem to come back.
            if ((grid.maxOfOrNull { c -> c.page + 1 } ?: 1) > pages - 1) return@update it
            done = true
            val main = if (at <= it.homeMain) (it.homeMain - 1).coerceAtLeast(0) else it.homeMain
            it.copy(grid = grid, homePages = pages - 1, homeMain = main.coerceIn(0, pages - 2))
        }
        // An item waiting for undo goes back to where its page is now.
        if (done) pending.value = pending.value?.let { p -> if (p.page >= at) p.copy(page = (p.page - 1).coerceAtLeast(0)) else p }
        return done
    }

    /** Changes the grid's density; a dimension left out stays. Everything already placed keeps its place and size on screen. */
    fun setGrid(cols: Int? = null, rows: Int? = null) = store.update {
        val c = cols ?: it.homeColumns; val r = rows ?: it.homeRows
        if (c == it.homeColumns && r == it.homeRows) return@update it
        // A home still on the default layout has no saved grid: the default is built for whatever grid is set.
        if (it.grid == null) return@update it.copy(homeColumns = c, homeRows = r)
        // Changed since by something else (a restored backup, a shared layout, resetting colours): the layouts kept for
        // other sizes are from before it, and stepping back to one brought the old layout back.
        if (gridOf(it) != lastSized) bySize.clear()
        bySize[it.homeColumns to it.homeRows] = gridOf(it)
        val back = bySize[c to r]
        val next = back ?: regrid(gridOf(it), it.homeColumns, it.homeRows, c, r)
        it.copy(homeColumns = c, homeRows = r, grid = next).also { n -> lastSized = gridOf(n) }
    }

    /** The layout as the last size change left it, to tell whether something else has changed it since. */
    private var lastSized: List<HomeCell>? = null

    /**
     * Puts a home made on an uneven grid onto whole app spaces: an even number of steps each way, and every app and
     * folder on a space of its own, so they line up with the dots shown while arranging. A home already on the grid,
     * the default one included, is left exactly as it is.
     */
    fun alignToAppSpaces() {
        val s = now
        val c = evenSteps(s.homeColumns, MIN_STEP_COLS, MAX_STEP_COLS); val r = evenSteps(s.homeRows, MIN_STEP_ROWS, MAX_STEP_ROWS)
        if (c != s.homeColumns || r != s.homeRows) setGrid(c, r)
        store.update { st ->
            val g = st.grid ?: return@update st
            val fixed = alignedToAppSpaces(g, st.homeColumns, st.homeRows) ?: return@update st
            bySize.clear()
            st.copy(grid = fixed)
        }
    }

    /** The page the home button returns to. */
    fun makeMain(page: Int) = store.update { it.copy(homeMain = page.coerceIn(0, pageCount(it) - 1)) }

    /** Lays the clock and text items out as [preset] does; apps, folders and widgets stay and flow around them. */
    fun applyPreset(preset: HomePreset) = edit { g, s -> applyPreset(g, preset, s.homeColumns, s.homeRows, s.homeMain) }

    /** Adds the notification shelf, or takes it away. */
    fun setShelf(on: Boolean) = edit { g, s -> withShelf(g, on, s.homeMain, s.homeColumns, s.homeRows) }

    /** Puts everything back in its default place, releasing every widget the default layout doesn't show. */
    fun reset() {
        val s = now
        pending.value?.let(::release)
        pending.value = null
        bySize.clear()
        items.filter { it.kind == HomeKind.Widget }.flatMap { it.stack + it.widgetId }.filter { it != -1 && it != s.widgetId }.forEach(bindings::release)
        store.update { it.copy(grid = null, homePages = 1, homeMain = 0) }
    }
}

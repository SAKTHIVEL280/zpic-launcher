package com.zpic.launcher.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.zpic.launcher.data.ClockFit
import com.zpic.launcher.data.ClockStyle
import com.zpic.launcher.data.HomeArrangement
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.ZPIC_WIDGETS
import com.zpic.launcher.data.appSpanX
import com.zpic.launcher.data.appSpanY
import com.zpic.launcher.data.drop
import com.zpic.launcher.data.fitToAspect
import com.zpic.launcher.data.isFree
import com.zpic.launcher.data.mergeTarget
import kotlin.math.roundToInt

/**
 * Arranging home, from opening arrange mode to Done: what's selected, what's lifted and carried (between pages too),
 * what's being resized, and the rules for putting things down. Every way of moving an item (dragging it on a page,
 * picking it up from the resting home screen, holding an Android widget) goes through here, so they all land the same
 * way: snapped to the app grid, joining what they're dropped on, sent on when the page is full. Changes to home itself
 * go to [home]; the screen only measures the page ([pageSize], [zoom], [natural]), feeds touches in and draws what
 * this holds.
 *
 * State is Compose state, so the screen redraws as it changes; everything else reads it, and only this changes it.
 */
class ArrangeSession(private val home: HomeArrangement) {
    /** Arrange mode is open. */
    var editing by mutableStateOf(false)
        private set
    /** The item picked, whose frame, handles and actions show. */
    var selected by mutableStateOf<String?>(null)
        private set
    /** The item being carried, as it was when picked up; null when nothing is. */
    var lifted by mutableStateOf<HomeCell?>(null)
        private set
    /** How far the carried item has moved from where it was picked up, px. */
    var liftOffset by mutableStateOf(Offset.Zero)
        private set
    /** The page the carried item is over. */
    var liftPage by mutableIntStateOf(0)
        private set
    /** Where in the carried item the finger is, px from its left, so edge paging follows the finger rather than the item's middle. */
    var grabX by mutableFloatStateOf(0f)
        private set
    /** The selected item at the size its handles are pulling it to, while they are. */
    var resizing by mutableStateOf<HomeCell?>(null)
        private set
    /**
     * An item picked up from the resting home screen is being carried. Arranging waits to zoom the page out until it's
     * put down: zooming under a still finger left the item trailing away from it.
     */
    var holdZoom by mutableStateOf(false)
        private set
    /** An item just added or picked up somewhere: home turns to its page once it's laid out there. */
    var reveal by mutableStateOf<String?>(null)
        private set
    /** What the last drop did that should be said: sent on to another page, or a new folder to name. Cleared by [seen]. */
    var dropped by mutableStateOf<Dropped?>(null)
        private set

    /** The grid-size control is open: the grid shows, so a change can be seen. */
    var gridPanel by mutableStateOf(false)
    /** The page's real size in px, unaffected by the arrange zoom. Measured by the screen. */
    var pageSize by mutableStateOf(IntSize.Zero)
    /** How far arranging has zoomed the page out (1 at rest). Handles and the action bar are scaled back up by it. */
    var zoom by mutableFloatStateOf(1f)
    /** Each scaled item's content size in px, as last laid out. Not state: it's only read when resizing or fitting. */
    val natural = HashMap<String, Pair<Int, Int>>()

    /** What a drop did, when it's worth saying. */
    data class Dropped(val cell: HomeCell, val sentTo: Int?, val newFolder: HomeCell?)

    /** Where a carried item would land if let go now, and what it would join there (marked instead), if anything. */
    data class Landing(val at: HomeCell?, val joins: HomeCell?)

    private val cellW get() = pageSize.width.toFloat() / home.columns
    private val cellH get() = pageSize.height.toFloat() / home.rows

    // ---- arrange mode

    fun open(id: String? = null) { editing = true; selected = id; reveal = id }

    // holdZoom too: left set by a carry that never ended, the next arrange wouldn't zoom out, leaving the page under its bars.
    fun close() { editing = false; selected = null; lifted = null; resizing = null; holdZoom = false; gridPanel = false }

    fun select(id: String?) { selected = id }

    /** A tap on an item: picks it, or lets go of it if it was picked. */
    fun toggle(id: String) { selected = if (selected == id) null else id }

    /** A tap at [x], [y] px on [page]: picks what's there, or nothing. */
    fun selectAt(page: Int, x: Float, y: Float) {
        val cw = cellW; val ch = cellH
        selected = home.items.firstOrNull { it.page == page && x >= it.col * cw && x < (it.col + it.spanX) * cw && y >= it.row * ch && y < (it.row + it.spanY) * ch }?.id
    }

    /** Turns home to [id]'s page once it's laid out (see [reveal]). */
    fun show(id: String) { reveal = id }

    /** Home has turned to what [reveal] asked for. */
    fun revealed() { reveal = null }

    /**
     * Home's pages came to rest on [page]. The selection belongs to its page: turning to another lets go of it, so the
     * hint and the item's actions never speak for something you can't see. Not while carrying or revealing.
     */
    fun pageSettled(page: Int) {
        val sel = selected ?: return
        if (lifted == null && reveal == null && home.items.firstOrNull { it.id == sel }?.page != page) selected = null
    }

    /** Removes [id] from home (it can be undone for a while) and lets go of it. */
    fun remove(id: String) { home.remove(id); if (selected == id) selected = null }

    // ---- carrying

    /**
     * Picks [cell] up to carry it, the finger [grabX] px from its left and already [offset] along. From the resting home
     * screen this opens arrange mode with it picked, and holds the zoom until it's put down. False on a locked layout.
     */
    fun pickUp(cell: HomeCell, grabX: Float, offset: Offset = Offset.Zero): Boolean {
        if (home.locked) return false
        if (!editing) { holdZoom = true; open(cell.id) } else selected = cell.id
        lifted = cell; liftOffset = offset; liftPage = cell.page; this.grabX = grabX
        return true
    }

    /** The carried item moved by [delta] px. */
    fun carry(delta: Offset) { if (lifted != null) liftOffset += delta }

    /** The carried item is [offset] px from where it was picked up. */
    fun carryTo(offset: Offset) { if (lifted != null) liftOffset = offset }

    /** The carried item went over to [page]. */
    fun carryToPage(page: Int) { if (lifted != null) liftPage = page }

    /**
     * Which side the carried item is held against, to carry it to the next page: -1 left, 1 right, 0 neither. Where the
     * finger is counts, not the item's middle, so a wide item grabbed by one end still pages at the edge.
     */
    fun carryWay(): Int {
        val d = lifted ?: return 0
        val w = pageSize.width.toFloat(); val cw = cellW
        if (w <= 0f) return 0
        val x = d.col * cw + liftOffset.x + grabX
        return when { x < cw * .5f -> -1; x > w - cw * .5f -> 1; else -> 0 }
    }

    /** Where the carried item is aimed, in cells: where it was, moved by the carry, on the page it's over. Not yet snapped. */
    fun aimed(): HomeCell? {
        val d = lifted ?: return null
        val cw = cellW; val ch = cellH
        if (cw <= 0f || ch <= 0f) return null
        return d.copy(page = liftPage, col = ((d.col * cw + liftOffset.x) / cw).roundToInt(), row = ((d.row * ch + liftOffset.y) / ch).roundToInt())
    }

    /** Where [aim] would land if let go there, by the same rule [putDown] uses, so the preview can't disagree with the drop. */
    fun landing(aim: HomeCell): Landing {
        val items = home.items; val cols = home.columns; val rows = home.rows
        val probe = snappedDrop(items, aim, cols, rows)
        return Landing(drop(items, probe, cols, rows).firstOrNull { it.id == aim.id }, mergeTarget(items, aim, cols, rows))
    }

    /**
     * Lets go of the carried item. Moved less than half a cell on its own page, it was only held: it stays put (and
     * picked). Otherwise it lands where [landing] said, and [dropped] says anything worth telling. Returns what
     * landed, or null if nothing moved.
     */
    fun putDown(): HomeCell? {
        val d = lifted ?: return null
        val aim = aimed()
        val far = liftOffset.getDistance() > minOf(cellW, cellH) / 2 || liftPage != d.page
        lifted = null; holdZoom = false
        if (aim == null || !far || home.locked) return null
        val cols = home.columns; val rows = home.rows
        val c = snappedDrop(home.items, aim, cols, rows)
        val joins = mergeTarget(home.items, c, cols, rows)
        home.move(c)
        val after = home.items
        val landed = after.firstOrNull { it.id == c.id }
        // A full page sends it on, which would otherwise look like the drop was lost; a new folder is named straight away.
        val sentTo = landed?.page?.takeIf { it != c.page }
        val folder = if (joins?.kind == HomeKind.App) after.firstOrNull { it.kind == HomeKind.Folder && c.app in it.apps && joins.app in it.apps } else null
        if (sentTo != null || folder != null) dropped = Dropped(c, sentTo, folder)
        return landed ?: c
    }

    /** The carry ended without a drop (cancelled): the item stays where it was. */
    fun letGo() { lifted = null; holdZoom = false }

    /** The screen has said what [dropped] asked it to. */
    fun seen(d: Dropped) { if (dropped == d) dropped = null }

    // ---- resizing

    /** A handle of [cell] is being pulled. */
    fun startResize(cell: HomeCell) { resizing = cell }

    /** The pull asks for [cell]'s new size. */
    fun resizeTo(cell: HomeCell) { if (resizing?.id == cell.id) resizing = cell }

    /** The pull ended: the new size is kept. */
    fun finishResize() { resizing?.let(home::replace); resizing = null }

    /** The pull on [id] was cancelled: it keeps its size. */
    fun cancelResize(id: String) { if (resizing?.id == id) resizing = null }

    // ---- fitting and actions

    /** The width-to-height ratio, in cells, that an item's content keeps; 0 if unknown. */
    fun aspect(id: String, cellW: Float = this.cellW, cellH: Float = this.cellH): Float =
        natural[id]?.let { (w, h) -> if (w <= 0 || h <= 0 || cellW <= 0f) 0f else (w.toFloat() / h) * (cellH / cellW) } ?: 0f

    /**
     * [cell] trimmed to its content's shape, leaving its frame the shape of what's in it (a clock's empty space beside or
     * under it), or null if it already fits or there's no room. Words keep a spare row, if free, for a longer time.
     */
    fun fitted(cell: HomeCell, s: Settings): HomeCell? {
        val cols = home.columns; val rows = home.rows; val items = home.items
        val (minX, minY) = builtInMinimum(cell, cols, rows)
        val f = fitToAspect(items, cell, aspect(cell.id), cols, rows, minX, minY) ?: return null
        if (s.clock != ClockStyle.Words) return f
        return f.copy(spanY = (f.spanY + 1).coerceAtMost(rows - f.row)).takeIf { isFree(items, it) } ?: f
    }

    /** Whether [cell] can be made full width now; when it can't, the action still shows and says why. */
    fun canWiden(cell: HomeCell) = home.canWiden(cell)

    /**
     * The actions offered beside the selected [cell] (see [arrangeActions]), facts about the phone given by the screen:
     * [canSetup], an Android widget that can be set up again; [appKnown], an app still installed; [widgetSpansWidth],
     * an Android widget allowed to take the page's whole width.
     */
    fun actionsFor(cell: HomeCell, s: Settings, canSetup: Boolean, appKnown: Boolean, widgetSpansWidth: Boolean): List<ArrangeAction> =
        arrangeActions(cell, s, canSetup, appKnown, widgetSpansWidth, fits = cell.kind.scalesToFit(s) && fitted(cell, s) != null, widens = canWiden(cell))
}

/** One action offered beside a selected item while arranging, with what its button says. */
enum class ArrangeAction(val label: String) {
    Style("Style"), Colour("Colour"), Stretch("Stretch"), KeepShape("Keep shape"), Edit("Edit"), Options("Options"),
    Unstack("Unstack"), Setup("Setup"), Write("Write"), Date("Date"), Rename("Rename"),
    Fit("Fit"), FullWidth("Full width"), FullWidthBlocked("Full width"), Remove("Remove"), RemoveStack("Remove stack"),
}

/**
 * Which actions an item offers while arranging, in order. Its own (style, edit, setup, rename), then size (Fit for content
 * that keeps its shape, Full width for the rest unless already full width, still offered when something is beside it so
 * it can say why), its own colours, and Remove; a locked layout offers nothing that moves, resizes or removes.
 * [fits]: trimming to its content's shape would change it; [widens]: there's room to make it full width.
 */
fun arrangeActions(c: HomeCell, s: Settings, canSetup: Boolean, appKnown: Boolean, widgetSpansWidth: Boolean, fits: Boolean, widens: Boolean): List<ArrangeAction> = buildList {
    val locked = s.lockLayout
    when (c.kind) {
        HomeKind.Clock -> { add(ArrangeAction.Style); add(ArrangeAction.Colour); add(if (s.clockFit == ClockFit.Fill) ArrangeAction.KeepShape else ArrangeAction.Stretch) }
        HomeKind.Pins, HomeKind.Intention -> add(ArrangeAction.Edit)
        HomeKind.Shelf -> add(ArrangeAction.Options)
        HomeKind.Widget -> { if (c.stack.isNotEmpty() && !locked) add(ArrangeAction.Unstack); if (canSetup) add(ArrangeAction.Setup) }
        in ZPIC_WIDGETS -> {
            add(ArrangeAction.Style)
            if (c.kind == HomeKind.Note && c.noteStyle() != NoteStyle.Voice) add(ArrangeAction.Write)
            if (c.kind == HomeKind.Countdown) add(ArrangeAction.Date)
        }
        HomeKind.Folder -> add(ArrangeAction.Rename)
        HomeKind.App -> if (appKnown) add(ArrangeAction.Options)
        else -> Unit
    }
    if (c.resizable && !locked) {
        if (c.kind.scalesToFit(s)) { if (fits) add(ArrangeAction.Fit) }
        else if ((c.kind != HomeKind.Widget || widgetSpansWidth) && !(c.col == 0 && c.spanX == s.homeColumns)) add(if (widens) ArrangeAction.FullWidth else ArrangeAction.FullWidthBlocked)
    }
    if (c.kind in COLOURABLE) add(ArrangeAction.Colour)
    if (!locked) add(if (c.kind == HomeKind.Widget && c.stack.isNotEmpty()) ArrangeAction.RemoveStack else ArrangeAction.Remove)
}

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

/** Items that take a colour of their own. */
private val COLOURABLE = java.util.EnumSet.of(HomeKind.App, HomeKind.Folder, HomeKind.Pins, HomeKind.Intention, HomeKind.Shelf)

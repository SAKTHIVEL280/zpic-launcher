package com.zpic.launcher

import com.zpic.launcher.data.HomeArrangement
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.SettingsStore
import com.zpic.launcher.data.WidgetBindings
import com.zpic.launcher.data.isFree
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Settings held in memory, standing in for the stored ones. */
class MemorySettings(initial: Settings) : SettingsStore {
    private val state = MutableStateFlow(initial)
    override val settings: StateFlow<Settings> = state
    override fun update(change: (Settings) -> Settings) { state.value = change(state.value) }
}

/** A widget host that only remembers what it was told to let go of. */
class RecordingBindings : WidgetBindings {
    val released = mutableListOf<Int>()
    override fun release(widgetId: Int) { released += widgetId }
}

class HomeArrangementTest {
    private val widget = HomeCell("w1", HomeKind.Widget, col = 0, row = 0, spanX = 10, spanY = 2, widgetId = 1, stack = listOf(2))
    private val app = HomeCell("a", HomeKind.App, col = 0, row = 6, spanX = 2, spanY = 2, app = "A")

    private fun home(vararg cells: HomeCell, pages: Int = 1, main: Int = 0): Triple<HomeArrangement, MemorySettings, RecordingBindings> {
        val store = MemorySettings(Settings(gridScaled = true, grid = cells.toList(), homePages = pages, homeMain = main))
        val bindings = RecordingBindings()
        return Triple(HomeArrangement(store, bindings), store, bindings)
    }

    @Test fun undoPutsAWidgetBackAndKeepsItsBinding() {
        val (h, _, b) = home(widget, app)
        h.remove("w1")
        assertTrue(h.items.none { it.id == "w1" })
        val gone = h.undoable.value!!
        assertTrue(h.undo())
        h.settle(gone)
        assertTrue(h.items.any { it.id == "w1" })
        assertTrue(b.released.isEmpty())
    }

    @Test fun undoNeverMergesIntoWhatTookTheCell() {
        val other = app.copy(id = "b", app = "B", col = 4)
        val (h, _, _) = home(app, other)
        h.remove("a")
        h.move(other.copy(col = app.col, row = app.row))   // B now sits where A was
        h.undo()
        assertTrue(h.items.none { it.kind == HomeKind.Folder })
        assertEquals(setOf("A", "B"), h.items.mapNotNull { it.app }.toSet())
    }

    @Test fun undoAfterTheGridShrankStillFits() {
        val (h, _, _) = home(widget)
        h.remove("w1")
        h.setGrid(cols = 4)
        assertTrue(h.undo())
        assertTrue(h.items.first { it.id == "w1" }.spanX <= 4)
    }

    @Test fun aRemovedWidgetIsReleasedOnceUndoHasPassed() {
        val (h, _, b) = home(widget)
        h.remove("w1")
        h.settle(h.undoable.value!!)
        assertEquals(setOf(1, 2), b.released.toSet())
        assertNull(h.undoable.value)
        assertFalse(h.undo())
    }

    @Test fun anotherRemovalMakesTheFirstFinal() {
        val (h, _, b) = home(widget, app)
        h.remove("w1")
        h.remove("a")
        assertEquals(setOf(1, 2), b.released.toSet())
        assertEquals("a", h.undoable.value?.id)
    }

    @Test fun deletingAPageBeforeTheMainOneKeepsTheSameMainPage() {
        val first = app.copy(id = "p0", page = 0)
        val mainItem = app.copy(id = "p2", page = 2)
        val (h, store, _) = home(first, mainItem, pages = 3, main = 2)
        h.deletePage(0)
        val s = store.settings.value
        assertEquals(2, h.pageCount())
        assertEquals(1, s.homeMain)
        assertEquals(1, h.items.first { it.id == "p2" }.page)
    }

    @Test fun aWidgetShrinksToFitThePageRatherThanMoveOff() {
        val busy = HomeCell("c", HomeKind.Clock, col = 0, row = 0, spanX = 10, spanY = 10)
        val (h, _, b) = home(busy)
        val id = h.placeWidget(7, 0, 10 to 4, 4 to 1)
        assertNotNull(id)
        val placed = h.items.first { it.id == id }
        assertEquals(0, placed.page)
        assertEquals(10 to 2, placed.spanX to placed.spanY)
        assertTrue(b.released.isEmpty())
    }

    @Test fun aWidgetWithNoRoomAnywhereGivesItsBindingBack() {
        // Every page a widget could be sent to is full.
        val full = (0 until 64).map { HomeCell("c$it", HomeKind.Clock, page = it, col = 0, row = 0, spanX = 10, spanY = 12) }
        val (h, _, b) = home(*full.toTypedArray())
        val id = h.placeWidget(9, 0, 4 to 2, 4 to 1)
        assertNull(id)
        assertEquals(listOf(9), b.released)
    }

    @Test fun resetReleasesEveryWidget() {
        val (h, store, b) = home(widget, app)
        h.reset()
        assertEquals(setOf(1, 2), b.released.toSet())
        assertNull(store.settings.value.grid)
        assertEquals(1, h.pageCount())
    }

    @Test fun addedItemsComeBackByIdAndNeverOverlap() {
        val (h, _, _) = home(widget)
        val ids = h.addApps(listOf("X", "Y"))
        assertEquals(2, ids.size)
        val clock = h.addElement(HomeKind.Clock, 6, 4, 0)
        assertNotNull(clock)
        val all = h.items
        assertTrue(all.all { isFree(all, it) })
        assertTrue(all.map { it.id }.containsAll(ids + clock!!))
    }

    @Test fun moreRowsKeepAOneRowWidgetTheSameHeightOnScreen() {
        // A search bar one row of twelve tall: on twenty rows it needs two to stay as tall, never one.
        val bar = HomeCell("w5", HomeKind.Widget, col = 0, row = 3, spanX = 10, spanY = 1, widgetId = 5)
        val (h, store, _) = home(bar, app)
        h.setGrid(rows = 20)
        val s = store.settings.value
        assertEquals(20, s.homeRows); assertEquals(10, s.homeColumns)
        val moved = h.items.first { it.id == "w5" }
        assertEquals(5, moved.row); assertEquals(2, moved.spanY); assertEquals(10, moved.spanX)
        // Apps take the new grid's app size, and nothing overlaps.
        assertEquals(com.zpic.launcher.data.appSpanY(20), h.items.first { it.id == "a" }.spanY)
        assertTrue(h.items.all { isFree(h.items, it) })
    }

    @Test fun aDefaultHomeStaysDefaultWhenTheGridChanges() {
        val store = MemorySettings(Settings(gridScaled = true))
        HomeArrangement(store, RecordingBindings()).setGrid(cols = 8)
        assertNull(store.settings.value.grid)
        assertEquals(8, store.settings.value.homeColumns)
    }

    @Test fun takingTheLastButOneAppOutTurnsTheFolderBackIntoAnApp() {
        val folder = HomeCell("f", HomeKind.Folder, col = 0, row = 0, spanX = 2, spanY = 2, apps = listOf("A", "B"))
        val (h, _, _) = home(folder)
        h.takeOutOfFolder("f", "A")
        assertTrue(h.items.none { it.kind == HomeKind.Folder })
        assertEquals(setOf("A", "B"), h.items.mapNotNull { it.app }.toSet())
    }
}

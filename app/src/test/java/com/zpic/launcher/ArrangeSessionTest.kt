package com.zpic.launcher

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.zpic.launcher.data.ClockFit
import com.zpic.launcher.data.HomeArrangement
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.data.Settings
import com.zpic.launcher.ui.ArrangeAction
import com.zpic.launcher.ui.ArrangeSession
import com.zpic.launcher.ui.arrangeActions
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Arranging home through its one session: carrying, dropping, selecting, resizing and the undo window. */
class ArrangeSessionTest {
    // A 10 × 12 page of 1000 × 1200 px: every cell is 100 px square.
    private fun session(vararg cells: HomeCell, pages: Int = 1, locked: Boolean = false): Pair<ArrangeSession, HomeArrangement> {
        val store = MemorySettings(Settings(gridScaled = true, grid = cells.toList(), homePages = pages, lockLayout = locked))
        val home = HomeArrangement(store, RecordingBindings())
        return ArrangeSession(home).also { it.pageSize = IntSize(1000, 1200) } to home
    }

    private val a = HomeCell("a", HomeKind.App, col = 0, row = 0, spanX = 2, spanY = 2, app = "A")
    private val b = HomeCell("b", HomeKind.App, col = 4, row = 0, spanX = 2, spanY = 2, app = "B")
    private val widget = HomeCell("w", HomeKind.Widget, col = 0, row = 4, spanX = 4, spanY = 2, widgetId = 7)

    @Test fun pickedUpFromRestItOpensArrangingAndHoldsTheZoomUntilPutDown() {
        val (s, _) = session(a)
        assertTrue(s.pickUp(a, grabX = 50f))
        assertTrue(s.editing)
        assertEquals("a", s.selected)
        assertTrue(s.holdZoom)
        s.carry(Offset(400f, 400f))
        assertNotNull(s.putDown())
        assertNull(s.lifted)
        assertFalse(s.holdZoom)
    }

    @Test fun alreadyArrangingAPickUpOnlySelects() {
        val (s, _) = session(a)
        s.open()
        s.pickUp(a, 50f)
        assertFalse(s.holdZoom)
        assertEquals("a", s.selected)
    }

    @Test fun aLockedLayoutCantBePickedUp() {
        val (s, _) = session(a, locked = true)
        assertFalse(s.pickUp(a, 50f))
        assertNull(s.lifted)
        assertFalse(s.editing)
    }

    @Test fun heldWithoutMovingHalfACellItStaysPut() {
        val (s, home) = session(a)
        s.pickUp(a, 50f)
        s.carry(Offset(40f, 30f))
        assertNull(s.putDown())
        assertEquals(a, home.items.single())
        assertEquals("a", s.selected)
    }

    @Test fun itLandsWhereThePreviewSaid() {
        val (s, home) = session(a, b)
        s.pickUp(a, 50f)
        s.carry(Offset(410f, 590f))
        val aim = s.aimed()!!
        val preview = s.landing(aim).at!!
        val landed = s.putDown()!!
        assertEquals(preview.col to preview.row, landed.col to landed.row)
        assertEquals(landed, home.items.first { it.id == "a" })
    }

    @Test fun anAppDroppedOnAnAppMakesAFolderToName() {
        val (s, home) = session(a, b)
        s.pickUp(a, 50f)
        s.carry(Offset(400f, 0f))
        s.putDown()
        val folder = home.items.single { it.kind == HomeKind.Folder }
        assertEquals(folder, s.dropped?.newFolder)
        s.seen(s.dropped!!)
        assertNull(s.dropped)
    }

    // The bug this module fixed: an Android widget carried by holding it was moved without the drop rules.
    @Test fun aHeldAndroidWidgetLandsByTheSameRules() {
        val (s, home) = session(a, widget)
        s.pickUp(widget, grabX = 200f)
        // The widget host reports where the finger is, not by how much it moved.
        s.carryTo(Offset(0f, -400f))
        val aim = s.aimed()!!
        val preview = s.landing(aim)
        s.putDown()
        val w = home.items.first { it.id == "w" }
        assertEquals(preview.at!!.col to preview.at!!.row, w.col to w.row)
        assertTrue(home.items.none { it.id != w.id && it.page == w.page && it.col < w.col + w.spanX && w.col < it.col + it.spanX && it.row < w.row + w.spanY && w.row < it.row + it.spanY })
    }

    @Test fun aDropOnAFullPageIsSentOnAndSaysSo() {
        val full = HomeCell("big", HomeKind.Clock, page = 1, col = 0, row = 0, spanX = 10, spanY = 12)
        val (s, home) = session(a, full, pages = 2)
        s.pickUp(a, 50f)
        s.carryToPage(1)
        s.carry(Offset(200f, 200f))
        s.putDown()
        val moved = home.items.first { it.id == "a" }
        assertTrue(moved.page != 1)
        assertEquals(moved.page, s.dropped?.sentTo)
    }

    @Test fun cancelledTheItemStaysWhereItWas() {
        val (s, home) = session(a)
        s.pickUp(a, 50f)
        s.carry(Offset(500f, 500f))
        s.letGo()
        assertNull(s.lifted)
        assertEquals(a, home.items.single())
    }

    @Test fun heldAgainstASideItAsksToBeCarriedThatWay() {
        val (s, _) = session(a, b)
        s.pickUp(b, grabX = 100f)
        assertEquals(0, s.carryWay())
        s.carry(Offset(530f, 0f))
        assertEquals(1, s.carryWay())
        s.carry(Offset(-1000f, 0f))
        assertEquals(-1, s.carryWay())
    }

    @Test fun turningToAnotherPageLetsGoOfTheSelection() {
        val (s, _) = session(a, pages = 2)
        s.open("a")
        s.revealed()
        s.pageSettled(0)
        assertEquals("a", s.selected)
        s.pageSettled(1)
        assertNull(s.selected)
    }

    @Test fun aTapPicksWhatIsUnderIt() {
        val (s, _) = session(a, b)
        s.open()
        s.selectAt(0, 450f, 150f)
        assertEquals("b", s.selected)
        s.selectAt(0, 950f, 1150f)
        assertNull(s.selected)
    }

    @Test fun aResizeIsKeptOnlyWhenItEnds() {
        val (s, home) = session(widget)
        s.startResize(widget)
        s.resizeTo(widget.copy(spanX = 6))
        assertEquals(4, home.items.single().spanX)
        s.finishResize()
        assertEquals(6, home.items.single().spanX)
        s.startResize(widget)
        s.resizeTo(widget.copy(spanX = 8))
        s.cancelResize("w")
        assertEquals(6, home.items.single().spanX)
    }

    @Test fun removedItCanBeUndoneUntilTheWindowPasses() = runBlocking {
        val store = MemorySettings(Settings(gridScaled = true, grid = listOf(widget)))
        val bindings = RecordingBindings()
        val home = HomeArrangement(store, bindings)
        val s = ArrangeSession(home)
        s.open("w")
        s.remove("w")
        assertNull(s.selected)
        val window = launch { home.keepUndoWindow(window = 50) }
        assertNotNull(home.undoable.value)
        delay(300)
        assertNull(home.undoable.value)
        assertEquals(listOf(7), bindings.released)
        window.cancel()
    }

    @Test fun closingLeavesNothingHalfDone() {
        val (s, _) = session(a)
        s.pickUp(a, 50f)
        s.gridPanel = true
        s.close()
        assertFalse(s.editing); assertNull(s.selected); assertNull(s.lifted); assertFalse(s.holdZoom); assertFalse(s.gridPanel)
    }
}

/** Which actions an item offers while arranging. */
class ArrangeActionsTest {
    private val s = Settings()
    private fun actions(c: HomeCell, s: Settings = this.s, setup: Boolean = false, known: Boolean = true, spans: Boolean = true, fits: Boolean = false, widens: Boolean = true) =
        arrangeActions(c, s, setup, known, spans, fits, widens)

    @Test fun aLockedLayoutOffersNothingThatMovesOrRemoves() {
        val w = HomeCell("w", HomeKind.Widget, col = 2, row = 0, spanX = 4, spanY = 2, widgetId = 1, stack = listOf(2))
        val locked = actions(w, Settings(lockLayout = true))
        assertTrue(listOf(ArrangeAction.Unstack, ArrangeAction.FullWidth, ArrangeAction.Remove, ArrangeAction.RemoveStack).none { it in locked })
    }

    @Test fun aStackOffersUnstackAndRemovesAsAStack() {
        val w = HomeCell("w", HomeKind.Widget, col = 2, row = 0, spanX = 4, spanY = 2, widgetId = 1, stack = listOf(2))
        val got = actions(w)
        assertTrue(ArrangeAction.Unstack in got)
        assertEquals(ArrangeAction.RemoveStack, got.last())
    }

    @Test fun fullWidthIsStillOfferedWhenBlockedSoItCanSayWhy() {
        val w = HomeCell("w", HomeKind.Widget, col = 2, row = 0, spanX = 4, spanY = 2, widgetId = 1)
        assertTrue(ArrangeAction.FullWidth in actions(w))
        assertTrue(ArrangeAction.FullWidthBlocked in actions(w, widens = false))
        // Already full width, or a widget that can't be that wide: not offered at all.
        assertTrue(actions(w.copy(col = 0, spanX = 10)).none { it == ArrangeAction.FullWidth || it == ArrangeAction.FullWidthBlocked })
        assertTrue(actions(w, spans = false).none { it == ArrangeAction.FullWidth || it == ArrangeAction.FullWidthBlocked })
    }

    @Test fun aClockThatKeepsItsShapeOffersFitInsteadOfFullWidth() {
        val clock = HomeCell("c", HomeKind.Clock, col = 0, row = 0, spanX = 6, spanY = 3)
        val shape = Settings(clockFit = ClockFit.Shape)
        assertTrue(ArrangeAction.Fit in actions(clock, shape, fits = true))
        assertTrue(ArrangeAction.Fit !in actions(clock, shape, fits = false))
        assertTrue(ArrangeAction.FullWidth !in actions(clock, shape, fits = true))
        assertTrue(ArrangeAction.Stretch in actions(clock, shape))
        assertTrue(ArrangeAction.KeepShape in actions(clock, Settings(clockFit = ClockFit.Fill)))
    }

    @Test fun anAppNoLongerInstalledOffersNoOptions() {
        val app = HomeCell("a", HomeKind.App, col = 0, row = 0, spanX = 2, spanY = 2, app = "A")
        assertTrue(ArrangeAction.Options in actions(app))
        assertTrue(ArrangeAction.Options !in actions(app, known = false))
        assertTrue(ArrangeAction.Colour in actions(app))
    }
}

package com.zpic.launcher

import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.data.resizedCell
import com.zpic.launcher.ui.WidgetSpec
import com.zpic.launcher.ui.spanLabel
import com.zpic.launcher.ui.widgetLimits
import com.zpic.launcher.ui.widgetStartSpan
import com.zpic.launcher.ui.widgetFit
import com.zpic.launcher.ui.smallestContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A 1080 x 1800 px page on a 4-column, 15-row grid: cells of 270 x 120 px. That's a grid on which the search bar
 * used to land three rows tall.
 */
class WidgetSizingTest {
    private val cw = 270f; private val ch = 120f; private val cols = 4; private val rows = 15

    /** Like Google's search bar: four launcher cells wide, one tall, about 40 dp high, resizes only sideways. */
    private val searchBar = WidgetSpec(minWidth = 700, minHeight = 110, targetCellWidth = 4, targetCellHeight = 1, resizeX = true, resizeY = false)

    @Test fun aSearchBarTakesOneRowNotThree() {
        assertEquals(4 to 1, widgetStartSpan(searchBar, cw, ch, cols, rows))
    }

    @Test fun aSearchBarCanBeMadeNarrowerButNotTaller() {
        val limits = widgetLimits(searchBar, cw, ch, cols, rows, HomeCell("w", HomeKind.Widget, col = 0, row = 0, spanX = 4, spanY = 1, widgetId = 1))
        assertTrue(limits.canX)
        assertFalse(limits.canY)
        assertEquals(1, limits.maxY)
    }

    @Test fun oneAlreadyPlacedTooTallCanShrinkBackToItsOwnHeight() {
        val tooTall = HomeCell("w", HomeKind.Widget, col = 0, row = 0, spanX = 4, spanY = 3, widgetId = 1)
        val limits = widgetLimits(searchBar, cw, ch, cols, rows, tooTall)
        assertTrue(limits.canY)
        val fixed = resizedCell(listOf(tooTall), tooTall, 0, -5, 0, 1, cols, rows, limits)
        assertNotNull(fixed)
        assertEquals(1, fixed!!.spanY)
        // ...but never past it, and never taller than it was.
        assertEquals(3, resizedCell(listOf(tooTall), tooTall, 0, 4, 0, 1, cols, rows, limits)!!.spanY)
    }

    @Test fun aWidgetThatResizesBothWaysStartsAtItsLauncherCells() {
        val calendar = WidgetSpec(minWidth = 250, minHeight = 250, targetCellWidth = 2, targetCellHeight = 2)
        assertEquals(2 to 6, widgetStartSpan(calendar, cw, ch, cols, rows))
    }

    @Test fun anOldFixedWidgetKeepsItsOwnSize() {
        val fixed = WidgetSpec(minWidth = 500, minHeight = 230, resizeX = false, resizeY = false)
        assertEquals(2 to 2, widgetStartSpan(fixed, cw, ch, cols, rows))
    }

    @Test fun sizesReadInAppSpaces() {
        // On 10 × 12 an app is 2 cells each way.
        assertEquals("3 × 1½ apps", spanLabel(6, 3, 10, 12))
        assertEquals("5 × 1 apps", spanLabel(10, 2, 10, 12))
    }

    /** The host's 8 dp margin each side at 2.75x is 44 px each way: a widget's cell must hold it as well as the widget. */
    @Test fun theHostsMarginCountsTowardTheRoomAWidgetNeeds() {
        // 230 px of content fits two 120 px rows only with nothing around it; with the margin it needs three.
        val bare = WidgetSpec(minWidth = 500, minHeight = 230)
        val padded = bare.copy(padW = 44, padH = 44)
        assertEquals(2, widgetLimits(bare, cw, ch, cols, rows).minY)
        assertEquals(3, widgetLimits(padded, cw, ch, cols, rows).minY)
        assertEquals(3, widgetLimits(padded.copy(resizeY = false), cw, ch, cols, rows).minY)
        // The widest it may be stretched is the content's plus the margin.
        val stretch = WidgetSpec(minWidth = 200, minHeight = 230, maxResizeWidth = 500)
        assertEquals(1, widgetLimits(stretch, cw, ch, cols, rows).maxX)
        assertEquals(2, widgetLimits(stretch.copy(padW = 44, padH = 44), cw, ch, cols, rows).maxX)
    }

    @Test fun aWidgetUsesItsResizeMinimumAsItsSmallest() {
        assertEquals(300 to 100, WidgetSpec(minWidth = 500, minHeight = 230, minResizeWidth = 300, minResizeHeight = 100).smallestContent())
        // Not where it can't resize, and never a "minimum" bigger than its own size.
        assertEquals(500 to 230, WidgetSpec(minWidth = 500, minHeight = 230, minResizeWidth = 300, minResizeHeight = 900, resizeX = false).smallestContent())
    }

    @Test fun aCellBigEnoughShowsTheWidgetAsItIs() {
        assertEquals(Triple(1f, 600, 400), widgetFit(600f, 400f, 300f, 200f))
    }

    @Test fun aCellTooSmallScalesTheWidgetDownWholeInsteadOfCuttingIt() {
        // Too short by a quarter: drawn at a size it fits and scaled to three quarters, filling the cell exactly.
        val (k, w, h) = widgetFit(600f, 150f, 300f, 200f)
        assertEquals(.75f, k, 1e-4f)
        assertEquals(800, w); assertEquals(200, h)
        assertEquals(600f, w * k, 1f); assertEquals(150f, h * k, 1f)
    }
}

package com.zpic.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSpacesTest {
    @Test fun anAppIsOneSpaceOnEveryGrid() {
        for (cols in MIN_STEP_COLS..MAX_STEP_COLS step 2) assertEquals(2, appSpanX(cols))
        for (rows in MIN_STEP_ROWS..MAX_STEP_ROWS step 2) assertEquals(2, appSpanY(rows))
    }

    @Test fun stepsAreEvenAndInRange() {
        assertEquals(12, evenSteps(11, MIN_STEP_COLS, MAX_STEP_COLS))
        assertEquals(10, evenSteps(10, MIN_STEP_COLS, MAX_STEP_COLS))
        assertEquals(MIN_STEP_COLS, evenSteps(4, MIN_STEP_COLS, MAX_STEP_COLS))
        assertEquals(MIN_STEP_ROWS, evenSteps(6, MIN_STEP_ROWS, MAX_STEP_ROWS))
    }

    @Test fun aHomeOnTheGridIsLeftAlone() {
        val g = listOf(
            HomeCell("clock", HomeKind.Clock, col = 0, row = 0, spanX = 7, spanY = 3),
            HomeCell("a", HomeKind.App, col = 2, row = 4, spanX = 2, spanY = 2, app = "a"),
        )
        assertNull(alignedToAppSpaces(g, 10, 12))
    }

    @Test fun appsOffTheGridGoBackOnItWidgetsKeepTheirHalfSteps() {
        val g = listOf(
            // A widget in half steps stays exactly as it is.
            HomeCell("w", HomeKind.Widget, col = 1, row = 1, spanX = 5, spanY = 3, widgetId = 4),
            // An app one and a half spaces wide, at an odd column: from the old grid that scaled apps with the page.
            HomeCell("a", HomeKind.App, col = 3, row = 6, spanX = 3, spanY = 3, app = "a"),
            HomeCell("f", HomeKind.Folder, col = 6, row = 9, spanX = 2, spanY = 2, apps = listOf("x", "y")),
        )
        val out = alignedToAppSpaces(g, 14, 16)!!
        assertEquals(g[0], out.first { it.id == "w" })
        val a = out.first { it.id == "a" }
        assertEquals(2, a.spanX); assertEquals(2, a.spanY)
        assertTrue(a.col % 2 == 0 && a.row % 2 == 0)
        // Nothing overlaps after.
        assertTrue(out.all { isFree(out, it) })
        assertEquals(3, out.size)
    }
}

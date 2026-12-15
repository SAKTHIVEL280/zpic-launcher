package com.zpic.launcher

import androidx.compose.ui.geometry.Rect
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.ui.ShelfSides
import com.zpic.launcher.ui.shelfJoinSides
import com.zpic.launcher.ui.shelfShift
import com.zpic.launcher.ui.shelfSlide
import com.zpic.launcher.ui.shelfWantsJoin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The joined shelf: which sides it joins, when, and how far it has slid at each step of the melt. */
class ShelfJoinTest {
    private val shelf = HomeCell("s", HomeKind.Shelf, col = 0, row = 0, spanX = 4, spanY = 2)

    @Test fun itJoinsOnlyWithHomeAtRestAndNotWhileArranging() {
        assertTrue(shelfWantsJoin(pageAtRest = true, homeShifted = false, arranging = false))
        assertFalse(shelfWantsJoin(pageAtRest = false, homeShifted = false, arranging = false))
        assertFalse(shelfWantsJoin(pageAtRest = true, homeShifted = true, arranging = false))
        assertFalse(shelfWantsJoin(pageAtRest = true, homeShifted = false, arranging = true))
    }

    @Test fun itJoinsTheSideItIsAgainstWhenItsPillReachesIt() {
        val pill = Rect(0f, 0f, 200f, 80f)
        assertEquals(ShelfSides(left = true, right = false), shelfJoinSides(true, false, shelf, 10, pill, 400f))
        // The pill sits away from the item's end (aligned to the middle): no join.
        assertEquals(ShelfSides(left = false, right = false), shelfJoinSides(true, false, shelf, 10, Rect(100f, 0f, 300f, 80f), 400f))
        // Against the right side.
        val right = shelf.copy(col = 6)
        assertEquals(ShelfSides(left = false, right = true), shelfJoinSides(true, false, right, 10, Rect(200f, 0f, 400f, 80f), 400f))
        // The full width joins both.
        assertTrue(shelfJoinSides(true, false, shelf.copy(spanX = 10), 10, Rect(0f, 0f, 1000f, 80f), 1000f).both)
    }

    @Test fun offOrWhileArrangingItJoinsNothing() {
        val pill = Rect(0f, 0f, 200f, 80f)
        assertFalse(shelfJoinSides(false, false, shelf, 10, pill, 400f).any)
        assertFalse(shelfJoinSides(true, true, shelf, 10, pill, 400f).any)
    }

    @Test fun itSlidesAllTheWayByTheTimeItIsSixTenthsJoined() {
        assertEquals(0f, shelfSlide(40f, 0f), 0f)
        assertEquals(40f, shelfSlide(40f, .6f), .001f)
        assertEquals(40f, shelfSlide(40f, 1f), .001f)
        // Smoothly, never backwards.
        var last = 0f
        for (i in 1..60) { val v = shelfSlide(40f, i / 100f); assertTrue(v >= last); last = v }
    }

    @Test fun itsIconsMoveTowardItsSideButNotWhenJoinedBothWays() {
        assertTrue(shelfShift(ShelfSides(left = true, right = false), 40f, 1f) < 0f)
        assertTrue(shelfShift(ShelfSides(left = false, right = true), 40f, 1f) > 0f)
        assertEquals(0f, shelfShift(ShelfSides(left = true, right = true), 40f, 1f), 0f)
        assertEquals(0f, shelfShift(ShelfSides(left = false, right = false), 40f, 1f), 0f)
    }
}

package com.zpic.launcher

import com.zpic.launcher.data.DrawerMode
import com.zpic.launcher.data.pagesCompact
import com.zpic.launcher.ui.FieldPose
import com.zpic.launcher.ui.FieldShape
import com.zpic.launcher.ui.letterStops
import com.zpic.launcher.ui.shortAge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class AppFieldsTest {
    private val modes = listOf(DrawerMode.Orbit, DrawerMode.Cloud, DrawerMode.Globe, DrawerMode.Current)

    @Test fun everyFieldShowsAppsWithoutOverlapOrEdgeCuts() {
        for (mode in modes) for (n in listOf(1, 5, 12, 24, 50, 100, 240)) {
            val shape = FieldShape(mode, n, 392f, 640f, 1f)
            for (pose in listOf(FieldPose(), FieldPose(cursor = 3.4f, dx = 37f, dy = -80f, ax = .7f, ay = -.4f))) {
                val (spots, focus) = shape.spots(pose)
                // Rolled, a globe of very few apps can turn them all to its far side; at rest something always faces you.
                if (pose == FieldPose()) assertTrue("$mode $n shows something", spots.isNotEmpty())
                assertTrue("$mode $n focus in range", focus in 0 until n)
                assertEquals("$mode $n each app once", spots.size, spots.map { it.index }.toSet().size)
                for (i in spots.indices) for (j in 0 until i) {
                    val a = spots[i]; val b = spots[j]
                    assertTrue("$mode $n overlap", hypot(a.x - b.x, a.y - b.y) >= (a.d + b.d) / 2f + 3.9f)
                }
            }
        }
    }

    @Test fun orbitPutsTheFocusedAppAtTheBottomOfItsRing() {
        val shape = FieldShape(DrawerMode.Orbit, 50, 392f, 640f, 1f)
        assertTrue(shape.inner > 0)
        assertEquals(1, shape.outer % 2)
        val (spots, focus) = shape.spots(FieldPose(cursor = 7f))
        assertEquals(7, focus)
        val bottom = spots.maxBy { it.y }
        assertEquals(7, bottom.index)
    }

    @Test fun placementMovesTheFieldWithinReach() {
        val high = FieldShape(DrawerMode.Orbit, 50, 392f, 640f, 1f, -1)
        val low = FieldShape(DrawerMode.Orbit, 50, 392f, 640f, 1f, 1)
        assertTrue(high.cy < 320f && low.cy > 320f)
        for (shape in listOf(high, low)) for (spot in shape.spots(FieldPose()).first) {
            assertTrue(spot.y - spot.d / 2 >= 0f && spot.y + spot.d / 2 <= 640f)
        }
    }

    @Test fun glowHugsTheLettersAndGrowsWithNeed() {
        val white = androidx.compose.ui.graphics.Color.White
        assertEquals(null, com.zpic.launcher.ui.inkShadow(white, com.zpic.launcher.data.WallText.Plain, 1f))
        val calm = com.zpic.launcher.ui.inkShadow(white, com.zpic.launcher.data.WallText.Glow, 0f)!!
        val busy = com.zpic.launcher.ui.inkShadow(white, com.zpic.launcher.data.WallText.Glow, 1f)!!
        assertTrue(busy.blurRadius > calm.blurRadius && busy.color.alpha > calm.color.alpha)
        // Dark text gets a light halo, never a dark one.
        assertTrue(com.zpic.launcher.ui.inkShadow(androidx.compose.ui.graphics.Color.Black, com.zpic.launcher.data.WallText.Glow, .5f)!!.color.red > .9f)
    }

    @Test fun movingPagesOpenCompactUnlessAskedOtherwise() {
        val s = com.zpic.launcher.data.Settings()
        assertTrue(!s.copy(drawerMode = DrawerMode.Text).pagesCompact)
        assertTrue(s.copy(drawerMode = DrawerMode.Orbit).pagesCompact)
        assertTrue(!s.copy(drawerMode = DrawerMode.Orbit, pagesHeight = com.zpic.launcher.data.PagesHeight.Full).pagesCompact)
        assertTrue(s.copy(drawerMode = DrawerMode.Icons, pagesHeight = com.zpic.launcher.data.PagesHeight.Compact).pagesCompact)
        assertTrue(!s.copy(drawerMode = DrawerMode.Custom, pagesHeight = com.zpic.launcher.data.PagesHeight.Compact).pagesCompact)
    }

    @Test fun movingWrapsAroundTheList() {
        val shape = FieldShape(DrawerMode.Current, 10, 392f, 640f, 1f)
        assertEquals(9.5f, shape.shift(FieldPose(), -.5f, 0f).cursor, 1e-4f)
    }

    @Test fun lettersStopAtTheFirstAppOfEach() {
        assertEquals(listOf('A' to 0, 'B' to 2, '#' to 3), letterStops(listOf("Alarm", "apps", "Bank", "1Password")))
    }

    @Test fun agesAreShort() {
        val now = 10_000_000_000L
        assertEquals("now", shortAge(now - 20_000, now))
        assertEquals("5m", shortAge(now - 5 * 60_000, now))
        assertEquals("2h", shortAge(now - 2 * 3_600_000, now))
        assertEquals("3d", shortAge(now - 3 * 86_400_000L, now))
    }

    /** The scroll bar and the A to Z rail read where a list is from this: exact at both ends, so they reach them. */
    @Test fun scrollShareReachesBothEnds() {
        assertEquals(0f, com.zpic.launcher.ui.shareOf(0f, 900f), 0f)
        assertEquals(1f, com.zpic.launcher.ui.shareOf(900f, 0f), 0f)
        assertEquals(.25f, com.zpic.launcher.ui.shareOf(100f, 300f), 1e-6f)
        // Overscroll past an end, or a list too short to scroll, never leaves 0..1.
        assertEquals(1f, com.zpic.launcher.ui.shareOf(500f, -20f), 0f)
        assertEquals(0f, com.zpic.launcher.ui.shareOf(0f, 0f), 0f)
        assertEquals(0, com.zpic.launcher.ui.probeLine(1200, 0f))
        assertEquals(1200, com.zpic.launcher.ui.probeLine(1200, 1f))
    }

    @Test fun nothingAbovePagesByDefault() {
        // Home stays just as it was above compact pages unless the clock is chosen.
        assertEquals(com.zpic.launcher.data.PagesAbove.Home, com.zpic.launcher.data.Settings().pagesAbove)
    }
}

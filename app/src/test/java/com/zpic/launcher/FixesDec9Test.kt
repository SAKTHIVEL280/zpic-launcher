package com.zpic.launcher

import androidx.compose.ui.unit.dp
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.SettingsJson
import com.zpic.launcher.system.UNLOCK_RANGE
import com.zpic.launcher.system.unlockMs
import com.zpic.launcher.ui.GestureKind
import com.zpic.launcher.ui.QuickAction
import com.zpic.launcher.ui.SearchStyle
import com.zpic.launcher.ui.searchStyle
import com.zpic.launcher.ui.shelfLayout
import com.zpic.launcher.ui.twoFingerKind
import com.zpic.launcher.ui.widgetMargins
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FixesDec9Test {
    private val slop = 150f

    @Test fun twoFingersSidewaysAreLeftAndRight() {
        assertEquals(GestureKind.TwoLeft, twoFingerKind(dd = 10f, dx = -400f, dy = 60f, slop))
        assertEquals(GestureKind.TwoRight, twoFingerKind(dd = -20f, dx = 380f, dy = -90f, slop))
        // Up and down still win when the fingers travel more that way.
        assertEquals(GestureKind.TwoUp, twoFingerKind(dd = 0f, dx = 120f, dy = -400f, slop))
        assertEquals(GestureKind.TwoDown, twoFingerKind(dd = 0f, dx = -100f, dy = 300f, slop))
    }

    @Test fun aPinchIsStillAPinchAndTooLittleIsNothing() {
        assertEquals(GestureKind.PinchIn, twoFingerKind(dd = -500f, dx = 200f, dy = 100f, slop))
        assertEquals(GestureKind.PinchOut, twoFingerKind(dd = 420f, dx = -300f, dy = 0f, slop))
        assertNull(twoFingerKind(dd = 40f, dx = -100f, dy = 30f, slop))
        // Mostly a pinch, but too small to count: not turned into a swipe either.
        assertNull(twoFingerKind(dd = -120f, dx = 110f, dy = 0f, slop))
    }

    @Test fun shelfIconsSitCentredInTheRoundEnds() {
        val d = 2.75f
        // A thick strip: the first icon's middle is half the thickness in from the end, where a round end's middle is.
        for (n in 1..4) {
            val g = shelfLayout(1000f, 250f, n, horizontal = true, align = 0f, density = d)
            assertEquals(250f + (n - 1) * g.pitch, g.pill.width, .5f)
            assertTrue("icons fit the thickness", g.icon < 250f)
        }
        // More apps than fit at full spacing: they close up and shrink, never spilling past the strip.
        val tight = shelfLayout(500f, 250f, 6, horizontal = true, align = 0f, density = d)
        assertTrue(tight.pill.width <= 500f)
        assertTrue(tight.icon <= tight.pitch)
        // A row forced onto a tall strip still fits.
        val forced = shelfLayout(100f, 300f, 3, horizontal = true, align = 0f, density = d)
        assertTrue(forced.pill.width in 1f..100f && forced.icon > 0f)
    }

    @Test fun roundCornersPushContentClearOfTheirCurve() {
        // Automatic corners on a one-row bar: margins unchanged.
        assertEquals(9.dp to 9.dp, widgetMargins(320.dp, 64.dp, 19.dp, 9.dp))
        // Round: the ends are half-circles, so content keeps further in along the bar's length than across it.
        val (x, y) = widgetMargins(320.dp, 64.dp, 48.dp, 9.dp)
        assertTrue(x > y && y > 9.dp)
        // A big square card with round corners gets more room on both sides, evenly.
        val (sx, sy) = widgetMargins(200.dp, 200.dp, 48.dp, 16.dp)
        assertEquals(sx, sy)
        assertTrue(sx > 16.dp)
    }

    @Test fun searchHasNoVoiceDesignAndOldBarsBecomePills() {
        assertTrue(SearchStyle.entries.none { it.label.contains("voice", ignoreCase = true) })
        assertEquals(SearchStyle.Pill, HomeCell("s", HomeKind.Search, col = 0, row = 0, style = "Bar").searchStyle())
        assertEquals(SearchStyle.Centered, HomeCell("s", HomeKind.Search, col = 0, row = 0, style = "Centered").searchStyle())
    }

    @Test fun switchesAreTheOnesWithAnOffState() {
        val switches = QuickAction.entries.filter { it.switches }.toSet()
        assertTrue(QuickAction.Wifi in switches && QuickAction.Bluetooth in switches && QuickAction.Torch in switches && QuickAction.Volume in switches)
        assertTrue(QuickAction.Camera !in switches && QuickAction.Calculator !in switches)
    }

    @Test fun unlockSpeedIsKeptInRangeAndOldSettingsLoad() {
        assertEquals(1500L, unlockMs(Settings()))
        assertEquals(UNLOCK_RANGE.first.toLong(), unlockMs(Settings(wallUnlockMs = 1)))
        assertEquals(UNLOCK_RANGE.last.toLong(), unlockMs(Settings(wallUnlockMs = 99_999)))
        // Saved before these settings existed: they take their defaults.
        val old = SettingsJson.decodeFromString(Settings.serializer(), """{"animSpeed":1.2}""")
        assertEquals(1500, old.wallUnlockMs)
        assertEquals(com.zpic.launcher.data.Gesture.None, old.twoFingerLeft.action)
    }
}

class ActionGridTest {
    @Test fun everyButtonShowsWhenThereIsRoomForIt() {
        // Eight buttons in a two-row card whose margins grew with round corners: two rows of four, none dropped.
        val (c, r) = com.zpic.launcher.ui.actionGrid(8, 340.dp, 97.dp)
        assertTrue(c * r >= 8)
        // Far too small for all of them: as many as fit comfortably.
        val (c2, r2) = com.zpic.launcher.ui.actionGrid(12, 120.dp, 50.dp)
        assertTrue(c2 * r2 < 12)
    }
}

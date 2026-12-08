package com.zpic.launcher

import com.zpic.launcher.ui.USE_PAUSED
import com.zpic.launcher.ui.USE_RESUMED
import com.zpic.launcher.ui.USE_SCREEN_OFF
import com.zpic.launcher.ui.UseEvent
import com.zpic.launcher.ui.durationText
import com.zpic.launcher.ui.foregroundTimes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScreenTimeTest {
    private val m = 60_000L

    @Test fun eachAppCountsWhileItIsInFront() {
        val t = foregroundTimes(listOf(
            UseEvent("a", USE_RESUMED, 10 * m), UseEvent("a", USE_PAUSED, 25 * m),
            UseEvent("b", USE_RESUMED, 30 * m), UseEvent("b", USE_PAUSED, 31 * m),
        ), from = 0, now = 60 * m)
        assertEquals(15 * m, t["a"]); assertEquals(1 * m, t["b"])
    }

    @Test fun anotherAppOrTheScreenGoingOffEndsIt() {
        val t = foregroundTimes(listOf(
            // b comes forward before a's pause arrives; then the screen goes off with b in front.
            UseEvent("a", USE_RESUMED, 0), UseEvent("b", USE_RESUMED, 5 * m), UseEvent("a", USE_PAUSED, 5 * m), UseEvent("", USE_SCREEN_OFF, 9 * m),
        ), from = 0, now = 60 * m)
        assertEquals(5 * m, t["a"]); assertEquals(4 * m, t["b"])
    }

    @Test fun inFrontAtMidnightAndStillInFrontNow() {
        val t = foregroundTimes(listOf(UseEvent("a", USE_PAUSED, 3 * m), UseEvent("b", USE_RESUMED, 50 * m)), from = 0, now = 60 * m)
        assertEquals(3 * m, t["a"]); assertEquals(10 * m, t["b"])
    }

    @Test fun theLauncherIsntCounted() {
        val t = foregroundTimes(listOf(UseEvent("home", USE_RESUMED, 0), UseEvent("home", USE_PAUSED, 30 * m)), 0, 60 * m, skip = setOf("home"))
        assertNull(t["home"])
    }

    @Test fun durationsReadNaturally() {
        assertEquals("< 1 m", durationText(20_000))
        assertEquals("48 m", durationText(48 * m))
        assertEquals("2 h", durationText(120 * m))
        assertEquals("2 h 14 m", durationText(134 * m))
    }
}

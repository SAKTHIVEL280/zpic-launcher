package com.zpic.launcher

import com.zpic.launcher.data.PagesReturn
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PagesReturnTest {
    private val window = 10_000L

    @Test fun aQuickReturnFindsTheAppPagesStillOpen() {
        val r = PagesReturn()
        r.opened(fromPages = true, now = 1_000)
        assertTrue(r.leaving(now = 1_400))
        assertTrue(r.back(now = 1_400 + 9_000, windowMs = window))
    }

    @Test fun aLateReturnGoesHome() {
        val r = PagesReturn()
        r.opened(fromPages = true, now = 1_000)
        assertTrue(r.leaving(now = 1_300))
        assertFalse(r.back(now = 1_300 + 10_001, windowMs = window))
    }

    @Test fun anAppOpenedFromHomeNeverReopensTheAppPages() {
        val r = PagesReturn()
        r.opened(fromPages = false, now = 1_000)
        assertFalse(r.leaving(now = 1_200))
        assertFalse(r.back(now = 2_000, windowMs = window))
    }

    @Test fun leavingForSomethingElseIsNotAnAppTakingOver() {
        val r = PagesReturn()
        // Opened, came straight back, and later the screen turned off: that later stop isn't the app's.
        r.opened(fromPages = true, now = 1_000)
        assertFalse(r.leaving(now = 60_000))
        assertFalse(r.back(now = 61_000, windowMs = window))
    }

    @Test fun eachTripAnswersOnce() {
        val r = PagesReturn()
        r.opened(fromPages = true, now = 1_000)
        r.leaving(now = 1_100)
        assertTrue(r.back(now = 2_000, windowMs = window))
        // Going away again without opening an app (the screen off) doesn't bring the pages back.
        assertFalse(r.leaving(now = 3_000))
        assertFalse(r.back(now = 3_500, windowMs = window))
    }

    @Test fun aWindowOfZeroTurnsItOff() {
        val r = PagesReturn()
        r.opened(fromPages = true, now = 1_000)
        r.leaving(now = 1_100)
        assertFalse(r.back(now = 1_200, windowMs = 0))
    }
}

package com.zpic.launcher

import com.zpic.launcher.data.AppVisibility
import com.zpic.launcher.data.DrawerFolder
import com.zpic.launcher.data.FocusMode
import com.zpic.launcher.data.Gate
import com.zpic.launcher.data.LaunchGate
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.Surface
import com.zpic.launcher.data.hideApps
import com.zpic.launcher.system.LUMA_COLS
import com.zpic.launcher.system.LUMA_ROWS
import com.zpic.launcher.system.WallLuma
import com.zpic.launcher.system.WallpaperFacts
import com.zpic.launcher.system.isLight
import com.zpic.launcher.system.measured
import com.zpic.launcher.system.protection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AppVisibilityTest {
    private val sleep = FocusMode("sleep", "Sleep", hidden = setOf("game"), startHour = 22, endHour = 7)

    @Test fun aFocusModeHidesItsAppsEverywhereWhileItsOn() {
        val v = AppVisibility(Settings(modes = listOf(sleep)), 23)
        Surface.entries.forEach { assertFalse(it.name, v.shows("game", it)) }
        assertTrue(AppVisibility(Settings(modes = listOf(sleep)), 12).shows("game", Surface.AppList))
    }

    @Test fun hiddenAppsLeaveListsButStayWherePlacedOnHome() {
        val v = AppVisibility(Settings(hidden = setOf("h")), 12)
        assertTrue(v.shows("h", Surface.Home))
        listOf(Surface.AppPages, Surface.AppList, Surface.Search, Surface.Recents, Surface.Pickers).forEach { assertFalse(it.name, v.shows("h", it)) }
    }

    @Test fun folderedAppsAreFoundBySearchButNotListedTwice() {
        val v = AppVisibility(Settings(drawerFolders = listOf(DrawerFolder("d", "Work", listOf("mail")))), 12)
        assertFalse(v.shows("mail", Surface.AppList))
        assertTrue(v.shows("mail", Surface.Search))
        assertTrue(v.shows("mail", Surface.AppPages))
    }

    @Test fun hidingTakesAnAppOffThePinnedListAndDock() {
        val s = hideApps(Settings(favorites = listOf("x", "y"), dock = listOf("x"), showDock = true), setOf("x"))
        assertEquals(listOf("y"), s.favorites)
        assertTrue(s.dock.isEmpty())
        assertFalse(s.showDock)
    }
}

class LaunchGateTest {
    private val day = 2026_337

    @Test fun distractingAppsAlwaysPause() {
        assertEquals(Gate.Pause(0), LaunchGate.decide(Settings(distracting = setOf("x")), "x", day))
        assertEquals(Gate.Open, LaunchGate.decide(Settings(), "x", day))
    }

    @Test fun anyAppPausesOnceItsBeenOpenedTheDailyLimit() {
        var s = Settings(openNudge = 2)
        repeat(2) { s = LaunchGate.record(s, "x", day, 0L) }
        assertEquals(Gate.Pause(2), LaunchGate.decide(s, "x", day))
        assertEquals(Gate.Open, LaunchGate.decide(s, "x", day + 1))
    }

    @Test fun recordingCountsAndPutsTheAppFirstInRecents() {
        val s = LaunchGate.record(LaunchGate.record(Settings(), "a", day, 1L), "b", day, 2L)
        assertEquals(listOf("b", "a"), s.recents.map { it.key })
        assertEquals(1, s.launchCounts["a"])
        assertEquals(1, LaunchGate.opensToday(s, "b", day))
    }

    @Test fun theSameDateNextYearIsANewDay() {
        val a = Calendar.getInstance().apply { set(2025, Calendar.MARCH, 3) }
        val b = Calendar.getInstance().apply { set(2026, Calendar.MARCH, 3) }
        assertTrue(LaunchGate.day(a) != LaunchGate.day(b))
    }
}

class WallpaperFactsTest {
    private fun luma(id: Int, level: Float) = WallLuma(id, List(LUMA_COLS * LUMA_ROWS) { level }, List(LUMA_COLS * LUMA_ROWS) { 0f })

    @Test fun aMeasurementOnlyCountsForTheWallpaperItWasTakenFrom() {
        assertEquals(5, WallpaperFacts(id = 5).measured(luma(5, .5f))?.id)
        assertNull(WallpaperFacts(id = 6).measured(luma(5, .5f)))
        assertNull(WallpaperFacts(id = -2).measured(luma(-2, .5f)))
    }

    @Test fun measuredPixelsBeatTheSystemsHint() {
        val bright = luma(1, .9f)
        assertTrue(WallpaperFacts(id = 1, supportsDarkText = false).isLight(0f, bright))
        assertFalse(WallpaperFacts(id = 1, supportsDarkText = true).isLight(0f, luma(1, .02f)))
        // Without a measurement, the system's hint decides, unless the home screen is dimmed.
        assertTrue(WallpaperFacts(id = 2, supportsDarkText = true).isLight(.1f, null))
        assertFalse(WallpaperFacts(id = 2, supportsDarkText = true).isLight(.3f, null))
    }

    @Test fun midTonesNeedProtectionAndExtremesDont() {
        // Around 0.2, neither white nor dark ink reaches 4.5:1.
        assertTrue(WallpaperFacts(primaryLuminance = .2f).protection() > 0f)
        assertEquals(0f, WallpaperFacts(primaryLuminance = 0f).protection(), 0f)
        assertEquals(0f, WallpaperFacts().protection(), 0f)
    }
}

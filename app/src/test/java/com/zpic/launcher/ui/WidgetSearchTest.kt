package com.zpic.launcher.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetSearchTest {
    private val groups = listOf(
        "Clock" to listOf(1 to "Analog clock", 2 to "World clock"),
        "Google" to listOf(3 to "At a glance", 4 to "Search bar"),
        "Weather" to listOf(5 to "Forecast"),
    )

    @Test fun noQueryShowsEverything() = assertEquals(groups, matching(groups, "  "))

    @Test fun anAppsNameBringsAllItsWidgets() = assertEquals(listOf(groups[1]), matching(groups, "goog"))

    @Test fun aWidgetsNameBringsOnlyThatWidgetUnderItsApp() =
        assertEquals(listOf("Google" to listOf(4 to "Search bar")), matching(groups, "SEARCH"))

    @Test fun matchesAcrossAppsAndNothingMatchesToNothing() {
        assertEquals(listOf("Clock" to listOf(1 to "Analog clock", 2 to "World clock")), matching(groups, "clock"))
        assertEquals(emptyList<Pair<String, List<Pair<Int, String>>>>(), matching(groups, "camera"))
    }
}

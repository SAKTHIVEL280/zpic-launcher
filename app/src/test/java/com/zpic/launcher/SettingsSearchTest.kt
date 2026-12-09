package com.zpic.launcher

import com.zpic.launcher.ui.settings.searchSettings
import com.zpic.launcher.ui.settings.settingsIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchTest {
    @Test fun otherNamesFindTheSetting() {
        // Dark mode, and the dark theme's own colours, both answer "dark".
        assertTrue(searchSettings("dark").take(2).any { it.title == "Theme" })
        assertTrue(searchSettings("vibration").any { it.title == "Haptics" })
        assertTrue(searchSettings("font").any { it.title == "Typeface" })
    }

    @Test fun everyWordMustMatchTheStartOfAWord() {
        assertEquals("Clock style", searchSettings("clo sty").first().title)
        assertTrue(searchSettings("zzz").isEmpty())
        assertTrue(searchSettings("   ").isEmpty())
    }

    @Test fun aTitleStartingWithTheQueryComesFirst() {
        assertEquals("Dock apps", searchSettings("dock a").first().title)
        val grid = searchSettings("columns")
        assertEquals(setOf("Home screen", "App pages"), grid.filter { it.title == "Columns" }.map { it.page }.toSet())
    }

    @Test fun everyResultOpensARealPage() {
        val pages = setOf("Customize", "Look and feel", "Clock", "Home screen", "App pages", "Icons", "Wallpaper", "Gestures", "Notifications", "Dynamic island", "Focus", "Backup", "Updates", "Permissions", "Help and feedback")
        assertTrue(settingsIndex.all { it.page in pages })
        // No two results on one page would flash the same row.
        assertEquals(settingsIndex.size, settingsIndex.map { it.page to it.row }.toSet().size)
    }
}

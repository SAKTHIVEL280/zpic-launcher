package com.zpic.launcher

import com.zpic.launcher.ui.settings.searchSettings
import com.zpic.launcher.ui.settings.settingsIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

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

    /**
     * The search index and the settings pages are written apart, so this reads the pages' source and holds them
     * together: every row has an entry, every entry opens a row that's there, and a row's choices are search words.
     */
    @Test fun everyRowIsFoundAndEveryEntryOpensARow() {
        val src = File("src/main/java/com/zpic/launcher/ui/settings/SettingsActivity.kt").readText()
        fun titles(pattern: String) = Regex(pattern).findAll(src).map { it.groupValues[1] }.toSet()
        val rows = titles("""\b(?:Toggle|Choice|Range|GestureRow|PermissionToggle|ColorRow)\(\s*"([^"$]+)"""") + titles("""key = "([^"$]+)"""")
        // Not settings: the More fold, the welcome screen's first picks (each is a setting found under its own row),
        // which theme's colours are being edited, the motion preview and the update status.
        val notSettings = setOf("More: ", "Show apps as", "Icon style", "Editing colours for", "Motion preview", "New version")
        val indexed = settingsIndex.map { it.row }.toSet()
        assertEquals("rows search can't find", emptySet<String>(), rows - indexed - notSettings)
        val opens = rows + titles("""\bGroup\(\s*"([^"$]+)"""") + titles("""\bNote\(\s*"([^"$]+)"""") + titles("""\bAccess\(\s*"([^"$]+)"""") +
            com.zpic.launcher.ui.DockPanel.entries.map { "${it.title} panel" }
        assertEquals("entries with no row to open", emptySet<String>(), indexed - opens)
    }

    @Test fun aRowsChoicesFindIt() {
        assertTrue(searchSettings("grow").any { it.title == "App pages open by" })
        assertTrue(searchSettings("carousel").any { it.title == "Home pages" })
        assertTrue(searchSettings("cookie").any { it.title == "Shape" })
        assertTrue(searchSettings("screenshot").any { it.title == "Swipe left" })
        assertTrue(searchSettings("recents").any { it.title == "Swipe down" })
        assertTrue(searchSettings("squircle").any { it.title == "Shape" })
    }
}

package com.zpic.launcher

import com.zpic.launcher.data.DockStyle
import com.zpic.launcher.data.SettingBounds
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.sane
import com.zpic.launcher.ui.settings.Shown
import com.zpic.launcher.ui.settings.ShownWhen
import com.zpic.launcher.ui.settings.resultLine
import com.zpic.launcher.ui.settings.settingsIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Each settings row's show condition and each slider's range, written once and read by the page, search and sane(). */
class SettingRulesTest {
    private val src = File("src/main/java/com/zpic/launcher/ui/settings/SettingsActivity.kt").readText()

    /** Every rule, by its name in Shown. */
    private val rules: Map<String, ShownWhen> = Shown::class.java.declaredFields
        .filter { ShownWhen::class.java.isAssignableFrom(it.type) }
        .associate { f -> f.isAccessible = true; f.name to f.get(Shown) as ShownWhen }

    @Test fun everyRuleSearchSaysIsOneAPageChecks() {
        // The fold being open isn't a setting, so that one is only said.
        val unchecked = setOf("SearchFold")
        assertTrue(rules.size > 20)
        assertEquals("rules no page checks", emptySet<String>(), rules.keys.filter { it !in unchecked && "Shown.$it(s)" !in src }.toSet())
    }

    @Test fun everyEntryThatSaysWhatShowsItNamesARule() {
        val known = rules.values.toSet()
        assertTrue(settingsIndex.mapNotNull { it.shownWhen }.all { it in known })
    }

    @Test fun aResultSaysWhatShowsItOnlyWhileItIsHidden() {
        val e = settingsIndex.first { it.title == "Vibrate for news" }
        assertEquals("Dynamic island · shows when the island is on", resultLine(e, Settings(island = false)))
        assertEquals("Dynamic island", resultLine(e, Settings(island = true)))
        // A rule with no check always says it.
        val fold = settingsIndex.first { it.shownWhen == Shown.SearchFold }
        assertTrue(resultLine(fold, Settings()).contains("shows when"))
    }

    @Test fun theDockRowsShowOnlyWhenTheDockDoes() {
        // Said as "the dock is on" before, while the page also needed apps in it.
        assertFalse(Shown.Dock(Settings(showDock = true, dock = emptyList())))
        assertTrue(Shown.Dock(Settings(showDock = true, dock = listOf("a"))))
        assertFalse(Shown.DockBackground(Settings(showDock = true, dock = listOf("a"), dockStyle = DockStyle.Plain)))
        // Both dock colour rows, on Look and feel and on Home screen, name the one rule.
        assertEquals(setOf(Shown.DockBackground), settingsIndex.filter { it.title == "Dock colour" || it.title == "Dock background" }.map { it.shownWhen }.toSet())
    }

    @Test fun aLoadedValueIsHeldToItsSlidersRange() {
        val wild = Settings(iconSize = 500, homeLabelSize = 1, drawerTextSize = 99, animSpeed = 9f, gestureReach = 0f, wallpaperDim = 1f, openNudge = -4, pauseSeconds = 1000).sane()
        assertEquals(SettingBounds.iconSize.last, wild.iconSize)
        assertEquals(SettingBounds.homeLabelSize.first, wild.homeLabelSize)
        assertEquals(SettingBounds.drawerTextSize.last, wild.drawerTextSize)
        assertEquals(SettingBounds.animSpeed.endInclusive, wild.animSpeed, 0f)
        assertEquals(SettingBounds.gestureReach.start, wild.gestureReach, 0f)
        assertEquals(SettingBounds.wallpaperDim.endInclusive, wild.wallpaperDim, 0f)
        assertEquals(SettingBounds.openNudge.first, wild.openNudge)
        assertEquals(SettingBounds.pauseSeconds.last, wild.pauseSeconds)
    }

    @Test fun noSliderRetypesItsRange() {
        // The ranges that used to be typed beside the clamp; each slider now reads SettingBounds.
        listOf("40f..72f", "9f..18f", "16f..34f", "3f..6f", "4f..8f", "3f..60f", "3f..20f", "0f..30f", "0f..0.7f").forEach {
            assertFalse("a slider retypes $it", it in src)
        }
    }
}

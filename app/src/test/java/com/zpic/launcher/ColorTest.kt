package com.zpic.launcher

import com.zpic.launcher.data.ClockTint
import com.zpic.launcher.data.ColourSlot
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.colours
import com.zpic.launcher.data.forTheme
import com.zpic.launcher.data.withColour
import com.zpic.launcher.data.withColours
import com.zpic.launcher.ui.hexOf
import com.zpic.launcher.ui.parseHex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ColorTest {
    @Test fun hexReadsTheWaysPeopleTypeIt() {
        assertEquals(0xFFFF7043.toInt(), parseHex("#FF7043"))
        assertEquals(0xFFFF7043.toInt(), parseHex("ff7043"))
        assertEquals(0xFFFFFFFF.toInt(), parseHex("#fff"))
        assertEquals(0x80FF7043.toInt(), parseHex("#80FF7043"))
        assertNull(parseHex("#12"))
        assertNull(parseHex("orange"))
    }

    @Test fun hexWritesBackWhatItRead() {
        assertEquals("#FF7043", hexOf(0xFFFF7043.toInt()))
        assertEquals("#80FF7043", hexOf(0x80FF7043.toInt()))
        assertEquals(0x80FF7043.toInt(), parseHex(hexOf(0x80FF7043.toInt())))
    }

    @Test fun theDarkThemeShowsItsOwnColoursAndTheLightOneItsOwn() {
        val light = Settings().withColour(ColourSlot.HomeText, 0xFF111111.toInt()).withColour(ColourSlot.Clock, 0xFFFF0000.toInt())
        val both = light.copy(darkColours = mapOf(ColourSlot.HomeText.name to 0xFFEEEEEE.toInt()))
        assertEquals(0xFF111111.toInt(), both.forTheme(false).homeTextColor)
        assertEquals(0xFFEEEEEE.toInt(), both.forTheme(true).homeTextColor)
        // The dark set has no clock colour, so the dark theme's clock goes back to automatic.
        assertEquals(ClockTint.Wallpaper, both.forTheme(true).clockTint)
        assertEquals(ClockTint.Custom, both.forTheme(false).clockTint)
        // Without a dark set, both themes look the same.
        assertEquals(light, light.forTheme(true))
    }

    @Test fun aSavedSetComesBackExactly() {
        val s = Settings().withColour(ColourSlot.Dock, 0x80FFB74D.toInt()).withColour(ColourSlot.IconBg, 0xFF263238.toInt())
        val set = s.colours()
        assertEquals(s.colours(), Settings().withColours(set).colours())
        assertEquals(emptyMap<String, Int>(), s.withColours(emptyMap()).colours())
    }
}

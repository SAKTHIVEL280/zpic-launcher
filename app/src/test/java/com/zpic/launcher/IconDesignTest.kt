package com.zpic.launcher

import com.zpic.launcher.data.IconColourSource
import com.zpic.launcher.data.IconDesign
import com.zpic.launcher.data.IconEdge
import com.zpic.launcher.data.IconFill
import com.zpic.launcher.data.SettingBounds
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.SettingsJson
import com.zpic.launcher.data.sane
import com.zpic.launcher.icons.IconColors
import com.zpic.launcher.icons.contrastOf
import com.zpic.launcher.icons.dominantColour
import com.zpic.launcher.icons.luminanceOf
import com.zpic.launcher.icons.nearColour
import com.zpic.launcher.icons.ownIconColours
import com.zpic.launcher.ui.settings.searchSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Icon design: each app's own colour, the colours made from it, and the design kept and found in settings. */
class IconDesignTest {
    private val red = 0xFFD32F2F.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val grey = 0xFF808080.toInt()
    // A light theme's icon colours, and a dark theme's.
    private val lightTheme = IconColors(0xFFE3E8FF.toInt(), 0xFF1B2A6B.toInt(), 0xFFF2F2F2.toInt(), 0xFF3949AB.toInt(), 0xFF3949AB.toInt())
    private val darkTheme = IconColors(0xFF1B2A6B.toInt(), 0xFFDDE3FF.toInt(), 0xFF2A2A2A.toInt(), 0xFFB0BCFF.toInt(), 0xFFFFFFFF.toInt())

    /** An icon of [n] pixels: a plate of [plate] with a logo of [logo] covering [logoShare] of it. */
    private fun icon(plate: Int, logo: Int, logoShare: Float, n: Int = 1000) = IntArray(n) { if (it < n * logoShare) logo else plate }

    @Test fun anIconIsKnownByItsColourNotItsWhiteLogo() {
        val c = dominantColour(icon(red, white, .3f))
        assertNotNull(c)
        assertTrue("reads red", nearColour(c!!, red, 20))
    }

    @Test fun aGreyIconKeepsTheThemesColours() {
        assertNull(dominantColour(icon(grey, white, .3f)))
        assertNull(dominantColour(IntArray(100) { 0 }))
    }

    @Test fun ownColoursSuitALightThemeAndADarkOne() {
        val light = ownIconColours(red, lightTheme)
        assertTrue("pale plate in a light theme", luminanceOf(light.tonalBg) > luminanceOf(light.tonalFg))
        assertTrue("the symbol reads", contrastOf(light.tonalBg, light.tonalFg) >= 3f)
        val dark = ownIconColours(red, darkTheme)
        assertTrue("deep plate in a dark theme", luminanceOf(dark.tonalBg) < luminanceOf(dark.tonalFg))
        assertTrue("the symbol reads", contrastOf(dark.tonalBg, dark.tonalFg) >= 3f)
    }

    @Test fun evenAPaleColourGetsASymbolThatReads() {
        val pale = 0xFFFFF59D.toInt()
        listOf(lightTheme, darkTheme).forEach { t ->
            val c = ownIconColours(pale, t)
            assertTrue(contrastOf(c.tonalBg, c.tonalFg) >= 3f)
        }
    }

    @Test fun aDesignIsKeptAndHeldToItsRange() {
        val d = IconDesign(logoScale = 1.15f, colours = IconColourSource.App, fill = IconFill.Swirl, shine = true, shadow = true, edge = IconEdge.Bold, grain = true)
        val back = SettingsJson.decodeFromString(Settings.serializer(), SettingsJson.encodeToString(Settings.serializer(), Settings(iconDesign = d)))
        assertEquals(d, back.iconDesign)
        assertEquals(SettingBounds.logoScale.endInclusive, Settings(iconDesign = IconDesign(logoScale = 3f)).sane().iconDesign.logoScale, 0f)
        // A setup saved before icon design loads with none.
        assertEquals(IconDesign(), SettingsJson.decodeFromString(Settings.serializer(), """{"gridScaled":true}""").iconDesign)
    }

    @Test fun searchFindsEveryPartOfTheDesign() {
        fun finds(q: String, title: String) = assertTrue("\"$q\" finds $title", searchSettings(q).any { it.title == title })
        finds("logo size", "Logo size")
        finds("each app", "Colours from")
        finds("gradient", "Background fill")
        finds("swirl", "Background fill")
        finds("shadow", "Logo shadow")
        finds("shine", "Shine")
        finds("outline", "Edge")
        finds("texture", "Grain")
        assertTrue(searchSettings("studio").size >= 7)
    }
}

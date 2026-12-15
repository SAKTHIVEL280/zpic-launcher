package com.zpic.launcher

import com.zpic.launcher.data.IconShape
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.SettingsJson
import com.zpic.launcher.ui.Pebble
import com.zpic.launcher.ui.joinRound
import com.zpic.launcher.ui.settings.searchSettings
import com.zpic.launcher.ui.stretches
import com.zpic.launcher.ui.title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The pebble shape: offered for icons and the shelf, kept when saved, and a smooth stone. */
class PebbleTest {
    @Test fun itIsOfferedAndFoundByName() {
        assertTrue(IconShape.Pebble in IconShape.entries)
        assertEquals("Pebble", IconShape.Pebble.title)
        // Both the icon shape and the shelf's own shape find it by name.
        val found = searchSettings("pebble").map { it.title }
        assertTrue("Shape" in found)
        assertTrue("Shelf shape" in found)
    }

    @Test fun aChosenPebbleIsKept() {
        val saved = SettingsJson.encodeToString(Settings.serializer(), Settings(iconShape = IconShape.Pebble, shelfShape = IconShape.Pebble))
        val back = SettingsJson.decodeFromString(Settings.serializer(), saved)
        assertEquals(IconShape.Pebble, back.iconShape)
        assertEquals(IconShape.Pebble, back.shelfShape)
    }

    @Test fun itIsARoundedBlobNotAStrip() {
        // A blob: the shelf gives each app its own pebble, and joins the screen's edge as a pill.
        assertFalse(IconShape.Pebble.stretches)
        assertEquals(.5f, IconShape.Pebble.joinRound, 0f)
    }

    @Test fun itIsASmoothStoneWiderThanTall() {
        val b = Pebble.calculateBounds()
        val w = b[2] - b[0]; val h = b[3] - b[1]
        assertTrue("wider than tall", w > h)
        assertTrue("not a sliver", h > w * .7f)
        // Every corner rounded: no sharp points, so its outline is made only of curves.
        assertTrue(Pebble.cubics.size >= 12)
    }
}

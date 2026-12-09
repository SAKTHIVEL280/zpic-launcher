package com.zpic.launcher

import com.zpic.launcher.system.IslandGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IslandGeometryTest {
    private val w = 1080
    private val d = 2.75f
    private val status = 110

    @Test fun findsTheCameraWhereverItIs() {
        val middle = IslandGeometry.hole(w, status, listOf(intArrayOf(505, 30, 575, 100)))
        assertEquals(540f, middle.cx, .1f); assertEquals(IslandGeometry.Side.Center, IslandGeometry.side(middle, w))
        val left = IslandGeometry.hole(w, status, listOf(intArrayOf(0, 0, 0, 0), intArrayOf(40, 39, 128, 127)))
        assertEquals(IslandGeometry.Side.Left, IslandGeometry.side(left, w))
        val right = IslandGeometry.hole(w, status, listOf(intArrayOf(950, 35, 1030, 115)))
        assertEquals(IslandGeometry.Side.Right, IslandGeometry.side(right, w))
        // No cutout: a virtual one, centred in the status bar.
        val none = IslandGeometry.hole(w, status, emptyList())
        assertTrue(none.none); assertEquals(540f, none.cx, .1f)
        // A cutout at the bottom of the screen isn't the camera at the top.
        assertTrue(IslandGeometry.hole(w, status, listOf(intArrayOf(500, 2300, 580, 2380))).none)
    }

    @Test fun theIslandAlwaysCoversTheHoleAndGrowsTowardTheMiddle() {
        for (hole in listOf(intArrayOf(505, 30, 575, 100), intArrayOf(40, 39, 128, 127), intArrayOf(950, 35, 1030, 115), intArrayOf(262, 0, 818, 171))) {
            val h = IslandGeometry.hole(w, status, listOf(hole))
            val c = IslandGeometry.compact(h, w, d, 90f, 90f)
            assertTrue("covers ${hole.toList()}", c.left <= hole[0] + 1 && c.right >= hole[2] - 1 && c.top <= hole[1] + 1 && c.bottom >= hole[3] - 1)
            assertTrue("on screen", c.left >= 0f && c.right <= w)
            val card = IslandGeometry.card(h, w, d, 200f)
            assertTrue("card covers ${hole.toList()}", card.left <= hole[0] + 1 && card.right >= hole[2] - 1 && card.top <= hole[1] + 1)
            assertTrue("card on screen", card.left >= 0f && card.right <= w)
        }
        // A hole to the left: everything it shows goes to its right.
        val left = IslandGeometry.hole(w, status, listOf(intArrayOf(40, 39, 128, 127)))
        val c = IslandGeometry.compact(left, w, d, 90f, 90f)
        assertTrue(c.right - 128 > 170f)
        // In the middle: as much on each side.
        val mid = IslandGeometry.hole(w, status, listOf(intArrayOf(505, 30, 575, 100)))
        val m = IslandGeometry.compact(mid, w, d, 90f, 90f)
        assertEquals(540f - m.left, m.right - 540f, 1f)
    }

    @Test fun aSlimPillWhateverBoxThePhoneReports() {
        // A box as tall as the status bar round a small lens: the island stays a slim pill, not the whole box.
        val tall = IslandGeometry.hole(w, status, listOf(intArrayOf(500, 0, 580, 110)))
        assertTrue(IslandGeometry.height(tall, d) <= 40f * d + .5f)
        assertTrue(IslandGeometry.height(tall, d) >= 80f * .8f)
        // Bigger and smaller as set, the notch still covered as it is.
        val mid = IslandGeometry.hole(w, status, listOf(intArrayOf(505, 30, 575, 100)))
        assertTrue(IslandGeometry.height(mid, d, 1.3f) > IslandGeometry.height(mid, d))
        assertTrue(IslandGeometry.height(mid, d, .7f) < IslandGeometry.height(mid, d))
        val notch = IslandGeometry.hole(w, status, listOf(intArrayOf(262, 0, 818, 171)))
        assertEquals(171f, IslandGeometry.height(notch, d, .7f), .1f)
        // The card is as wide as asked, within the screen.
        assertEquals(300f * d, IslandGeometry.card(mid, w, d, 100f, 300f * d).width, 1f)
        assertTrue(IslandGeometry.card(mid, w, d, 100f, 900f * d).right <= w)
    }
}

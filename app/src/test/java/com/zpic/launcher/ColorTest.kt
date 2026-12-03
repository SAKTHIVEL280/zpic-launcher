package com.zpic.launcher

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
}

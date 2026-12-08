package com.zpic.launcher

import com.zpic.launcher.ui.clipLength
import com.zpic.launcher.ui.clipOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class VoiceNotesTest {
    @Test fun aClipIsReadFromItsName() {
        val c = clipOf(File("1765000000000_7250.m4a"))!!
        assertEquals(1765000000000L, c.at); assertEquals(7250L, c.length)
        // The recording in progress and anything else in the folder aren't clips.
        assertNull(clipOf(File("recording.tmp")))
        assertNull(clipOf(File("notes_x.m4a")))
    }

    @Test fun lengthsReadLikeATimer() {
        assertEquals("0:07", clipLength(7250))
        assertEquals("1:32", clipLength(92_000))
        assertEquals("12:05", clipLength(725_000))
    }
}

package com.zpic.launcher

import com.zpic.launcher.ui.STRETCH_MAX
import com.zpic.launcher.ui.stretchScales
import org.junit.Assert.assertEquals
import org.junit.Test

class ClockFitTest {
    @Test fun keepingItsShapeScalesEvenly() {
        assertEquals(2f to 2f, stretchScales(2f, 5f, 6f, stretch = false))
        assertEquals(6f to 6f, stretchScales(9f, 8f, 6f, stretch = false))
    }

    @Test fun fillingTheFrameScalesEachAxis() {
        // A frame made taller only: the digits get taller, the width stays.
        assertEquals(2f to 3f, stretchScales(2f, 3f, 6f, stretch = true))
        // Never more than STRETCH_MAX out of shape, either way.
        assertEquals(1f to STRETCH_MAX, stretchScales(1f, 5f, 6f, stretch = true))
        assertEquals(STRETCH_MAX to 1f, stretchScales(5f, 1f, 6f, stretch = true))
    }
}

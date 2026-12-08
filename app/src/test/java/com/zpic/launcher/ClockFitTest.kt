package com.zpic.launcher

import com.zpic.launcher.ui.STRETCH_TALL
import com.zpic.launcher.ui.timeScales
import org.junit.Assert.assertEquals
import org.junit.Test

class ClockFitTest {
    @Test fun keepingItsShapeScalesEvenly() {
        assertEquals(2f to 2f, timeScales(2f, 5f, 6f, stretch = false))
        assertEquals(6f to 6f, timeScales(9f, 8f, 6f, stretch = false))
    }

    @Test fun stretchingGrowsTallerButNeverWider() {
        // A frame made taller: the digits keep the width they fit and grow taller to fill it.
        assertEquals(2f to 4f, timeScales(2f, 4f, 6f, stretch = true))
        // As far as STRETCH_TALL, no further.
        assertEquals(1f to STRETCH_TALL, timeScales(1f, 9f, 6f, stretch = true))
        // A frame made wider only: nothing to stretch into, so it's the even scale.
        assertEquals(1f to 1f, timeScales(5f, 1f, 6f, stretch = true))
    }
}

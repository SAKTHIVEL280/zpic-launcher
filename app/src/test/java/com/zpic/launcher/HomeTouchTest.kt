package com.zpic.launcher

import androidx.compose.ui.geometry.Offset
import com.zpic.launcher.data.Gesture
import com.zpic.launcher.data.GestureBinding
import com.zpic.launcher.data.Settings
import com.zpic.launcher.ui.GestureKind
import com.zpic.launcher.ui.HomeTouch
import com.zpic.launcher.ui.SwipeFeedback
import com.zpic.launcher.ui.SwipePath
import com.zpic.launcher.ui.usableGesture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Home's touch replayed finger by finger: one finger, two fingers and the edge swipe, through the one module. */
class HomeTouchTest {
    private val search = GestureBinding(Gesture.Search)
    private val ran = mutableListOf<Triple<GestureBinding, GestureKind?, Boolean>>()

    private fun touch(s: Settings) = HomeTouch(SwipeFeedback()).apply {
        settings = s
        usable = { usableGesture(it, layoutLocked = false) { true } }
        fire = 100f; twoSlop = 100f
        run = { b, k, hinted -> ran += Triple(b, k, hinted) }
    }

    private fun pair(a: Offset, b: Offset) = listOf(1L to a, 2L to b)

    @Test fun twoFingersSwipedLeftRunTheirGestureOnceWithItsHint() {
        val t = touch(Settings(twoFingerLeft = search))
        t.touchStart()
        assertFalse(t.fingers(listOf(1L to Offset(500f, 500f))))
        assertTrue(t.fingers(pair(Offset(500f, 500f), Offset(500f, 700f))))
        t.fingers(pair(Offset(380f, 500f), Offset(380f, 700f)))
        assertEquals(search, t.hint.binding)
        t.fingers(emptyList())
        t.touchEnd()
        assertEquals(listOf(Triple(search, GestureKind.TwoLeft, true)), ran)
        assertNull(t.hint.binding)
    }

    @Test fun aPairThatChangesFingersMakesNothing() {
        val t = touch(Settings(twoFingerLeft = search))
        t.touchStart()
        t.fingers(pair(Offset(500f, 500f), Offset(500f, 700f)))
        // The second finger lifts and another lands far to the left: not a swipe left.
        t.fingers(listOf(1L to Offset(500f, 500f), 3L to Offset(100f, 700f)))
        t.fingers(listOf(1L to Offset(500f, 500f), 3L to Offset(0f, 700f)))
        t.touchEnd()
        assertTrue(ran.isEmpty())
    }

    @Test fun cancelledMidGestureNothingRunsAndTheHintGoes() {
        val t = touch(Settings(twoFingerLeft = search))
        t.touchStart()
        t.fingers(pair(Offset(500f, 500f), Offset(500f, 700f)))
        t.fingers(pair(Offset(340f, 500f), Offset(340f, 700f)))
        t.touchEnd(cancelled = true)
        assertTrue(ran.isEmpty())
        assertNull(t.hint.binding)
        assertFalse(t.twoFingers)
    }

    @Test fun overTheAppPagesAPinchIsTheirs() {
        val t = touch(Settings(twoFingerLeft = search))
        t.touchStart()
        t.fingers(pair(Offset(500f, 500f), Offset(500f, 700f)))
        t.fingers(pair(Offset(340f, 500f), Offset(340f, 700f)))
        t.touchEnd(allowed = false)
        assertTrue(ran.isEmpty())
    }

    @Test fun twoFingersHintShowsAboveBothFromBetweenThem() {
        val t = touch(Settings(twoFingerLeft = search))
        t.toWindow = { it + Offset(0f, 40f) }
        t.touchStart()
        t.fingers(pair(Offset(400f, 900f), Offset(600f, 700f)))
        assertEquals(Offset(500f, 740f), t.hint.startPoint)
    }

    @Test fun aOneFingerHintStartsWhereTheFingerCameDown() {
        val t = touch(Settings(swipeRight = search))
        t.toWindow = { it + Offset(0f, 40f) }
        t.oneStart(Offset(300f, 800f))
        assertEquals(Offset(300f, 840f), t.hint.startPoint)
    }

    @Test fun oneFingerAndTheEdgeSwipeRunAtTheSameDistance() {
        val t = touch(Settings(swipeRight = search))
        t.oneStart(Offset(100f, 500f)); t.oneMove(90f, 0f, false)
        assertEquals(SwipePath.Release.Nothing, t.oneEnd(0f, false))
        t.edgePull(90f, false); t.edgePull(90f, true)
        assertTrue(ran.isEmpty())
        t.oneStart(Offset(100f, 500f)); t.oneMove(110f, 0f, false); t.oneEnd(0f, false)
        t.edgePull(110f, false); t.edgePull(110f, true)
        assertEquals(listOf(GestureKind.SwipeRight, GestureKind.SwipeRight), ran.map { it.second })
    }

    @Test fun aSecondFingerCutsAnEdgeSwipeShort() {
        val t = touch(Settings(swipeRight = search))
        t.edgePull(60f, false)
        assertEquals(search, t.hint.binding)
        t.touchStart()
        t.fingers(pair(Offset(500f, 500f), Offset(500f, 700f)))
        assertTrue(t.twoFingers)
        t.edgePull(150f, false)
        assertNull(t.hint.binding)
        t.edgePull(150f, true)
        assertTrue(ran.isEmpty())
    }

    @Test fun theEdgeSwipeDoesNothingWhileItIsNotAllowed() {
        val t = touch(Settings(swipeRight = search))
        t.edgeAllowed = { false }
        t.edgePull(150f, false); t.edgePull(150f, true)
        assertTrue(ran.isEmpty())
    }

    @Test fun aSwipeUpOpensThePagesAndRunsNothing() {
        val t = touch(Settings())
        t.oneStart(Offset(500f, 1500f))
        t.oneMove(0f, -150f, false)
        assertEquals(SwipePath.Release.OpenPages, t.oneEnd(0f, true))
        assertTrue(ran.isEmpty())
    }
}

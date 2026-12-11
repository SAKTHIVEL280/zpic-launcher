package com.zpic.launcher

import com.zpic.launcher.data.Gesture
import com.zpic.launcher.data.GestureBinding
import com.zpic.launcher.data.Settings
import com.zpic.launcher.ui.GestureKind
import com.zpic.launcher.ui.SwipePath
import com.zpic.launcher.ui.SwipePath.Release
import com.zpic.launcher.ui.binding
import com.zpic.launcher.ui.ticksAsItRuns
import com.zpic.launcher.ui.usableGesture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One-finger swipes on home, through SwipePath: the hint and the release follow one rule. */
class SwipePathTest {
    private val fire = 100f
    private val left = GestureBinding(Gesture.Search)
    private val right = GestureBinding(Gesture.Notifications)
    private val down = GestureBinding(Gesture.QuickSettings)
    private fun path(vararg off: GestureKind) = SwipePath(fire) { k ->
        when (k) { GestureKind.SwipeLeft -> left; GestureKind.SwipeRight -> right; GestureKind.SwipeDown -> down; else -> null }.takeIf { k !in off }
    }

    @Test fun aSwipeLeftDrawnDownwardStaysASwipeLeft() {
        val p = path()
        p.move(-60f, 0f)
        assertEquals(GestureKind.SwipeLeft, p.now()?.kind)
        // Locked half way: a long pull down afterwards can't make it swipe down.
        p.move(0f, 400f)
        assertEquals(GestureKind.SwipeLeft, p.now()?.kind)
        assertEquals(Release.Nothing, p.release())
        p.move(-60f, 0f)
        assertEquals(left, (p.release() as Release.Run).hint.binding)
    }

    @Test fun onceASideHintShowsItCantBecomeDown() {
        val p = path()
        // A seventh of the way left, not yet locked, then mostly down.
        p.move(-20f, 0f)
        p.move(0f, 200f)
        assertNull(p.now())
        assertEquals(Release.Nothing, p.release())
    }

    @Test fun onceADownHintShowsItCantBecomeSideways() {
        val p = path()
        p.move(0f, 20f)
        p.move(300f, 0f)
        assertNull(p.now())
        assertEquals(Release.Nothing, p.release())
    }

    @Test fun whatTheHintShowsIsWhatRuns() {
        val p = path()
        p.move(130f, 10f)
        val hint = p.now()!!
        assertEquals(GestureKind.SwipeRight, hint.kind)
        assertEquals(hint, (p.release() as Release.Run).hint)
    }

    @Test fun shortOrDrawnBackRunsNothing() {
        val p = path()
        p.move(-80f, 0f)
        assertEquals(Release.Nothing, p.release())
        p.move(100f, 0f)
        // Locked left and now back past the start: nothing shows and nothing runs.
        assertNull(p.now())
        assertEquals(Release.Nothing, p.release())
    }

    @Test fun aSwipeThatDoesNothingShowsNothing() {
        val p = path(GestureKind.SwipeLeft)
        p.move(-200f, 0f)
        assertNull(p.now())
        assertEquals(Release.Nothing, p.release())
    }

    @Test fun swipeUpBringsThePagesAlongAndOpensThem() {
        val p = path()
        assertEquals(30f, p.move(0f, -30f)!!, 0f)
        assertEquals(120f, p.move(0f, -120f)!!, 0f)
        assertTrue(p.engaged)
        assertEquals(Release.OpenPages, p.release(velocityY = 0f))
        // A real flick down at the end: the pages settle by the fling instead.
        assertEquals(Release.SettlePages, p.release(velocityY = 2000f, sheetOut = true))
    }

    @Test fun anUpThatComesBackDownIsntSwipeDown() {
        val p = path()
        p.move(0f, -40f)
        p.move(0f, 200f)
        assertNull(p.now())
    }

    @Test fun theEdgeSwipeFollowsThePullAsATotal() {
        val p = path()
        p.moveTo(40f, 0f)
        p.moveTo(120f, 0f)
        assertEquals(120f, p.now()!!.amount, 0f)
        assertEquals(right, (p.release() as Release.Run).hint.binding)
    }
}

class GestureRulesTest {
    @Test fun eachKindReadsItsOwnSetting() {
        val s = Settings(swipeLeft = GestureBinding(Gesture.Lock), twoFingerUp = GestureBinding(Gesture.Recents), pinchOut = GestureBinding(Gesture.Screenshot))
        assertEquals(Gesture.Lock, s.binding(GestureKind.SwipeLeft)?.action)
        assertEquals(Gesture.Recents, s.binding(GestureKind.TwoUp)?.action)
        assertEquals(Gesture.Screenshot, s.binding(GestureKind.PinchOut)?.action)
        assertNull(s.binding(GestureKind.SwipeUp))
    }

    @Test fun onlyAGestureThatCanRunIsUsable() {
        val installed: (String?) -> Boolean = { it == "here" }
        assertNull(usableGesture(GestureBinding(Gesture.None), false, installed))
        assertNull(usableGesture(GestureBinding(Gesture.App, "gone"), false, installed))
        assertEquals(Gesture.App, usableGesture(GestureBinding(Gesture.App, "here"), false, installed)?.action)
        assertNull(usableGesture(GestureBinding(Gesture.Arrange), true, installed))
        assertEquals(Gesture.Search, usableGesture(GestureBinding(Gesture.Search), true, installed)?.action)
    }

    @Test fun oneTickPerGesture() {
        val s = Settings(gestureQuiet = setOf(GestureKind.SwipeLeft.name))
        // Its hint ticked as it armed.
        assertFalse(ticksAsItRuns(GestureKind.SwipeRight, hinted = true, s))
        // Quiet: no hint, so it ticks as it runs.
        assertTrue(ticksAsItRuns(GestureKind.SwipeLeft, hinted = true, s))
        // Double-tap has no hint.
        assertTrue(ticksAsItRuns(GestureKind.DoubleTap, hinted = false, s))
    }
}

package com.zpic.launcher

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zpic.launcher.data.Gesture
import com.zpic.launcher.data.GestureBinding
import com.zpic.launcher.data.Settings
import com.zpic.launcher.ui.settings.SettingsActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The real home screen and settings on a device, driven by touch: a two-finger pinch opening arrange mode and Done
 * closing it (home touch and the arrange session together), a side swipe showing its hint and running nothing when
 * drawn back, and settings search saying what shows a hidden row only while it's hidden.
 */
/**
 * Two fingers on the screen, through the system's input as real touches: one at [d] px up and left of ([cx], [cy]) and
 * one at [d] down and right, so moving [d] in pinches them together.
 */
private class TwoFingers(private val cx: Float, private val cy: Float) {
    private val ui = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
    private val downTime = android.os.SystemClock.uptimeMillis()
    private var time = downTime

    private fun send(action: Int, count: Int, d: Float) {
        val props = Array(count) { i -> android.view.MotionEvent.PointerProperties().apply { id = i; toolType = android.view.MotionEvent.TOOL_TYPE_FINGER } }
        val coords = Array(count) { i ->
            android.view.MotionEvent.PointerCoords().apply { val s = if (i == 0) -1 else 1; x = cx + s * d; y = cy + s * d; pressure = 1f; size = 1f }
        }
        val e = android.view.MotionEvent.obtain(downTime, time, action, count, props, coords, 0, 0, 1f, 1f, 0, 0, android.view.InputDevice.SOURCE_TOUCHSCREEN, 0)
        ui.injectInputEvent(e, true)
        e.recycle()
        time += 16
        Thread.sleep(16)
    }

    private val second = 1 shl android.view.MotionEvent.ACTION_POINTER_INDEX_SHIFT

    fun down(d: Float) { send(android.view.MotionEvent.ACTION_DOWN, 1, d); send(android.view.MotionEvent.ACTION_POINTER_DOWN or second, 2, d) }
    fun move(d: Float) = send(android.view.MotionEvent.ACTION_MOVE, 2, d)
    fun up(d: Float) { send(android.view.MotionEvent.ACTION_POINTER_UP or second, 2, d); send(android.view.MotionEvent.ACTION_UP, 1, d) }
}

@RunWith(AndroidJUnit4::class)
class HomeOnDeviceTest {
    @get:Rule val rule = createEmptyComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<ZpicApp>()

    /** Starts home with [change] applied to fresh settings: one page, nothing locked. */
    private fun home(change: (Settings) -> Settings = { it }): ActivityScenario<MainActivity> {
        app.settings.update { change(it.copy(onboarded = true, homePages = 1, lockLayout = false, gestureHints = true)) }
        return ActivityScenario.launch(MainActivity::class.java).also { rule.waitForIdle() }
    }

    @Test fun aPinchInOpensArrangingAndDoneClosesIt() {
        home { it.copy(pinchIn = GestureBinding(Gesture.Arrange)) }.use { scenario ->
            rule.onAllNodesWithText("Done").assertCountEquals(0)
            // Real touches through the system's input, as a finger makes them.
            var cx = 0f; var cy = 0f; var reach = 0f
            scenario.onActivity { a ->
                val v = a.window.decorView; val loc = IntArray(2); v.getLocationOnScreen(loc)
                cx = loc[0] + v.width / 2f; cy = loc[1] + v.height / 2f
                // Sized to the screen: a fixed 300 px put the first finger off a small one, where home never saw it.
                reach = minOf(v.width, v.height) * .35f
            }
            val pinch = TwoFingers(cx, cy)
            pinch.down(reach)
            for (i in 1..13) pinch.move(reach * (1f - i / 15f))
            rule.waitForIdle()
            // While the fingers are still down, its hint says what letting go will do.
            rule.onNodeWithText("Arrange home", useUnmergedTree = true).assertExists()
            pinch.up(reach * 2f / 15f)
            rule.waitForIdle()
            rule.onNodeWithText("Done").assertExists().performClick()
            rule.waitForIdle()
            rule.onAllNodesWithText("Done").assertCountEquals(0)
        }
    }

    @Test fun aSideSwipeShowsItsHintAndDrawnBackRunsNothing() {
        // Quick settings: a label nothing else on home shows, and an action that would visibly leave home if it ran.
        home { it.copy(swipeLeft = GestureBinding(Gesture.QuickSettings)) }.use { scenario ->
            rule.onAllNodesWithText("Quick settings").assertCountEquals(0)
            rule.onRoot().performTouchInput {
                down(Offset(width * .8f, height * .55f))
                repeat(10) { moveBy(Offset(-30f, 0f)) }
            }
            rule.waitForIdle()
            rule.onNodeWithText("Quick settings", useUnmergedTree = true).assertExists()
            // Back past where it started, then let go: nothing runs, and home is still what's showing.
            rule.onRoot().performTouchInput {
                repeat(12) { moveBy(Offset(30f, 0f)) }
                up()
            }
            rule.waitForIdle()
            scenario.onActivity { check(!it.isFinishing) }
            rule.onAllNodesWithText("Done").assertCountEquals(0)
        }
    }

    @Test fun settingsSearchSaysWhatShowsARowOnlyWhileItIsHidden() {
        app.settings.update { it.copy(onboarded = true, island = false) }
        ActivityScenario.launch(SettingsActivity::class.java).use {
            rule.waitForIdle()
            rule.onNode(hasSetTextAction()).performTextInput("vibrate for news")
            rule.waitForIdle()
            rule.onNodeWithText("Dynamic island · shows when the island is on").assertExists()
            app.settings.update { s -> s.copy(island = true) }
            rule.waitForIdle()
            rule.onAllNodesWithText("Dynamic island · shows when the island is on").assertCountEquals(0)
            rule.onNodeWithText("Vibrate for news").assertExists()
        }
    }
}

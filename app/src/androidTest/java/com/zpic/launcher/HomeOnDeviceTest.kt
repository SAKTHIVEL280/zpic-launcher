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
        home { it.copy(pinchIn = GestureBinding(Gesture.Arrange)) }.use {
            rule.onAllNodesWithText("Done").assertCountEquals(0)
            // Step by step, both fingers moving in each event, so what the fingers make can be checked before they lift.
            rule.onRoot().performTouchInput {
                val c = center
                down(0, c - Offset(300f, 300f)); down(1, c + Offset(300f, 300f))
                for (i in 1..13) {
                    val d = 300f - i * 20f
                    updatePointerTo(0, c - Offset(d, d)); updatePointerTo(1, c + Offset(d, d)); move()
                }
            }
            rule.waitForIdle()
            // While the fingers are still down, its hint says what letting go will do.
            rule.onNodeWithText("Arrange home", useUnmergedTree = true).assertExists()
            rule.onRoot().performTouchInput { up(0); up(1) }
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

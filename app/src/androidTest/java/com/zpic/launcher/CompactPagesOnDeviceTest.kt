package com.zpic.launcher

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zpic.launcher.data.DrawerMode
import com.zpic.launcher.data.PagesHeight
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compact app pages on a real device: each moving page (Orbit, Cloud, Globe, Current) opens part way with its handle,
 * the handle raises the pages to the full screen and lowers them again, and the lists still open full screen. Each
 * state is saved as a picture (pulled from /data/local/tmp by CI) so it can be looked at, not only asserted.
 */
@RunWith(AndroidJUnit4::class)
class CompactPagesOnDeviceTest {
    @get:Rule val rule = createEmptyComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<ZpicApp>()
    private val raise = "Raise the app pages to full height"
    private val lower = "Lower the app pages"

    /** Home with the app pages shown as [mode] at [pagesHeight], then a swipe up to open them. */
    private fun openPages(mode: DrawerMode, pagesHeight: PagesHeight = PagesHeight.Auto): ActivityScenario<MainActivity> {
        app.settings.update { it.copy(onboarded = true, homePages = 1, lockLayout = false, drawerMode = mode, pagesHeight = pagesHeight) }
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        rule.waitForIdle()
        // The app pages are built a moment after home first shows.
        Thread.sleep(1800)
        rule.waitForIdle()
        rule.onRoot().performTouchInput { swipeUp(startY = height * .85f, endY = height * .3f, durationMillis = 300) }
        rule.waitForIdle()
        Thread.sleep(700)
        rule.waitForIdle()
        return scenario
    }

    /** The screen as it is, to /data/local/tmp/[name].png, through the shell (which can write where adb pulls from). */
    private fun shot(name: String) {
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val png = java.io.ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
        val (out, input) = ui.executeShellCommandRw("dd of=/data/local/tmp/$name.png")
        java.io.FileOutputStream(input.fileDescriptor).use { it.write(png) }
        input.close()
        java.io.FileInputStream(out.fileDescriptor).use { it.readBytes() }
        out.close()
    }

    @Test fun everyMovingPageOpensCompactWithItsHandle() {
        for (mode in listOf(DrawerMode.Orbit, DrawerMode.Cloud, DrawerMode.Globe, DrawerMode.Current)) {
            openPages(mode).use {
                rule.onNodeWithContentDescription(raise).assertExists()
                shot("compact-${mode.name.lowercase()}")
            }
        }
    }

    @Test fun theHandleRaisesThePagesAndLowersThemAgain() {
        openPages(DrawerMode.Orbit).use {
            rule.onNodeWithContentDescription(raise).performClick()
            rule.waitForIdle()
            rule.onNodeWithContentDescription(lower).assertExists()
            shot("compact-raised")
            rule.onNodeWithContentDescription(lower).performClick()
            rule.waitForIdle()
            rule.onNodeWithContentDescription(raise).assertExists()
        }
    }

    @Test fun listsStillOpenFullScreen() {
        openPages(DrawerMode.Icons).use {
            rule.onAllNodesWithContentDescription(raise).assertCountEquals(0)
            shot("full-icons")
        }
    }

    @Test fun compactCanBeChosenForAListToo() {
        openPages(DrawerMode.Text, PagesHeight.Compact).use {
            rule.onNodeWithContentDescription(raise).assertExists()
            shot("compact-text")
        }
    }
}

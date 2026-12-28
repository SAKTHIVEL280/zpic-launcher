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
import androidx.compose.ui.unit.dp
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
    private fun openPages(mode: DrawerMode, pagesHeight: PagesHeight = PagesHeight.Auto, above: com.zpic.launcher.data.PagesAbove = com.zpic.launcher.data.PagesAbove.Home): ActivityScenario<MainActivity> {
        app.settings.update { it.copy(onboarded = true, homePages = 1, lockLayout = false, drawerMode = mode, pagesHeight = pagesHeight, pagesAbove = above, rail = com.zpic.launcher.data.RailSide.End) }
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

    /** Flicks the list in the compact sheet up until it's at its end. */
    private fun scrollToEnd() {
        repeat(8) {
            rule.onRoot().performTouchInput { swipeUp(startY = height * .82f, endY = height * .52f, durationMillis = 200) }
            rule.waitForIdle()
        }
        Thread.sleep(600)
        rule.waitForIdle()
    }

    /** The fades at the list's top and bottom: none at rest at the top, none at the end, the last rows fully shown. */
    @Test fun aCompactListAtItsTopAndItsEnd() {
        openPages(DrawerMode.Text, PagesHeight.Compact).use {
            shot("compact-text-top")
            scrollToEnd()
            shot("compact-text-end")
        }
    }

    /** The A to Z bubble held on the last letter stays inside the sheet. */
    @Test fun theRailBubbleAtTheLastLetter() {
        openPages(DrawerMode.Text, PagesHeight.Compact).use {
            rule.onRoot().performTouchInput { down(androidx.compose.ui.geometry.Offset(width - 18.dp.toPx(), height - 150.dp.toPx())) }
            Thread.sleep(500)
            rule.waitForIdle()
            shot("compact-rail-end")
            rule.onRoot().performTouchInput { up() }
            rule.waitForIdle()
        }
    }

    /** Smart groups at their end: the scroll bar's thumb at the bottom of its track. */
    @Test fun smartGroupsAtTheirEnd() {
        openPages(DrawerMode.Groups, PagesHeight.Compact).use {
            scrollToEnd()
            shot("compact-groups-end")
        }
    }

    /** Above the pages: Clock puts a large clock in the space above them. */
    @Test fun aClockAboveThePages() {
        openPages(DrawerMode.Orbit, above = com.zpic.launcher.data.PagesAbove.Clock).use {
            shot("compact-clock")
        }
    }
}

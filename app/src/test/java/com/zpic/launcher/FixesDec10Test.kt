package com.zpic.launcher

import com.zpic.launcher.data.IconShape
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.SettingsJson
import com.zpic.launcher.ui.GestureKind
import com.zpic.launcher.ui.SwipeFeedback
import com.zpic.launcher.ui.joinRound
import com.zpic.launcher.ui.settings.searchSettings
import com.zpic.launcher.ui.showsGesture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The island, shelf and gesture changes of 2026-12-10. */
class FixesDec10Test {
    @Test fun aGestureSetToRunQuietlyShowsNothing() {
        val s = Settings(gestureQuiet = setOf(GestureKind.PinchIn.name))
        assertFalse(s.showsGesture(GestureKind.PinchIn))
        assertTrue(s.showsGesture(GestureKind.PinchOut))
        assertTrue(Settings().showsGesture(GestureKind.DoubleTap))
    }

    @Test fun aPinchScalesHomeAndPullsTheShelfOffTheEdge() {
        val f = SwipeFeedback()
        f.track(com.zpic.launcher.data.GestureBinding(com.zpic.launcher.data.Gesture.Arrange), 3, 60f, 100f, null, GestureKind.PinchIn)
        assertTrue(f.pinchScale() < 1f)
        assertEquals(0f, f.pullX(), 0f)
        assertTrue(f.shiftsHome(true))
        assertFalse(f.shiftsHome(false))
        f.track(com.zpic.launcher.data.GestureBinding(com.zpic.launcher.data.Gesture.Search), 3, 60f, 100f, null, GestureKind.PinchOut)
        assertTrue(f.pinchScale() > 1f)
    }

    @Test fun sidewaysSwipesMoveHomeButQuietOnesDont() {
        val f = SwipeFeedback()
        val b = com.zpic.launcher.data.GestureBinding(com.zpic.launcher.data.Gesture.Search)
        f.track(b, -1, -80f, 100f, null, GestureKind.SwipeLeft)
        assertTrue(f.pullX() < 0f)
        assertTrue(f.shiftsHome(true))
        f.track(b, -1, -80f, 100f, null, GestureKind.SwipeLeft, shows = false)
        assertEquals(0f, f.pullX(), 0f)
        assertFalse(f.shiftsHome(true))
        // A swipe down moves home along the edge, which leaves no gap.
        f.track(b, 2, 80f, 100f, null, GestureKind.SwipeDown)
        assertFalse(f.shiftsHome(true))
        // Two fingers up give home a little upward.
        f.track(b, -2, -80f, 100f, null, GestureKind.TwoUp)
        assertTrue(f.pullY() < 0f)
    }

    @Test fun aJoinedShelfKeepsItsShapesCorners() {
        assertEquals(.5f, IconShape.Circle.joinRound, 0f)
        assertTrue(IconShape.Square.joinRound < IconShape.Squircle.joinRound)
        assertEquals(.5f, IconShape.Cookie.joinRound, 0f)
    }

    @Test fun shelfShapeFollowsIconsUntilChosen() {
        assertEquals(null, Settings().shelfShape)
        val saved = SettingsJson.encodeToString(Settings.serializer(), Settings(shelfShape = IconShape.Clover))
        assertEquals(IconShape.Clover, SettingsJson.decodeFromString(Settings.serializer(), saved).shelfShape)
    }

    @Test fun anOldIslandColourSettingIsIgnored() {
        // The island's old card colour switch is gone; a setup saved with it still loads, following the theme.
        val s = SettingsJson.decodeFromString(Settings.serializer(), """{"islandCardTint":true,"gridScaled":true}""")
        assertTrue(s.islandTheme)
    }

    @Test fun theNewSettingsCanBeFound() {
        assertTrue(searchSettings("shelf shape").any { it.title == "Shelf shape" })
        assertTrue(searchSettings("island theme").any { it.title == "Follow Zpic's theme" })
        assertTrue(searchSettings("gesture animation").any { it.title == "Animate each gesture" })
    }
}

/** Two-finger gestures hold to the one whose hint showed (2026-12-10). */
class TwoFingerPathTest {
    private val slop = 100f
    private fun path(vararg bound: GestureKind) = com.zpic.launcher.ui.TwoFingerPath(slop) { if (it in bound) com.zpic.launcher.data.GestureBinding(com.zpic.launcher.data.Gesture.Search) else null }

    @Test fun aSwipeLeftBentDownwardStaysASwipeLeft() {
        val p = path(GestureKind.TwoLeft, GestureKind.TwoDown)
        assertEquals(GestureKind.TwoLeft, p.now(0f, -40f, 0f)?.kind)
        // The fingers turn and go a long way down: still the swipe left, and letting go there runs nothing.
        assertEquals(GestureKind.TwoLeft, p.now(0f, -40f, 300f)?.kind)
        assertEquals(null, p.result(0f, -40f, 300f))
        // Far enough left after all: it runs.
        assertEquals(GestureKind.TwoLeft, p.result(0f, -130f, 300f))
    }

    @Test fun drawnBackItShowsNothingAndRunsNothing() {
        val p = path(GestureKind.TwoRight)
        p.now(0f, 50f, 0f)
        assertEquals(null, p.now(0f, -20f, 0f))
        assertEquals(null, p.result(0f, -200f, 0f))
    }

    @Test fun aPinchStaysAPinch() {
        val p = path(GestureKind.PinchIn, GestureKind.TwoUp)
        assertEquals(GestureKind.PinchIn, p.now(-40f, 0f, 0f)?.kind)
        assertEquals(null, p.result(-40f, 0f, -400f))
        assertEquals(GestureKind.PinchIn, p.result(-120f, 0f, -400f))
    }

    @Test fun aGestureThatDoesNothingIsntHeld() {
        // Two-finger left does nothing here, so a start leftward doesn't stop a two-finger down.
        val p = path(GestureKind.TwoDown)
        assertEquals(null, p.now(0f, -40f, 0f))
        assertEquals(GestureKind.TwoDown, p.result(0f, -40f, 200f))
    }
}

/** Short group keywords match whole words, not the start of any word (2026-12-10). */
class GroupWordsTest {
    @Test fun shortKeywordsDontCatchLongerWords() {
        val none = -1
        assertTrue(com.zpic.launcher.data.classify("com.x.wordle", "Wordle", none) != com.zpic.launcher.data.AppGroup.Work)
        assertTrue(com.zpic.launcher.data.classify("com.x.cab", "Taxi Go", none) != com.zpic.launcher.data.AppGroup.Finance)
        assertTrue(com.zpic.launcher.data.classify("com.x.cm", "Credential Manager", none) != com.zpic.launcher.data.AppGroup.Finance)
        // Still found with a plain ending.
        assertEquals(com.zpic.launcher.data.AppGroup.Shopping, com.zpic.launcher.data.classify("com.x.y", "Shopping List", none))
    }
}

package com.zpic.launcher

import androidx.compose.animation.core.SpringSpec
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.data.MotionLevel
import com.zpic.launcher.data.ZPIC_WIDGETS
import com.zpic.launcher.ui.PickItem
import com.zpic.launcher.ui.WaveSurface
import com.zpic.launcher.ui.WidgetLook
import com.zpic.launcher.ui.ZpicMotion
import com.zpic.launcher.ui.builtInMinimum
import com.zpic.launcher.ui.cityOf
import com.zpic.launcher.ui.currentLook
import com.zpic.launcher.ui.filtered
import com.zpic.launcher.ui.fuseAmount
import com.zpic.launcher.ui.fusedSidesOf
import com.zpic.launcher.ui.shelfPill
import com.zpic.launcher.ui.metaballPoints
import com.zpic.launcher.ui.widgetColors
import com.zpic.launcher.ui.withOpt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetsAndMotionTest {
    private val light = lightColorScheme(primary = Color(0xFF3355AA), secondary = Color(0xFF557711), tertiary = Color(0xFFAA3366))
    private val dark = darkColorScheme(primary = Color(0xFFAABBFF))

    private fun cell(kind: HomeKind, look: String = "") = HomeCell("w", kind, col = 0, row = 0, look = look)

    @Test fun zpicWidgetsHaveNoMinimumSize() {
        // Every one of Zpic's widgets fits a single fine cell, at any grid: none refuses a size.
        for (kind in ZPIC_WIDGETS) for (cols in listOf(6, 10, 16)) {
            assertEquals("$kind on $cols columns", 1 to 1, builtInMinimum(cell(kind), cols, 12))
        }
    }

    @Test fun widgetColoursComeFromTheTheme() {
        val solid = widgetColors(cell(HomeKind.Battery, "Solid"), Color.White, light)
        assertEquals(light.surfaceContainer, solid.surface)
        assertEquals(light.primary, solid.accent)
        val accent = widgetColors(cell(HomeKind.Battery, "Accent"), Color.White, light)
        assertEquals(light.primaryContainer, accent.surface)
        // Another theme, other colours: nothing is fixed.
        assertEquals(dark.primary, widgetColors(cell(HomeKind.Battery, "Solid"), Color.White, dark).accent)
    }

    @Test fun accentPicksTheThemesOtherFamilies() {
        val c = cell(HomeKind.Timer, "Solid").withOpt("accent", "Tertiary")
        assertEquals(light.tertiary, widgetColors(c, Color.White, light).accent)
    }

    @Test fun backgroundStrengthFadesOnlyTheCard() {
        val c = cell(HomeKind.Note, "Solid").withOpt("alpha", "0.5")
        val colors = widgetColors(c, Color.White, light)
        assertEquals(.5f, colors.surface.alpha, .01f)
        assertEquals(1f, colors.content.alpha, .01f)
    }

    @Test fun replacedLooksBecomeTonal() {
        // The fixed indigo look and the drifting gradients are gone; both read as Material You's tonal card.
        assertEquals(WidgetLook.Tonal, cell(HomeKind.Media, "Zpic").currentLook())
        assertEquals(WidgetLook.Tonal, cell(HomeKind.Media, "Liquid").currentLook())
        assertEquals(WidgetLook.Tonal, cell(HomeKind.Agenda).currentLook())
    }

    @Test fun fluidCardsAreTonalNow() {
        // Widgets hold no liquid any more: a card saved as Fluid reads as the plain tonal card.
        assertEquals(WidgetLook.Tonal, cell(HomeKind.Note, "Fluid").currentLook())
        assertEquals(widgetColors(cell(HomeKind.Note, "Tonal"), Color.White, light), widgetColors(cell(HomeKind.Note, "Fluid"), Color.White, light))
    }

    @Test fun theShelfShrinksToHalfASpace() {
        assertEquals(1 to 1, builtInMinimum(HomeCell("s", HomeKind.Shelf, col = 0, row = 0), 10, 20))
    }

    @Test fun waterSettlesAtItsTarget() {
        val w = WaveSurface(n = 16, still = .0004f)
        w.aim { .3f }
        var steps = 0
        while (w.step() && steps < 5000) steps++
        assertTrue("settles", steps < 5000)
        for (i in 0 until w.n) assertEquals(.3f, w.h[i], .02f)
    }

    @Test fun aSplashTravelsAndFades() {
        val w = WaveSurface(n = 31, still = .0004f)
        w.splash(0f, 1f, width = 1.5f)
        repeat(12) { w.step() }
        // Moved along from where it landed, the way a wave does, rather than staying put.
        assertTrue("reached the middle", kotlin.math.abs(w.h[15]) > 1e-4f)
        var steps = 0
        while (w.step() && steps < 20000) steps++
        assertTrue("dies away", steps < 20000)
    }

    @Test fun pickerSearchPutsTheBestMatchFirst() {
        val items = listOf(PickItem("a", "Calculator"), PickItem("b", "Calendar"), PickItem("c", "Google Calendar"), PickItem("d", "Maps"))
        val found = filtered(items, "calen").map { it.key }
        assertEquals(listOf("b", "c"), found)
        assertEquals(items, filtered(items, " "))
        // Extra words find it too, a little below a name match.
        assertEquals(listOf("x"), filtered(listOf(PickItem("x", "Lisbon", also = "Europe Portugal")), "portugal").map { it.key })
    }

    @Test fun citiesAreNamedFromTheirZones() {
        assertEquals("New York", cityOf("America/New_York"))
        assertEquals("Kolkata", cityOf("Asia/Kolkata"))
    }

    @Test fun dropsJoinWhenCloseAndPartWhenFar() {
        assertNotNull(metaballPoints(Offset(0f, 0f), 50f, Offset(70f, 0f), 20f, maxDistance = 120f))
        assertNull(metaballPoints(Offset(0f, 0f), 50f, Offset(200f, 0f), 20f, maxDistance = 120f))
        // One inside the other is already one drop.
        assertNull(metaballPoints(Offset(0f, 0f), 50f, Offset(5f, 0f), 20f, maxDistance = 120f))
    }

    private fun damping(spec: Any) = (spec as SpringSpec<*>).dampingRatio

    @Test fun fullBounceStaysWellBehaved() {
        val m = ZpicMotion(MotionLevel.Expressive, bounce = 1f)
        // At most one clear overshoot: never the long wobble a damping of .38 gave.
        assertTrue(damping(m.spatial<Float>()) >= .5f)
        assertTrue(damping(m.jelly<Float>()) >= .36f)
        // Closing the app pages never overshoots; sizes never do.
        assertEquals(1f, damping(m.sheet<Float>(opening = false)), 0f)
        assertEquals(1f, damping(m.layout<Float>()), 0f)
    }

    @Test fun noBounceMeansNoWobble() {
        val m = ZpicMotion(MotionLevel.Expressive, bounce = 0f)
        assertEquals(1f, damping(m.spatial<Float>()), 0f)
        assertEquals(1f, damping(m.jelly<Float>()), 0f)
    }

    @Test fun speedIsFeltAsTime() {
        val slow = ZpicMotion(MotionLevel.Expressive, speed = 1f).settle<Float>() as SpringSpec<Float>
        val fast = ZpicMotion(MotionLevel.Expressive, speed = 2f).settle<Float>() as SpringSpec<Float>
        // Twice the speed is four times the stiffness, which halves how long it takes.
        assertEquals(4f, fast.stiffness / slow.stiffness, .01f)
    }

    @Test fun reducedMotionTurnsEffectsOff() {
        val m = ZpicMotion(MotionLevel.Reduced, fluid = true, widgets = true)
        assertTrue(!m.fluid && !m.ambient)
        assertEquals(1f, m.pressScale, 0f)
    }

    @Test fun edgesMergeOnlyWhileThePageRests() {
        assertEquals(1f, fuseAmount(0f), 0f)
        assertEquals(0f, fuseAmount(.2f), 0f)
        assertEquals(0f, fuseAmount(-1f), 0f)
        // Both ways, the same: swiping back redoes exactly what swiping away undid.
        assertEquals(fuseAmount(.07f), fuseAmount(-.07f), 0f)
        assertTrue(fuseAmount(.05f) > fuseAmount(.1f))
    }

    @Test fun aForcedShelfLayoutNeverCrashes() {
        // A row forced onto a tall strip, and a column onto a wide one, used to throw while laying out the pill.
        val tall = shelfPill(100f, 300f, 1, horizontal = true, align = 0f, density = 2.75f)
        assertTrue(tall.width > 0f && tall.width <= 100f)
        val wide = shelfPill(300f, 100f, 2, horizontal = false, align = 1f, density = 2.75f)
        assertTrue(wide.height > 0f && wide.height <= 100f)
    }

    @Test fun seeThroughAndPhotoCardsDontMerge() {
        val s = com.zpic.launcher.data.Settings(homeColumns = 10, homeRows = 20)
        fun at(kind: HomeKind, look: String = "", opts: Map<String, String> = emptyMap()) = HomeCell("x", kind, col = 0, row = 0, spanX = 4, spanY = 2, look = look, opts = opts)
        assertTrue(fusedSidesOf(at(HomeKind.Note), s) != 0)
        assertEquals(0, fusedSidesOf(at(HomeKind.Note, "Glass"), s))
        assertEquals(0, fusedSidesOf(at(HomeKind.Note, "Glow"), s))
        assertEquals(0, fusedSidesOf(at(HomeKind.Note, opts = mapOf("alpha" to ".6")), s))
        assertEquals(0, fusedSidesOf(at(HomeKind.Photo), s))
        assertEquals(0, fusedSidesOf(at(HomeKind.Note), s.copy(edgeMelt = false)))
    }
}

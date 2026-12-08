package com.zpic.launcher

import androidx.compose.animation.core.SpringSpec
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.data.MotionLevel
import com.zpic.launcher.data.ZPIC_WIDGETS
import com.zpic.launcher.ui.PickItem
import com.zpic.launcher.ui.WidgetLook
import com.zpic.launcher.ui.ZpicMotion
import com.zpic.launcher.ui.builtInMinimum
import com.zpic.launcher.ui.cityOf
import com.zpic.launcher.ui.currentLook
import com.zpic.launcher.ui.filtered
import com.zpic.launcher.ui.shelfPill
import com.zpic.launcher.ui.widgetColors
import com.zpic.launcher.ui.withOpt
import com.zpic.launcher.ui.baseWidgetLook
import org.junit.Assert.assertEquals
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

    private fun damping(spec: Any) = (spec as SpringSpec<*>).dampingRatio

    @Test fun fullBounceStaysWellBehaved() {
        val m = ZpicMotion(MotionLevel.Expressive, bounce = 1f)
        // At most one clear overshoot: never the long wobble a damping of .38 gave.
        assertTrue(damping(m.spatial<Float>()) >= .5f)
        // Closing the app pages never overshoots; sizes never do.
        assertEquals(1f, damping(m.sheet<Float>(opening = false)), 0f)
        assertEquals(1f, damping(m.layout<Float>()), 0f)
    }

    @Test fun noBounceMeansNoWobble() {
        val m = ZpicMotion(MotionLevel.Expressive, bounce = 0f)
        assertEquals(1f, damping(m.spatial<Float>()), 0f)
    }

    @Test fun speedIsFeltAsTime() {
        val slow = ZpicMotion(MotionLevel.Expressive, speed = 1f).settle<Float>() as SpringSpec<Float>
        val fast = ZpicMotion(MotionLevel.Expressive, speed = 2f).settle<Float>() as SpringSpec<Float>
        // Twice the speed is four times the stiffness, which halves how long it takes.
        assertEquals(4f, fast.stiffness / slow.stiffness, .01f)
    }

    @Test fun reducedMotionTurnsEffectsOff() {
        val m = ZpicMotion(MotionLevel.Reduced, widgets = true)
        assertTrue(!m.ambient)
        assertEquals(1f, m.pressScale, 0f)
    }

    @Test fun aForcedShelfLayoutNeverCrashes() {
        // A row forced onto a tall strip, and a column onto a wide one, used to throw while laying out the pill.
        val tall = shelfPill(100f, 300f, 1, horizontal = true, align = 0f, density = 2.75f)
        assertTrue(tall.width > 0f && tall.width <= 100f)
        val wide = shelfPill(300f, 100f, 2, horizontal = false, align = 1f, density = 2.75f)
        assertTrue(wide.height > 0f && wide.height <= 100f)
    }

    @Test fun settingsFromBeforeLiquidWasRemovedStillLoad() {
        // Beta 3 saved the liquid motion and edge melt switches; both are gone, and their keys must be ignored.
        val old = """{"motionFluid":false,"edgeMelt":true,"animSpeed":1.5}"""
        assertEquals(1.5f, com.zpic.launcher.data.SettingsJson.decodeFromString(com.zpic.launcher.data.Settings.serializer(), old).animSpeed, 0f)
    }
    @Test fun theStyleAndTheAllWidgetsLookSetEveryWidgetWithoutItsOwn() {
        val std = com.zpic.launcher.data.Settings()
        val blur = std.copy(surfaceStyle = com.zpic.launcher.data.SurfaceStyle.Blur)
        assertEquals(WidgetLook.Tonal, std.baseWidgetLook())
        assertEquals(WidgetLook.Glass, blur.baseWidgetLook())
        // Picked for all widgets, it wins over the style; a widget's own look wins over both.
        val solidAll = blur.copy(widgetLook = "Solid")
        assertEquals(WidgetLook.Solid, cell(HomeKind.Note).currentLook(solidAll.baseWidgetLook()))
        assertEquals(WidgetLook.Glow, cell(HomeKind.Note, "Glow").currentLook(WidgetLook.Solid))
        assertEquals(light.surfaceContainer, widgetColors(cell(HomeKind.Note), Color.White, light, base = WidgetLook.Solid).surface)
    }
}

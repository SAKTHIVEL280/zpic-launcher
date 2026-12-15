package com.zpic.launcher

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zpic.launcher.data.AppEntry
import com.zpic.launcher.data.IconColourSource
import com.zpic.launcher.data.IconDesign
import com.zpic.launcher.data.IconFill
import com.zpic.launcher.data.IconOverride
import com.zpic.launcher.data.IconStyle
import com.zpic.launcher.icons.IconColors
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Icon design drawn for real on a device: the phone's own apps rendered with each option, every one of which must
 * change the picture (the logo's size, its shadow, the fill, each app's own colours, the shine and the grain), and
 * none of which may fail to draw.
 */
@RunWith(AndroidJUnit4::class)
class IconDesignOnDeviceTest {
    private val app get() = ApplicationProvider.getApplicationContext<ZpicApp>()
    private val colors = IconColors(0xFFE3E8FF.toInt(), 0xFF1B2A6B.toInt(), 0xFFF2F2F2.toInt(), 0xFF3949AB.toInt(), 0xFF3949AB.toInt(), 0xFFFFE0B2.toInt(), 0xFFE65100.toInt(), 0xFFFF9800.toInt())

    private fun apps(): List<AppEntry> {
        app.apps.refresh()
        val until = System.currentTimeMillis() + 15_000
        while (app.apps.apps.value.isEmpty() && System.currentTimeMillis() < until) Thread.sleep(100)
        return app.apps.apps.value.take(8).also { assertTrue("the emulator has apps to draw", it.isNotEmpty()) }
    }

    private fun pixels(a: AppEntry, style: IconStyle, d: IconDesign): IntArray = runBlocking {
        val b = app.icons.load(a, a.systemLabel, style, null, 96, colors, IconOverride.Auto, true, d).asAndroidBitmap()
        IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
    }

    /** Whether [d] changes at least one app's icon under [style] (and, with [all], every app's). */
    private fun changes(style: IconStyle, d: IconDesign, all: Boolean = false): Boolean {
        val list = apps()
        val changed = list.count { !pixels(it, style, IconDesign()).contentEquals(pixels(it, style, d)) }
        return if (all) changed == list.size else changed > 0
    }

    @Test fun everyOptionChangesTheIcons() {
        assertTrue("logo size", changes(IconStyle.Tonal, IconDesign(logoScale = 1.25f)))
        assertTrue("logo shadow", changes(IconStyle.Tonal, IconDesign(shadow = true)))
        assertTrue("gradient", changes(IconStyle.Tonal, IconDesign(fill = IconFill.Gradient)))
        assertTrue("swirl", changes(IconStyle.Surface, IconDesign(fill = IconFill.Swirl)))
        assertTrue("each app's own colours", changes(IconStyle.Tonal, IconDesign(colours = IconColourSource.App)))
        // Over every plated icon, the full-colour ones included.
        assertTrue("shine", changes(IconStyle.System, IconDesign(shine = true), all = true))
        assertTrue("grain", changes(IconStyle.Tonal, IconDesign(grain = true), all = true))
    }

    @Test fun everyStyleDrawsWithEveryEffectAtOnce() {
        val everything = IconDesign(logoScale = .8f, colours = IconColourSource.App, fill = IconFill.Swirl, shine = true, shadow = true, grain = true)
        val list = apps()
        IconStyle.entries.forEach { style ->
            list.forEach { a -> assertTrue("$style draws ${a.systemLabel}", pixels(a, style, everything).any { it ushr 24 != 0 }) }
        }
    }
}

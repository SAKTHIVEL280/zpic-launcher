package com.zpic.launcher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zpic.launcher.data.IconOverride
import com.zpic.launcher.data.IconStyle
import com.zpic.launcher.icons.IconColors
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A before-and-after sheet of how logos are drawn: every app on the device, as its own icon, then its logo the way
 * Zpic drew it before the tonal key and the way it draws it now, on a light plate and as a glyph on dark. Saved where
 * CI picks it up and publishes it, so the drawing can be judged by eye, not only by tests.
 */
@RunWith(AndroidJUnit4::class)
class IconSheetOnDeviceTest {
    private val app get() = ApplicationProvider.getApplicationContext<ZpicApp>()
    private val light = IconColors(0xFFDCE2FF.toInt(), 0xFF1B2A6B.toInt(), 0xFFF2F2F2.toInt(), 0xFF3949AB.toInt(), 0xFFFFFFFF.toInt())

    @Test fun drawTheBeforeAndAfterSheet() {
        app.apps.refresh()
        val until = System.currentTimeMillis() + 15_000
        while (app.apps.apps.value.isEmpty() && System.currentTimeMillis() < until) Thread.sleep(100)
        val apps = app.apps.apps.value.sortedBy { it.systemLabel.lowercase() }.take(48)
        assertTrue(apps.isNotEmpty())

        val cell = 120; val icon = 96; val labelW = 300; val head = 56
        val columns = listOf("Its own icon", "Before", "After", "After, glyph")
        val sheet = Bitmap.createBitmap(labelW + cell * columns.size, head + cell * apps.size, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        c.drawColor(Color.WHITE)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 24f }
        columns.forEachIndexed { i, t -> c.drawText(t, labelW + i * cell + 6f, 36f, text) }

        fun draw(b: Bitmap, col: Int, row: Int, dark: Boolean) {
            val x = labelW + col * cell + (cell - icon) / 2f; val y = head + row * cell + (cell - icon) / 2f
            val box = RectF(x, y, x + icon, y + icon)
            if (dark) c.drawRoundRect(box, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF202124.toInt() })
            c.save()
            c.clipPath(Path().apply { addRoundRect(box, 28f, 28f, Path.Direction.CW) })
            c.drawBitmap(b, null, box, Paint(Paint.FILTER_BITMAP_FLAG))
            c.restore()
        }
        fun load(a: com.zpic.launcher.data.AppEntry, style: IconStyle) = runBlocking {
            app.icons.load(a, a.systemLabel, style, null, icon, light, IconOverride.Auto, true).asAndroidBitmap()
        }

        apps.forEachIndexed { row, a ->
            c.drawText(a.systemLabel.take(22), 12f, head + row * cell + cell / 2f + 8f, text)
            draw(load(a, IconStyle.System), 0, row, dark = false)
            app.icons.legacyGlyphs = true
            draw(load(a, IconStyle.Tonal), 1, row, dark = false)
            app.icons.legacyGlyphs = false
            draw(load(a, IconStyle.Tonal), 2, row, dark = false)
            draw(load(a, IconStyle.Ghost), 3, row, dark = true)
        }

        // Out through the shell, which can write where adb pulls from, and survives the app being uninstalled.
        val png = java.io.ByteArrayOutputStream().also { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
        val (out, input) = ui.executeShellCommandRw("dd of=/data/local/tmp/icon-sheet.png")
        java.io.FileOutputStream(input.fileDescriptor).use { it.write(png) }
        input.close()
        java.io.FileInputStream(out.fileDescriptor).use { it.readBytes() }
        out.close()
    }
}

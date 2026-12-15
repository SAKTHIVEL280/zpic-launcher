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

        // Hard cases the emulator's own apps don't have (theirs mostly ship a one-colour icon of their own), built as
        // apps ship them: a background layer and a foreground layer.
        val made = madeIcons()
        val rows = apps.size + made.size
        val tall = Bitmap.createBitmap(sheet.width, head + cell * rows, Bitmap.Config.ARGB_8888)
        Canvas(tall).drawBitmap(sheet, 0f, 0f, null)
        c.setBitmap(tall)
        made.forEachIndexed { k, (name, d) ->
            val row = apps.size + k
            c.drawText(name, 12f, head + row * cell + cell / 2f + 8f, text)
            draw(Bitmap.createBitmap(icon, icon, Bitmap.Config.ARGB_8888).also { b ->
                if (d is android.graphics.drawable.AdaptiveIconDrawable) { val o = icon / 4; d.background?.setBounds(-o, -o, icon + o, icon + o); d.background?.draw(Canvas(b)); d.foreground?.setBounds(-o, -o, icon + o, icon + o); d.foreground?.draw(Canvas(b)) }
                else { d.setBounds(0, 0, icon, icon); d.draw(Canvas(b)) }
            }, 0, row, dark = false)
            fun plate(glyph: Bitmap?, bg: Int) = Bitmap.createBitmap(icon, icon, Bitmap.Config.ARGB_8888).also { b -> Canvas(b).apply { drawColor(bg); glyph?.let { drawBitmap(it, 0f, 0f, null) } } }
            app.icons.legacyGlyphs = true
            draw(plate(app.icons.glyphFor(d, icon, light.tonalFg), light.tonalBg), 1, row, dark = false)
            app.icons.legacyGlyphs = false
            draw(plate(app.icons.glyphFor(d, icon, light.tonalFg), light.tonalBg), 2, row, dark = false)
            draw(plate(app.icons.glyphFor(d, icon, Color.WHITE), 0xFF202124.toInt()), 3, row, dark = true)
        }
        val finished = tall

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
        val png = java.io.ByteArrayOutputStream().also { finished.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
        val (out, input) = ui.executeShellCommandRw("dd of=/data/local/tmp/icon-sheet.png")
        java.io.FileOutputStream(input.fileDescriptor).use { it.write(png) }
        input.close()
        java.io.FileInputStream(out.fileDescriptor).use { it.readBytes() }
        out.close()
    }

    /** Icons built as apps ship them, for the cases that went wrong: each a name and its drawable. */
    private fun madeIcons(): List<Pair<String, android.graphics.drawable.Drawable>> {
        val res = app.resources
        val n = 432 // a 108-unit layer at 4 px a unit; the logo keeps to the middle 66 units
        fun layer(draw: Canvas.(Paint) -> Unit) = android.graphics.drawable.BitmapDrawable(res, Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888).also { Canvas(it).draw(Paint(Paint.ANTI_ALIAS_FLAG)) })
        fun adaptive(bg: android.graphics.drawable.Drawable, fg: android.graphics.drawable.Drawable) = android.graphics.drawable.AdaptiveIconDrawable(bg, fg)
        fun solid(c: Int) = android.graphics.drawable.ColorDrawable(c)
        val mid = n / 2f
        return listOf(
            "Gradient, outline" to adaptive(
                android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.BL_TR, intArrayOf(0xFFF9A825.toInt(), 0xFFE91E63.toInt(), 0xFF7B1FA2.toInt())),
                layer { p -> p.color = Color.WHITE; p.style = Paint.Style.STROKE; p.strokeWidth = 18f; drawRoundRect(RectF(mid - 92, mid - 92, mid + 92, mid + 92), 50f, 50f, p); drawCircle(mid, mid, 42f, p); p.style = Paint.Style.FILL; drawCircle(mid + 56, mid - 56, 12f, p) },
            ),
            "Disc, logo inside" to adaptive(solid(0xFF1565C0.toInt()), layer { p -> p.color = Color.WHITE; drawCircle(mid, mid, 110f, p); p.color = 0xFFE53935.toInt(); drawPath(Path().apply { moveTo(mid - 34, mid - 50); lineTo(mid + 54, mid); lineTo(mid - 34, mid + 50); close() }, p) }),
            "Many colours" to adaptive(solid(Color.WHITE), layer { p ->
                listOf(0xFFEA4335, 0xFFFBBC05, 0xFF34A853, 0xFF4285F4).forEachIndexed { i, col -> p.color = col.toInt(); drawArc(RectF(mid - 100, mid - 100, mid + 100, mid + 100), i * 90f, 90f, true, p) }
                p.color = Color.WHITE; drawCircle(mid, mid, 40f, p)
            }),
            "Red on green" to adaptive(solid(0xFF5E9E2E.toInt()), layer { p -> p.color = 0xFFD2603C.toInt(); drawRect(mid - 24, mid - 90, mid + 24, mid + 90, p); drawRect(mid - 90, mid - 24, mid + 90, mid + 24, p) }),
            "Wordmark" to adaptive(solid(0xFF0D1B3E.toInt()), layer { p -> p.color = Color.WHITE; p.textSize = 92f; p.typeface = android.graphics.Typeface.DEFAULT_BOLD; p.textAlign = Paint.Align.CENTER; drawText("zpic", mid, mid + 32, p) }),
            "Ring with dot" to adaptive(solid(0xFF00897B.toInt()), layer { p -> p.color = Color.WHITE; p.style = Paint.Style.STROKE; p.strokeWidth = 26f; drawCircle(mid, mid, 80f, p); p.style = Paint.Style.FILL; drawCircle(mid, mid, 24f, p) }),
            "Flat, own plate" to android.graphics.drawable.BitmapDrawable(res, Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888).also { b ->
                Canvas(b).apply { val p = Paint(Paint.ANTI_ALIAS_FLAG); p.color = Color.WHITE; drawRoundRect(RectF(8f, 8f, 184f, 184f), 44f, 44f, p); p.color = 0xFF1E88E5.toInt(); p.textSize = 120f; p.typeface = android.graphics.Typeface.DEFAULT_BOLD; p.textAlign = Paint.Align.CENTER; drawText("M", 96f, 138f, p) }
            }),
        )
    }
}

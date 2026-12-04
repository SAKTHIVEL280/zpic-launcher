package com.zpic.launcher

import com.zpic.launcher.icons.Glyph
import org.junit.Assert.assertEquals
import org.junit.Test
import java.awt.BasicStroke
import java.awt.Color
import java.awt.GradientPaint
import java.awt.Graphics2D
import java.awt.LinearGradientPaint
import java.awt.RadialGradientPaint
import java.awt.RenderingHints
import java.awt.geom.Arc2D
import java.awt.geom.Ellipse2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.util.Random

/**
 * Real-looking icons, anti-aliased as Android renders them: logos must stay logos, game art and photos are pictures.
 * Hard-edged test images missed that smoothing made a logo's outline look like an edge between many colours.
 */
/** Real-looking, anti-aliased icons: which are pictures? Logos must not be; game art and photos must. */
class PictureIconSmoothTest {
    private fun icon(s: Int, draw: Graphics2D.(Float) -> Unit): IntArray {
        // Drawn big and scaled down smoothly, as Android renders an icon to a bitmap.
        val big = s * 3
        val im = BufferedImage(big, big, BufferedImage.TYPE_INT_ARGB)
        val g = im.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.draw(big.toFloat())
        g.dispose()
        val small = BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB)
        val g2 = small.createGraphics()
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g2.drawImage(im.getScaledInstance(s, s, java.awt.Image.SCALE_AREA_AVERAGING), 0, 0, null)
        g2.dispose()
        val px = IntArray(s * s); small.getRGB(0, 0, s, s, px, 0, s)
        return px
    }
    private var current = ""

    private val makers: Map<String, Pair<Boolean, Graphics2D.(Float) -> Unit>> = linkedMapOf(
        "instagram" to (false to { n ->
            paint = LinearGradientPaint(0f, n, n, 0f, floatArrayOf(0f, .3f, .6f, 1f), arrayOf(Color(0xFED373), Color(0xF15245), Color(0xD92E7F), Color(0x515BD4)))
            fillRect(0, 0, n.toInt(), n.toInt())
            color = Color.WHITE; stroke = BasicStroke(n * .065f)
            draw(RoundRectangle2D.Float(n * .24f, n * .24f, n * .52f, n * .52f, n * .16f, n * .16f))
            draw(Ellipse2D.Float(n * .37f, n * .37f, n * .26f, n * .26f))
            fill(Ellipse2D.Float(n * .62f, n * .31f, n * .06f, n * .06f))
        }),
        "whatsapp" to (false to { n ->
            color = Color(0x25D366); fillRect(0, 0, n.toInt(), n.toInt())
            color = Color.WHITE; stroke = BasicStroke(n * .045f)
            draw(Ellipse2D.Float(n * .27f, n * .27f, n * .46f, n * .46f))
            fill(java.awt.Polygon(intArrayOf((n * .26f).toInt(), (n * .3f).toInt(), (n * .38f).toInt()), intArrayOf((n * .76f).toInt(), (n * .64f).toInt(), (n * .7f).toInt()), 3))
            fill(RoundRectangle2D.Float(n * .4f, n * .4f, n * .2f, n * .2f, n * .1f, n * .1f))
        }),
        "chrome" to (false to { n ->
            color = Color.WHITE; fillRect(0, 0, n.toInt(), n.toInt())
            val c = arrayOf(Color(0xDB4437), Color(0xF4B400), Color(0x0F9D58))
            for (i in 0 until 3) { color = c[i]; fill(Arc2D.Float(n * .2f, n * .2f, n * .6f, n * .6f, 90f + i * 120f, 120f, Arc2D.PIE)) }
            color = Color.WHITE; fill(Ellipse2D.Float(n * .36f, n * .36f, n * .28f, n * .28f))
            color = Color(0x4285F4); fill(Ellipse2D.Float(n * .39f, n * .39f, n * .22f, n * .22f))
        }),
        "messenger" to (false to { n ->
            paint = GradientPaint(0f, n, Color(0x0099FF), n, 0f, Color(0xFF5280)); fillRect(0, 0, n.toInt(), n.toInt())
            color = Color.WHITE; fill(Ellipse2D.Float(n * .25f, n * .27f, n * .5f, n * .44f))
            paint = GradientPaint(0f, n, Color(0x0099FF), n, 0f, Color(0xFF5280))
            fill(java.awt.Polygon(intArrayOf((n * .34f).toInt(), (n * .46f).toInt(), (n * .54f).toInt(), (n * .66f).toInt(), (n * .54f).toInt(), (n * .46f).toInt()), intArrayOf((n * .56f).toInt(), (n * .44f).toInt(), (n * .52f).toInt(), (n * .42f).toInt(), (n * .54f).toInt(), (n * .48f).toInt()), 6))
        }),
        "bank_wordmark" to (false to { n ->
            color = Color(0x004C8F); fillRect(0, 0, n.toInt(), n.toInt())
            // A wordmark drawn as letter-shaped bars, so the test needs no fonts on the machine running it.
            color = Color.WHITE
            for (k in 0 until 4) { fillRect((n * (.2f + k * .155f)).toInt(), (n * .42f).toInt(), (n * .03f).toInt(), (n * .17f).toInt()); fillRect((n * (.2f + k * .155f)).toInt(), (n * .49f).toInt(), (n * .1f).toInt(), (n * .03f).toInt()); fillRect((n * (.27f + k * .155f)).toInt(), (n * .42f).toInt(), (n * .03f).toInt(), (n * .17f).toInt()) }
            color = Color(0xED232A); fillRect((n * .2f).toInt(), (n * .64f).toInt(), (n * .6f).toInt(), (n * .04f).toInt())
        }),
        "pinwheel" to (false to { n ->
            color = Color.WHITE; fillRect(0, 0, n.toInt(), n.toInt())
            val c = arrayOf(Color(0xEA4335), Color(0xFBBC04), Color(0x34A853), Color(0x4285F4))
            for (i in 0 until 4) { color = c[i]; fill(Arc2D.Float(n * .25f, n * .25f, n * .5f, n * .5f, i * 90f, 90f, Arc2D.PIE)) }
        }),
        "game_cartoon" to (true to { n ->
            paint = GradientPaint(0f, 0f, Color(0x3FA9F5), 0f, n, Color(0xF7931E)); fillRect(0, 0, n.toInt(), n.toInt())
            val rnd = Random(5)
            for (k in 0 until 26) {
                val x = rnd.nextFloat() * n * .8f; val y = rnd.nextFloat() * n * .8f; val w = n * (.08f + rnd.nextFloat() * .25f)
                paint = RadialGradientPaint(x + w * .4f, y + w * .3f, w, floatArrayOf(0f, 1f), arrayOf(Color(rnd.nextInt(0xFFFFFF)).brighter(), Color(rnd.nextInt(0xFFFFFF)).darker()))
                fill(Ellipse2D.Float(x, y, w, w * (.7f + rnd.nextFloat() * .6f)))
                color = Color(0x1A1A1A); stroke = BasicStroke(n * .012f); draw(Ellipse2D.Float(x, y, w, w * .9f))
            }
            color = Color.WHITE; for (k in 0 until 4) fill(RoundRectangle2D.Float(n * (.3f + k * .1f), n * .8f, n * .07f, n * .1f, n * .02f, n * .02f))
        }),
        "game_realistic" to (true to { n ->
            val rnd = Random(9)
            val w = n.toInt()
            for (y in 0 until w step 3) for (x in 0 until w step 3) {
                val t = (x + y).toFloat() / (2 * n)
                val noise = rnd.nextInt(60) - 30
                color = Color((200 - t * 160 + noise).toInt().coerceIn(0, 255), (90 + noise + 40 * kotlin.math.sin(x * .05)).toInt().coerceIn(0, 255), (40 + t * 120 + noise).toInt().coerceIn(0, 255))
                fillRect(x, y, 3, 3)
            }
            paint = RadialGradientPaint(n * .55f, n * .4f, n * .3f, floatArrayOf(0f, .7f, 1f), arrayOf(Color(0xFFE0B0), Color(0xC0703A), Color(0x402010)))
            fill(Ellipse2D.Float(n * .3f, n * .15f, n * .5f, n * .6f))
            color = Color(0x101010); fill(Ellipse2D.Float(n * .42f, n * .35f, n * .06f, n * .04f)); fill(Ellipse2D.Float(n * .6f, n * .35f, n * .06f, n * .04f))
        }),
        "photo" to (true to { n ->
            val rnd = Random(2)
            paint = GradientPaint(0f, 0f, Color(0x87CEEB), 0f, n * .6f, Color(0xFFFFFF)); fillRect(0, 0, n.toInt(), n.toInt())
            for (k in 0 until 60) {
                color = Color(30 + rnd.nextInt(60), 90 + rnd.nextInt(80), 30 + rnd.nextInt(40))
                fill(Ellipse2D.Float(rnd.nextFloat() * n, n * (.5f + rnd.nextFloat() * .5f), n * .12f, n * .2f))
            }
            for (k in 0 until 40) {
                color = Color(120 + rnd.nextInt(80), 80 + rnd.nextInt(60), 40 + rnd.nextInt(40))
                fillRect((rnd.nextFloat() * n).toInt(), (n * (.75f + rnd.nextFloat() * .25f)).toInt(), (n * .05f).toInt(), (n * .03f).toInt())
            }
            color = Color(0xFFF2A0); fill(Ellipse2D.Float(n * .65f, n * .1f, n * .15f, n * .15f))
        }),
    )

    @Test fun pictures() {
        val wrong = ArrayList<String>()
        for ((name, spec) in makers) for (s in listOf(99, 132, 154, 196, 224)) {
            current = name
            val px = icon(s, spec.second)
            val got = Glyph.isPicture(px, s)
            if (got != spec.first) wrong += "$name@$s"
        }
        assertEquals("misclassified", emptyList<String>(), wrong)
    }
}

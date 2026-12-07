package com.zpic.launcher.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Zpic's widgets used to carry a fixed look of their own (indigo, lavender and amber) whatever the launcher's theme.
 * They now take every colour from the theme (see WidgetKit), so only the scalloped shape from the mark is left here.
 */

/**
 * The scalloped outline from the mark, [lobes] soft bumps around a circle, starting at the top so progress drawn
 * along it begins at twelve o'clock. [inset] keeps a stroke drawn on it inside [size].
 */
fun cookiePath(size: Size, lobes: Int = 9, depth: Float = .07f, inset: Float = 0f): Path {
    val cx = size.width / 2f; val cy = size.height / 2f
    val r = minOf(cx, cy) - inset
    val steps = lobes * 24
    return Path().apply {
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val a = -PI / 2 + t * 2 * PI
            val rr = r * (1f - depth + depth * cos(lobes * t * 2 * PI).toFloat())
            val x = cx + (rr * cos(a)).toFloat(); val y = cy + (rr * sin(a)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

/** The cookie as a shape. */
class CookieShape(private val lobes: Int = 9, private val depth: Float = .07f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Generic(cookiePath(size, lobes, depth))
}

package com.zpic.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Zpic's own look, taken from its mark: four shapes on a grid (a circle, two rounded squares and a scalloped
 * "cookie") in lavender, periwinkle and amber, on deep indigo. Zpic's widgets are built from these, so they look like
 * Zpic and nothing else.
 */
object ZpicPalette {
    val Indigo = Color(0xFF2A2F6B)
    val Deep = Color(0xFF12132B)
    val Lavender = Color(0xFFE8EBFF)
    val Periwinkle = Color(0xFF9DA8FF)
    val Amber = Color(0xFFFFC24D)
    /** For a low battery: warm, and still in the family. */
    val Coral = Color(0xFFFF7A6B)
}

/**
 * The card: rounder at the top left and bottom right than at the other two corners, the slant of a Z, so the card
 * itself is recognisable.
 */
val ZpicCardShape = RoundedCornerShape(topStart = 34.dp, topEnd = 12.dp, bottomEnd = 34.dp, bottomStart = 12.dp)

/** The mark's rounded square, for buttons. */
val ZpicSquircle = RoundedCornerShape(32)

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

/** The cookie as a shape, to clip album art and mark today. */
class CookieShape(private val lobes: Int = 9, private val depth: Float = .07f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Generic(cookiePath(size, lobes, depth))
}

/** The mark itself, small: Zpic's signature on a widget. */
@Composable
fun ZpicMark(modifier: Modifier = Modifier, size: Dp = 14.dp) {
    Canvas(modifier.size(size)) {
        val g = this.size.width * .1f
        val cell = (this.size.width - g) / 2f
        val r = CornerRadius(cell * .32f)
        drawCircle(ZpicPalette.Lavender, cell / 2f, Offset(cell / 2f, cell / 2f))
        drawRoundRect(ZpicPalette.Periwinkle, Offset(cell + g, 0f), Size(cell, cell), r)
        drawRoundRect(ZpicPalette.Periwinkle, Offset(0f, cell + g), Size(cell, cell), r)
        translate(cell + g, cell + g) { drawPath(cookiePath(Size(cell, cell), lobes = 8, depth = .1f), ZpicPalette.Amber) }
    }
}

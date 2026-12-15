package com.zpic.launcher.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.unit.dp
import com.zpic.launcher.data.HomeCell
import kotlinx.coroutines.delay

/*
 * The joined shelf (see CONTEXT.md): the notification shelf against home's left or right side, slid out to the
 * screen's edge with its end spread flat on the glass. Everything about it lives here: which sides a shelf joins
 * ([shelfJoinSides]), when shelves join and melt back ([shelfWantsJoin], [rememberShelfMelt]), and how a joined shelf
 * looks at each step of the melt ([shelfSlide], [shelfShift], [joinedShelf]). Home only says whether it's at rest
 * (LocalHomeShifted) and where its edge is (LocalShelfReach); the shelf only asks how joined it is (LocalShelfMelt).
 */

/** How far an item's edge is from the screen's side, so the shelf can reach it: the page's margin and the item's own. */
internal val LocalShelfReach = staticCompositionLocalOf { 20.dp }

/**
 * How far home's shelves are joined to the screen's side, 0 to 1: 1 while the page is at rest, falling to 0 as soon as
 * it moves (and while arranging), so a join melts back into its shelf before the page slides. Read when drawing only.
 */
internal val LocalShelfMelt = staticCompositionLocalOf<() -> Float> { { 0f } }

/**
 * Whether something is moving home as a whole right now (a swipe pulling it, the app pages coming over it, its settle on
 * return): read in a derived state, so joined shelves melt back into plain pills the same way a page turn makes them,
 * rather than being pulled away from the screen's edge with a gap.
 */
internal val LocalHomeShifted = staticCompositionLocalOf<() -> Boolean> { { false } }

/** How long shelves wait, once home settles, before joining: a swipe's end or a page's last pixel flickers the state. */
internal const val SHELF_JOIN_WAIT_MS = 90L

/** Shelves join the screen's side only while the page is at rest, nothing moves home and home isn't being arranged. */
internal fun shelfWantsJoin(pageAtRest: Boolean, homeShifted: Boolean, arranging: Boolean): Boolean = pageAtRest && !homeShifted && !arranging

/** Which sides of the screen a shelf joins. */
internal data class ShelfSides(val left: Boolean, val right: Boolean) {
    val any get() = left || right
    /** A shelf the full width joins both sides, stretching rather than sliding. */
    val both get() = left && right
}

/**
 * Which sides a shelf in [cell], its pill at [pill] (px within the item, [width] px wide), joins: a side it's against, with
 * the pill reaching that end of the item. None when joining is off ([on]) or while [arranging], where the shelf shows as it
 * sits on the grid.
 */
internal fun shelfJoinSides(on: Boolean, arranging: Boolean, cell: HomeCell, columns: Int, pill: Rect, width: Float): ShelfSides {
    if (!on || arranging) return ShelfSides(left = false, right = false)
    return ShelfSides(left = cell.col == 0 && pill.left < 1f, right = cell.col + cell.spanX >= columns && pill.right > width - 1f)
}

/** Quintic ease with no speed at either end, so a phase starts and stops without a kink. */
private fun smoother(x: Float): Float { val k = x.coerceIn(0f, 1f); return k * k * k * (k * (k * 6f - 15f) + 10f) }

/** How far a joined shelf has slid toward the screen's side at melt [t]: all the way by the time it's .6 joined. */
internal fun shelfSlide(reach: Float, t: Float): Float = reach * smoother(t / .6f)

/** How far a joined shelf's icons move sideways at melt [t], px: with the pill toward its side, not at all joined both ways. */
internal fun shelfShift(sides: ShelfSides, reach: Float, t: Float): Float =
    if (sides.both || !sides.any) 0f else shelfSlide(reach, t) * if (sides.left) -1f else 1f

/**
 * A shelf ([w] by [h] px where the grid puts it) joined to the screen's side [reach] px away, at melt [t] (0 to 1).
 * First the pill slides out until it touches the glass; then its end (or, upright, its side) spreads flat on the glass,
 * the corners there curving outward along the edge like a tab grown out of it. At 0 it's the plain pill; the free end
 * always stays round. Joined both ways (a shelf the full width), it stretches to both sides instead of sliding. [round]:
 * how round its corners are, as a share of its thickness (a half for a pill).
 */
internal fun joinedShelf(w: Float, h: Float, horizontal: Boolean, left: Boolean, right: Boolean, reach: Float, t: Float, round: Float = .5f): Path {
    val both = left && right
    val slide = shelfSlide(reach, t)
    val dx = if (both) 0f else if (left) -slide else slide
    val x0 = dx - if (both) slide else 0f
    val x1 = w + dx + if (both) slide else 0f
    val thick = if (horizontal) h else w
    // Its corners as round as its shape's: a pill's half its thickness, a squircle's or square's less.
    val r = thick * round.coerceIn(.08f, .5f)
    val body = Path().apply { addRoundRect(RoundRect(x0, 0f, x1, h, CornerRadius(r))) }
    // Starts before the slide has finished, so one motion runs into the next rather than stopping between them.
    val u = smoother((t - .4f) / .6f)
    if (u <= .001f || (!left && !right)) return body
    // The part on the glass: from the edge in to the middle of the round end, spreading from the middle as it joins.
    val half = (if (horizontal) r else h / 2f) * u
    val top = h / 2f - half; val bottom = h / 2f + half
    val f = (r * .85f * u).coerceAtLeast(.5f)
    val join = Path()
    fun arc(cx: Float, cy: Float, rad: Float, start: Float, sweep: Float) =
        join.arcTo(Rect(cx - rad, cy - rad, cx + rad, cy + rad), start, sweep, false)
    if (left) {
        val e = x0; val c = x0 + r
        join.moveTo(e, top - f); arc(e + f, top - f, f, 180f, -90f)
        join.lineTo(c, top); join.lineTo(c, bottom); join.lineTo(e + f, bottom)
        arc(e + f, bottom + f, f, 270f, -90f); join.close()
    }
    if (right) {
        val e = x1; val c = x1 - r
        join.moveTo(e, top - f); arc(e - f, top - f, f, 0f, 90f)
        join.lineTo(c, top); join.lineTo(c, bottom); join.lineTo(e - f, bottom)
        arc(e - f, bottom + f, f, 270f, 90f); join.close()
    }
    return Path.combine(PathOperation.Union, body, join)
}

/**
 * How joined home's shelves are now, 0 to 1, for LocalShelfMelt: joining [SHELF_JOIN_WAIT_MS] after home comes to rest
 * ([pageAtRest], and nothing shifting home, read from LocalHomeShifted) and not while [arranging]; melting back at once.
 * Both are springs, which carry their speed when interrupted, so turning round mid-way never jerks.
 */
@Composable
internal fun rememberShelfMelt(shifted: () -> Boolean, arranging: Boolean, pageAtRest: () -> Boolean): () -> Float {
    val settled by remember(shifted) { derivedStateOf { shelfWantsJoin(pageAtRest(), shifted(), arranging = false) } }
    val wants = settled && !arranging
    var join by remember { mutableStateOf(false) }
    LaunchedEffect(wants) {
        if (wants) delay(SHELF_JOIN_WAIT_MS)
        join = wants
    }
    val melt = animateFloatAsState(
        if (join) 1f else 0f,
        spring(Spring.DampingRatioNoBouncy, if (join) 170f else 900f),
        label = "melt",
    )
    return remember { { melt.value } }
}

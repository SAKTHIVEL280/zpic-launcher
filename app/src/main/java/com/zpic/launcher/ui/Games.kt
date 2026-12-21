package com.zpic.launcher.ui

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Anchor
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.zpic.launcher.data.EMPTY_BOARD
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.Pairs
import com.zpic.launcher.data.boardFull
import com.zpic.launcher.data.gameOver
import com.zpic.launcher.data.playAt
import com.zpic.launcher.data.winner
import com.zpic.launcher.data.winningLine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

/** Which game the Games widget plays. */
enum class GameStyle(val label: String) { Noughts("Noughts and crosses"), Pairs("Pairs"), Dice("Dice") }

fun HomeCell.gameStyle() = GameStyle.entries.firstOrNull { it.name == style } ?: GameStyle.Noughts

/** How well the phone plays noughts and crosses: Easy loses now and then, Hard never does. */
enum class GameSkill(val label: String, val value: Float) { Easy("Easy", .55f), Fair("Fair", .8f), Hard("Hard", 1f) }

fun HomeCell.gameSkill() = GameSkill.entries.firstOrNull { it.name == opts["skill"] } ?: GameSkill.Fair

/** How many dice are rolled at once. */
fun HomeCell.diceCount() = opts["dice"]?.toIntOrNull()?.coerceIn(1, 3) ?: 2

/**
 * A small game on home, for a change of pace: noughts and crosses against the phone, a pairs memory game, or dice.
 * Each keeps its game in the widget, so it's still there after an app.
 */
@Composable
fun GamesWidget(cell: HomeCell, ink: Color) {
    val colors = rememberWidgetColors(cell, ink)
    WidgetFrame(cell, colors, padding = .07f) { ws ->
        when (cell.gameStyle()) {
            GameStyle.Noughts -> Noughts(cell, colors, ws)
            GameStyle.Pairs -> PairsGame(cell, colors, ws)
            GameStyle.Dice -> Dice(cell, colors, ws)
        }
    }
}

/** A line of status under a board, when there's room for it. */
@Composable
private fun Status(text: String, colors: WidgetColors, ws: WidgetSize) {
    Text(text, color = colors.muted, fontSize = ws.text(.065f, 9f, 14f), fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun Noughts(cell: HomeCell, colors: WidgetColors, ws: WidgetSize) {
    val update = LocalWidgetUpdate.current
    val board = cell.opts["board"]?.takeIf { it.length == 9 } ?: EMPTY_BOARD
    val win = winningLine(board)
    val over = gameOver(board)
    val status = when (winner(board)) {
        'X' -> "You win · tap to play again"
        'O' -> "Phone wins · tap to play again"
        else -> if (boardFull(board)) "Draw · tap to play again" else if (board == EMPTY_BOARD) "Your move: you're X" else "Your move"
    }
    val skill = cell.gameSkill().value
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            val side = min(maxWidth, maxHeight)
            Box(Modifier.size(side)) {
                Canvas(Modifier.fillMaxSize()) {
                    val s = size.width / 3f
                    val w = 2.dp.toPx()
                    for (i in 1..2) {
                        drawLine(colors.track, Offset(s * i, s * .12f), Offset(s * i, size.height - s * .12f), w, StrokeCap.Round)
                        drawLine(colors.track, Offset(s * .12f, s * i), Offset(size.width - s * .12f, s * i), w, StrokeCap.Round)
                    }
                }
                Column(Modifier.fillMaxSize()) {
                    for (r in 0..2) Row(Modifier.weight(1f).fillMaxWidth()) {
                        for (c in 0..2) {
                            val i = r * 3 + c
                            // Said for TalkBack: where it is and what's in it.
                            val what = when (board[i]) { 'X' -> "X"; 'O' -> "O"; else -> "empty" }
                            Box(Modifier.weight(1f).fillMaxSize().semantics { contentDescription = "Row ${r + 1}, column ${c + 1}, $what" }.widgetTap {
                                update(cell.id) { cur ->
                                    val b = cur.opts["board"]?.takeIf { it.length == 9 } ?: EMPTY_BOARD
                                    cur.withOpt("board", if (gameOver(b)) EMPTY_BOARD else playAt(b, i, skill))
                                }
                            }, Alignment.Center) { Mark(board[i], colors, highlighted = win?.contains(i) == true, dim = over && win?.contains(i) != true) }
                        }
                    }
                }
            }
        }
        if (ws.height > 110.dp) Status(status, colors, ws)
    }
}

/** An X or an O, drawn in as it appears. */
@Composable
private fun Mark(mark: Char, colors: WidgetColors, highlighted: Boolean, dim: Boolean) {
    if (mark == '.') return
    val t = remember { Animatable(0f) }
    val motion = LocalMotion.current
    LaunchedEffect(Unit) { t.animateTo(1f, motion.settle()) }
    val alpha by animateFloatAsState(if (dim) .35f else 1f, motion.effects(), label = "mark")
    val color = if (mark == 'X') colors.accent else colors.content
    Canvas(Modifier.fillMaxSize(.56f).graphicsLayer { this.alpha = alpha }) {
        val p = t.value
        val w = (if (highlighted) 5.dp else 3.5.dp).toPx()
        if (mark == 'X') {
            val a = (p * 2f).coerceAtMost(1f); val b = (p * 2f - 1f).coerceIn(0f, 1f)
            drawLine(color, Offset.Zero, Offset(size.width * a, size.height * a), w, StrokeCap.Round)
            if (b > 0f) drawLine(color, Offset(size.width, 0f), Offset(size.width * (1f - b), size.height * b), w, StrokeCap.Round)
        } else drawArc(color, -90f, 360f * p, false, style = Stroke(w, cap = StrokeCap.Round))
    }
}

private val SYMBOLS = listOf(Icons.Outlined.FavoriteBorder, Icons.Outlined.StarOutline, Icons.Outlined.Bolt, Icons.Outlined.Pets, Icons.Outlined.LocalFlorist, Icons.Outlined.Anchor, Icons.Outlined.Cake, Icons.Outlined.MusicNote)

@Composable
private fun PairsGame(cell: HomeCell, colors: WidgetColors, ws: WidgetSize) {
    val update = LocalWidgetUpdate.current
    val game = Pairs.decode(cell.opts["pairs"]) ?: remember(cell.id) { Pairs.deal() }
    // A pair that didn't match shows for a moment before turning back down.
    var missed by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val scope = rememberCoroutineScope()
    val tap = { i: Int ->
        if (missed == null) {
            if (game.won) update(cell.id) { it.withOpt("pairs", Pairs.deal().encode()) }
            else {
                val turn = game.flip(i)
                update(cell.id) { it.withOpt("pairs", turn.game.encode()) }
                turn.miss?.let { m -> missed = m; scope.launch { delay(750); missed = null } }
            }
        }
    }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            val side = min(maxWidth, maxHeight)
            val n = 4
            Column(Modifier.size(side), verticalArrangement = Arrangement.spacedBy(side * .03f)) {
                for (r in 0 until n) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(side * .03f)) {
                    for (c in 0 until n) {
                        val i = r * n + c
                        if (i >= game.deck.size) continue
                        val up = i in game.found || i == game.open || missed?.let { it.first == i || it.second == i } == true
                        val turn by animateFloatAsState(if (up) 1f else 0f, LocalMotion.current.settle(), label = "card")
                        Box(Modifier.weight(1f).aspectRatio(1f).graphicsLayer { rotationY = 180f * (1f - turn); cameraDistance = 12f * density }
                            .clip(RoundedCornerShape(side * .05f)).background(if (turn > .5f) (if (i in game.found) colors.accent.copy(alpha = .22f) else colors.accent) else colors.soft)
                            .semantics { contentDescription = if (up) "Card ${i + 1}, " + SYMBOLS[game.deck[i] % SYMBOLS.size].name.substringAfterLast('.') + (if (i in game.found) ", matched" else "") else "Card ${i + 1}, face down" }
                            .widgetTap { tap(i) }, Alignment.Center) {
                            if (turn > .5f) Icon(SYMBOLS[game.deck[i] % SYMBOLS.size], null, Modifier.fillMaxSize(.6f), tint = if (i in game.found) colors.accent else colors.onAccent)
                        }
                    }
                }
            }
        }
        if (ws.height > 120.dp) Status(if (game.won) "All found in ${game.moves} moves · tap to deal again" else "Moves ${game.moves}", colors, ws)
    }
}

@Composable
private fun Dice(cell: HomeCell, colors: WidgetColors, ws: WidgetSize) {
    val update = LocalWidgetUpdate.current
    val count = cell.diceCount()
    val saved = cell.opts["roll"]?.split(',')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == count } ?: List(count) { 6 - it }
    var shown by remember(saved) { mutableStateOf(saved) }
    val tumble = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val reduced = LocalMotion.current.reduced
    val roll = {
        scope.launch {
            val result = List(count) { Random.nextInt(1, 7) }
            if (!reduced) {
                // A short tumble through a few faces, then the result.
                launch { tumble.snapTo(0f); tumble.animateTo(1f, androidx.compose.animation.core.tween(520)) }
                repeat(5) { shown = List(count) { Random.nextInt(1, 7) }; delay(90) }
            }
            shown = result
            update(cell.id) { it.withOpt("roll", result.joinToString(",")) }
        }
        Unit
    }
    Column(Modifier.fillMaxSize().semantics { contentDescription = (if (shown.size > 1) "Dice: " + shown.joinToString(" and ") + ", total ${shown.sum()}" else "Die: ${shown.firstOrNull() ?: ""}") + ". Tap to roll" }.widgetTap(roll), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            val gap = 10.dp
            val side = min((maxWidth - gap * (count - 1)) / count, maxHeight).coerceAtLeast(16.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
                shown.forEachIndexed { i, v ->
                    Die(v, colors, Modifier.size(side).graphicsLayer {
                        val t = tumble.value
                        rotationZ = if (t in .001f..0.999f) (1f - t) * (if (i % 2 == 0) 220f else -200f) else 0f
                    })
                }
            }
        }
        if (ws.height > 110.dp) Status(if (count > 1) "Total ${shown.sum()} · tap to roll" else "Tap to roll", colors, ws)
    }
}

/** One die showing [value], its pips in the widget's accent. */
@Composable
private fun Die(value: Int, colors: WidgetColors, modifier: Modifier) {
    Canvas(modifier) {
        val r = size.minDimension
        drawRoundRect(colors.accent, cornerRadius = androidx.compose.ui.geometry.CornerRadius(r * .22f))
        val pip = r * .09f
        fun at(x: Float, y: Float) = drawCircle(colors.onAccent, pip, Offset(size.width * x, size.height * y))
        val lo = .27f; val mid = .5f; val hi = .73f
        if (value % 2 == 1) at(mid, mid)
        if (value >= 2) { at(lo, lo); at(hi, hi) }
        if (value >= 4) { at(hi, lo); at(lo, hi) }
        if (value == 6) { at(lo, mid); at(hi, mid) }
    }
}

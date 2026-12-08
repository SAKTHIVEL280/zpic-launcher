package com.zpic.launcher.data

import kotlin.random.Random

/*
 * The rules of the Games widget's games, kept apart from how they're drawn so they can be tested. Each game's state
 * is a short string in its widget's options, so a game survives leaving home and coming back.
 */

// ---------------------------------------------------------------- Noughts and crosses

/** The eight lines that win. */
val LINES = listOf(
    listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
    listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
    listOf(0, 4, 8), listOf(2, 4, 6),
)

/** A board as nine characters: 'X' (you), 'O' (the phone) or '.'. */
const val EMPTY_BOARD = "........."

/** The winning line, or null. */
fun winningLine(board: String): List<Int>? = LINES.firstOrNull { (a, b, c) -> board[a] != '.' && board[a] == board[b] && board[b] == board[c] }

fun winner(board: String): Char? = winningLine(board)?.let { board[it[0]] }

fun boardFull(board: String) = '.' !in board

fun gameOver(board: String) = winner(board) != null || boardFull(board)

private fun score(board: String, turn: Char, depth: Int): Int {
    winner(board)?.let { return if (it == 'O') 10 - depth else depth - 10 }
    if (boardFull(board)) return 0
    val next = if (turn == 'O') 'X' else 'O'
    val scores = board.indices.filter { board[it] == '.' }.map { i -> score(board.replaceAt(i, turn), next, depth + 1) }
    return if (turn == 'O') scores.max() else scores.min()
}

private fun String.replaceAt(i: Int, c: Char) = substring(0, i) + c + substring(i + 1)

/**
 * The phone's move. [skill] 0 to 1: at 1 it never loses (it looks all the way ahead); lower, it sometimes plays a
 * random square instead, so it can be beaten.
 */
fun phoneMove(board: String, skill: Float = 1f, random: Random = Random.Default): Int? {
    val free = board.indices.filter { board[it] == '.' }
    if (free.isEmpty() || winner(board) != null) return null
    if (random.nextFloat() > skill) return free.random(random)
    return free.maxBy { i -> score(board.replaceAt(i, 'O'), 'X', 0) }
}

/** You play [at]; then, unless that ended it, the phone answers. Unchanged for a taken square or a finished game. */
fun playAt(board: String, at: Int, skill: Float = 1f, random: Random = Random.Default): String {
    if (at !in 0..8 || board[at] != '.' || gameOver(board)) return board
    val mine = board.replaceAt(at, 'X')
    if (gameOver(mine)) return mine
    return phoneMove(mine, skill, random)?.let { mine.replaceAt(it, 'O') } ?: mine
}

// ---------------------------------------------------------------- Pairs

/** A pairs game: [deck] holds each card's symbol (two of each), [found] the cards matched, [open] one turned up. */
data class Pairs(val deck: List<Int>, val found: Set<Int> = emptySet(), val open: Int? = null, val moves: Int = 0) {
    val won get() = found.size == deck.size

    fun encode() = "${deck.joinToString(",")}|${found.joinToString(",")}|${open ?: ""}|$moves"

    /**
     * Turns [card] up. The first of two stays open; the second either matches it (both stay up) or doesn't, when the
     * returned [Turn.miss] says which two to show briefly before they turn back down.
     */
    fun flip(card: Int): Turn {
        if (card !in deck.indices || card in found || card == open || won) return Turn(this, null)
        val first = open ?: return Turn(copy(open = card), null)
        val next = copy(open = null, moves = moves + 1)
        return if (deck[first] == deck[card]) Turn(next.copy(found = found + first + card), null) else Turn(next, first to card)
    }

    data class Turn(val game: Pairs, val miss: Pair<Int, Int>?)

    companion object {
        /** A shuffled deck of [pairs] pairs. */
        fun deal(pairs: Int = 8, random: Random = Random.Default) = Pairs((0 until pairs).flatMap { listOf(it, it) }.shuffled(random))

        fun decode(s: String?): Pairs? = runCatching {
            val (d, f, o, m) = s!!.split('|')
            Pairs(d.split(',').map { it.toInt() }, f.split(',').filter { it.isNotEmpty() }.map { it.toInt() }.toSet(), o.toIntOrNull(), m.toInt())
        }.getOrNull()?.takeIf { it.deck.size >= 2 && it.deck.size % 2 == 0 }
    }
}

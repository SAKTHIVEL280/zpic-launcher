package com.zpic.launcher

import com.zpic.launcher.data.EMPTY_BOARD
import com.zpic.launcher.data.Pairs
import com.zpic.launcher.data.phoneMove
import com.zpic.launcher.data.playAt
import com.zpic.launcher.data.winner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GamesTest {
    @Test fun thePhoneTakesAWinAndBlocksYours() {
        // O can win at 2.
        assertEquals(2, phoneMove("OO.XX....", skill = 1f))
        // X threatens 5; O must block.
        assertEquals(5, phoneMove("O..XX....", skill = 1f))
    }

    @Test fun atFullSkillThePhoneNeverLoses() {
        // Every way you can play, against the phone at its best: you never win.
        fun explore(board: String) {
            if (winner(board) != null || '.' !in board) { assertTrue("lost on $board", winner(board) != 'X'); return }
            board.indices.filter { board[it] == '.' }.forEach { explore(playAt(board, it, 1f)) }
        }
        explore(EMPTY_BOARD)
    }

    @Test fun aTakenSquareOrAFinishedGameChangesNothing() {
        val b = playAt(EMPTY_BOARD, 4, 1f)
        assertEquals(b, playAt(b, 4, 1f))
        val won = "XXXOO...."
        assertEquals(won, playAt(won, 8))
    }

    @Test fun pairsMatchAndMiss() {
        val g = Pairs(listOf(0, 1, 0, 1))
        val first = g.flip(0).game
        assertEquals(0, first.open)
        val miss = first.flip(1)
        assertEquals(0 to 1, miss.miss); assertNull(miss.game.open); assertEquals(1, miss.game.moves)
        val hit = miss.game.flip(0).game.flip(2)
        assertNull(hit.miss); assertEquals(setOf(0, 2), hit.game.found)
        val done = hit.game.flip(1).game.flip(3).game
        assertTrue(done.won); assertEquals(3, done.moves)
    }

    @Test fun pairsSurviveBeingSaved() {
        val g = Pairs.deal(8, Random(7)).flip(3).game
        assertEquals(g, Pairs.decode(g.encode()))
        assertNull(Pairs.decode("nonsense"))
        assertEquals(16, Pairs.deal().deck.size)
        assertFalse(Pairs.deal().won)
        assertNotNull(Pairs.decode(Pairs.deal().encode()))
    }
}

package com.satya.chinesechecker

import com.satya.chinesechecker.game.Ai
import com.satya.chinesechecker.game.Board
import com.satya.chinesechecker.game.GameState
import com.satya.chinesechecker.game.Rules
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class GameRulesTest {

    @Test fun boardShape() {
        assertEquals(121, Board.SIZE)
        for (c in 0 until 6) assertEquals(10, Board.cornerCells[c].size)
        assertEquals(61, (0 until Board.SIZE).count { Board.cornerOf[it] == -1 })
        for (c in 0 until 6) assertEquals(c, Board.cornerOf[Board.tip[c]])
    }

    @Test fun setupPerPlayerCount() {
        for (n in listOf(2, 3, 4, 6)) {
            val g = GameState(n, Rules())
            for (s in 0 until n) assertEquals(10, g.piecesOf(s).size)
            assertEquals(n * 10, g.board.count { it >= 0 })
        }
    }

    @Test fun stepAndHop() {
        val g = GameState(2, Rules())
        g.board.fill(-1)
        val a = Board.at(0, 0); val b = Board.at(1, -1); val c = Board.at(2, -2)
        val d = Board.at(3, -2); val e = Board.at(4, -2)
        g.board[a] = 0; g.board[b] = 1; g.board[d] = 1
        val dests = g.destinations(a)
        assertTrue(dests.containsKey(c))                 // hop over b
        assertTrue(dests.containsKey(e))                 // chain: c -> over d -> e
        assertArrayEquals(intArrayOf(a, c, e), dests[e])
        assertFalse(dests.containsKey(b))                // occupied
        assertTrue(dests.containsKey(Board.at(0, 1)))    // step
        assertFalse(dests.containsKey(Board.at(3, -3)))  // a step after a hop is not allowed
    }

    @Test fun winDetectionAndAntiBlocking() {
        val g = GameState(2, Rules(antiBlocking = true))
        g.board.fill(-1)
        val target = Board.cornerCells[g.targetCorner(0)]
        target.forEachIndexed { i, c -> g.board[c] = if (i == 0) 1 else 0 }
        assertTrue(g.hasWon(0))
        val strict = GameState(2, Rules(antiBlocking = false))
        g.board.copyInto(strict.board)
        assertFalse(strict.hasWon(0))
    }

    @Test fun computerGamesFinish() {
        for (level in 0..2) for (n in listOf(2, 3, 4, 6)) {
            val g = GameState(n, Rules())
            var turns = 0; var foreignParks = 0
            while (!g.isOver && turns < 4000) {
                val seat = g.current
                val m = Ai.chooseMove(g, seat, level, Random(turns)) ?: break
                assertTrue(g.isLegal(m.first(), m.last()))
                val k = Board.cornerOf[m.last()]
                if (k != -1 && k != g.homeCorner(seat) && k != g.targetCorner(seat)) foreignParks++
                g.applyMove(m); turns++
            }
            println("level=$level players=$n turns=$turns foreignParks=$foreignParks finish=${g.finishOrder}")
            assertTrue("$n-player level $level game did not finish in $turns turns", g.isOver)
        }
    }
}

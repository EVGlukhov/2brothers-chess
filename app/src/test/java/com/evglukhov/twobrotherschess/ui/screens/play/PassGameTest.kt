package com.evglukhov.twobrotherschess.ui.screens.play

import androidx.lifecycle.SavedStateHandle
import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.ui.screens.board.squareAt
import org.junit.Assert.*
import org.junit.Test
import com.evglukhov.twobrotherschess.game.Decision

class PassGameTest {
    @Test fun resignationSurvivesRecreationAndRematchSwapsSidesAndResetsClock() {
        val saved = SavedStateHandle(mapOf("minutes" to "5"))
        val game = PassGameViewModel(saved)
        game.start("Alex", "Guest")
        game.move("e2e4", 0)
        game.togglePause()
        game.decide(Decision.RESIGNATION)
        val restored = PassGameViewModel(saved)
        restored.start("Alex", "Guest")
        assertEquals(PlayerColor.WHITE, restored.state!!.winner)
        restored.restart(true)
        assertEquals("Guest", restored.config.white)
        assertEquals("Alex", restored.config.black)
        assertTrue(restored.swapped)
        assertEquals(0, restored.state!!.ply)
        assertFalse(restored.state!!.isFinished)
        assertEquals(300000L, restored.reading!!.blackMs)
        restored.togglePause()
        restored.decide(Decision.AGREED_DRAW)
        assertTrue(restored.state!!.isFinished)
        assertNull(restored.state!!.winner)
        restored.restart(true)
        assertFalse(restored.swapped)
        assertEquals("Alex", restored.config.white)
    }

    @Test fun transitionFreezesBothClocksAndBlocksInputUntilCompletion() {
        val game = PassGameViewModel(SavedStateHandle(mapOf("minutes" to "1")))
        game.start("Alex", "Guest")
        game.setVisible(true, 0)
        game.move("e2e4", 1000, animate = true)
        game.move("e7e5", 1200, animate = true)
        game.undo()
        game.tick(1899)
        assertEquals(1, game.state!!.ply)
        assertEquals(59000L, game.reading!!.whiteMs)
        assertEquals(60000L, game.reading!!.blackMs)
        game.finishTransition(1900)
        game.tick(2900)
        assertEquals(59000L, game.reading!!.blackMs)
        game.move("e7e5", 2900, animate = true)
        assertEquals(2, game.state!!.ply)
    }

    @Test fun onlyAcceptedMovesSwitchClocksAndLateMovesAreRejected() {
        val handle = SavedStateHandle(mapOf("minutes" to "1"))
        val game = PassGameViewModel(handle)
        game.start("Alex", "Guest")
        game.setVisible(true, 0)
        game.move("e2e5", 5000)
        game.move("e2e4", 10000)
        game.setVisible(false, 13000)
        val restored = PassGameViewModel(handle)
        restored.start("Alex", "Guest")
        assertEquals(50000L, restored.reading!!.whiteMs)
        assertEquals(57000L, restored.reading!!.blackMs)
        restored.setVisible(true, 90000)
        restored.move("e7e5", 147000)
        assertEquals(1, restored.state!!.ply)
        assertEquals(PlayerColor.BLACK, restored.state!!.timedOut)
        assertEquals(0L, restored.reading!!.blackMs)
    }

    @Test fun untimedGameNeverFlags() {
        val game = PassGameViewModel(SavedStateHandle(mapOf("minutes" to "0")))
        game.start("Alex", "Guest")
        game.setVisible(true, 0)
        game.move("e2e4", 9999999)
        assertNull(game.reading)
        assertFalse(game.state!!.isFinished)
        assertEquals(1, game.state!!.ply)
    }

    @Test fun rotatedBoardMapsEverySquareToTheOppositeCell() {
        val squares = mutableSetOf<String>()
        for (row in 0..7) for (column in 0..7) {
            val square = squareAt(row, column, false)
            assertEquals(square, squareAt(7 - row, 7 - column, true))
            squares.add(square)
        }
        assertEquals(64, squares.size)
        assertEquals("a8", squareAt(0, 0, false))
        assertEquals("h1", squareAt(0, 0, true))
        assertEquals("e2", squareAt(6, 4, false))
        assertEquals("e7", squareAt(6, 3, true))
    }

    @Test fun localMovesRestoreFromSavedHistory() {
        val handle = SavedStateHandle(mapOf("minutes" to "5", "rotate" to "true"))
        val game = PassGameViewModel(handle)
        game.start("Alex", "Guest")
        assertTrue(game.rotate)
        game.move("e2e4")
        game.move("e2e3")
        assertEquals(PlayerColor.BLACK, game.state!!.position.turn)
        val restored = PassGameViewModel(handle)
        restored.start("Alex", "Guest")
        assertEquals(game.state, restored.state)
        restored.move("e7e5")
        assertEquals(2, restored.state!!.ply)
        restored.undo()
        assertEquals(game.state, restored.state)
    }
}
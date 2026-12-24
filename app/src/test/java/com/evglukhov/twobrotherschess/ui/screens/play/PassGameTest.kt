package com.evglukhov.twobrotherschess.ui.screens.play

import androidx.lifecycle.SavedStateHandle
import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.ui.screens.board.squareAt
import org.junit.Assert.*
import org.junit.Test

class PassGameTest {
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
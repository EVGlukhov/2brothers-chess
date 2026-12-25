package com.evglukhov.twobrotherschess.game

import com.evglukhov.twobrotherschess.chess.*
import org.junit.Assert.*
import org.junit.Test

class ChessClockTest {
    private val white = PlayerColor.WHITE
    private val black = PlayerColor.BLACK

    @Test fun elapsedTimePauseIncrementAndUndo() {
        val clock = ChessClock(1, incrementSeconds = 2)
        clock.resume(white, 0)
        clock.pause(2500)
        assertEquals(57500L, clock.read(9000)[white])
        clock.resume(white, 9000)
        clock.moved(white, 10000)
        clock.resume(black, 10000)
        val restored = ChessClock(1, 2, clock.save(14000))
        assertEquals(ClockReading(58500, 56000), restored.read(90000))
        restored.undo()
        assertEquals(ClockReading(60000, 60000), restored.read(90000))
    }

    @Test fun capturesAndUndoIncludeEnPassant() {
        val game = GameSession.restore(GameConfig("A","B"), listOf("e2e4","a7a5","e4e5","d7d5","e5d6"))
        assertEquals('p', game.state.capturesByPly.last())
        assertEquals(1, game.state.materialBalance)
        assertTrue(game.undo())
        assertTrue(game.state.capturesByPly.all { it == null })
        assertEquals(0, game.state.materialBalance)
    }

    @Test fun timeoutStopsMovesAndUpdatesPgn() {
        val game = GameSession(GameConfig("A", "B", 1))
        game.expire()
        assertEquals(black, game.state.winner)
        assertEquals(Rejection.FINISHED, game.submit(MoveRequest(white, 0, "e2e4")))
        assertTrue(game.pgn().endsWith("0-1"))
    }

    @Test fun bareKingCannotWinOnTime() {
        val game = GameSession(GameConfig("A", "B", 1),
            ChesslibEngine("7k/8/8/8/8/8/P7/K7 w - - 0 1"))
        game.expire()
        assertTrue(game.state.isFinished)
        assertNull(game.state.winner)
        assertTrue(game.pgn().endsWith("1/2-1/2"))
    }
}

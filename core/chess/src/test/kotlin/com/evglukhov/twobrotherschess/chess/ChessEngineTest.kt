package com.evglukhov.twobrotherschess.chess

import org.junit.Assert.*
import org.junit.Test

class ChessEngineTest {
    private fun ChessEngine.line(vararg moves: String) {
        for (move in moves) assertTrue(move, play(move))
    }

    @Test fun initialPositionAndInvalidMoves() {
        val game = ChesslibEngine()
        val before = game.position
        assertEquals(32, before.pieces.size)
        assertEquals(20, before.legalMoves.size)
        for (move in listOf("e7e5", "e2e5", "e2e4q", "hello", "a1a8")) assertFalse(game.play(move))
        assertEquals(before, game.position)
        assertTrue(game.history.isEmpty())
        assertFalse(game.undo())
        game.line("e2e4")
        assertEquals(PlayerColor.BLACK, game.position.turn)
        assertEquals('P', game.position.pieces["e4"])
        assertEquals(game.position, ChesslibEngine(game.position.fen).position)
        assertTrue(game.undo())
        assertEquals(before, game.position)
    }

    @Test fun allTwoPlyOpenings() {
        val game = ChesslibEngine()
        var count = 0
        for (first in game.position.legalMoves) {
            game.line(first.uci)
            count += game.position.legalMoves.size
            assertTrue(game.undo())
        }
        assertEquals(400, count)
    }

    @Test fun foolsMateStopsPlayAndCanBeUndone() {
        val game = ChesslibEngine()
        game.line("f2f3", "e7e5", "g2g4", "d8h4")
        assertTrue(game.position.inCheck)
        assertEquals(Ending.CHECKMATE, game.position.ending)
        assertEquals(PlayerColor.BLACK, game.position.winner)
        assertFalse(game.play("a2a3"))
        assertTrue(game.pgn().contains("Qh4#"))
        assertTrue(game.pgn().endsWith("0-1"))
        assertTrue(game.undo())
        assertNull(game.position.ending)
        game.line("b8c6")
        assertFalse(game.pgn().contains("Qh4"))
    }

    @Test fun checkRequiresResponse() {
        val game = ChesslibEngine("4k3/8/8/8/4r3/8/P7/4K3 w - - 0 1")
        assertTrue(game.position.inCheck)
        assertFalse(game.play("a2a3"))
        game.line("e1d1")
        assertFalse(game.position.inCheck)
    }

    @Test fun castleMovesBothPiecesButCannotCrossCheck() {
        val game = ChesslibEngine("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        game.line("e1g1","e8c8")
        assertEquals('K', game.position.pieces["g1"])
        assertEquals('R', game.position.pieces["f1"])
        assertEquals('k', game.position.pieces["c8"])
        assertEquals('r', game.position.pieces["d8"])
        val attacked = ChesslibEngine("4kr2/8/8/8/8/8/8/4K2R w K - 0 1")
        assertFalse(attacked.play("e1g1"))
    }

    @Test fun enPassantOnlyOnNextTurn() {
        val game = ChesslibEngine()
        game.line("e2e4", "a7a6", "e4e5", "d7d5", "e5d6")
        assertNull(game.position.pieces["d5"])
        assertEquals('P', game.position.pieces["d6"])
        assertTrue(game.undo())
        game.line("a2a3", "a6a5")
        assertFalse(game.play("e5d6"))
    }

    @Test fun promotionRequiresPiece() {
        val game = ChesslibEngine("4k3/P7/8/8/8/8/8/4K3 w - - 0 1")
        assertFalse(game.play("a7a8"))
        for (piece in "qrbn") {
            game.line("a7a8$piece")
            assertEquals(piece.uppercaseChar(), game.position.pieces["a8"])
            assertTrue(game.undo())
        }
    }

    @Test fun optionalClaimsDoNotStopPlayBeforeFiveRepetitions() {
        val game = ChesslibEngine(draws = DrawPolicy.ON_CLAIM)
        repeat(2) { game.line("g1f3","g8f6","f3g1","f6g8") }
        assertNull(game.position.ending)
        assertEquals(Ending.REPETITION, game.position.claimableDraw)
        repeat(2) { game.line("g1f3","g8f6","f3g1","f6g8") }
        assertEquals(Ending.REPETITION, game.position.ending)
    }

    @Test fun drawsAndRepetitionHistory() {
        assertEquals(Ending.STALEMATE, ChesslibEngine("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1").position.ending)
        assertEquals(Ending.INSUFFICIENT_MATERIAL, ChesslibEngine("4k3/8/8/8/8/8/8/4K3 w - - 0 1").position.ending)
        val fifty = ChesslibEngine("4k3/8/8/8/8/8/8/R3K3 w - - 99 51")
        fifty.line("a1a2")
        assertEquals(Ending.FIFTY_MOVES, fifty.position.ending)
        val game = ChesslibEngine()
        repeat(2) { game.line("g1f3","g8f6","f3g1","f6g8") }
        assertEquals(Ending.REPETITION, game.position.ending)
        assertTrue(game.position.legalMoves.isEmpty())
        assertTrue(game.undo())
        assertNull(game.position.ending)
    }
}

package com.evglukhov.twobrotherschess.game

import com.evglukhov.twobrotherschess.chess.*
import org.junit.Assert.*
import org.junit.Test

class GameSessionTest {
    private val config = GameConfig("Alex", "Guest", 5)

    @Test fun decisionsFinishOnceAndSetPgnResult() {
        val game = GameSession.restore(config, listOf("e2e4"))
        assertTrue(game.finish(Decision.RESIGNATION))
        assertEquals(PlayerColor.WHITE, game.state.winner)
        assertFalse(game.finish(Decision.AGREED_DRAW))
        assertEquals(Rejection.FINISHED, game.submit(MoveRequest(PlayerColor.BLACK, 1, "e7e5")))
        assertTrue(game.pgn().endsWith("1-0"))
        val draw = GameSession(config)
        assertTrue(draw.finish(Decision.AGREED_DRAW))
        assertNull(draw.state.winner)
        assertTrue(draw.pgn().endsWith("1/2-1/2"))
    }

    @Test fun replayedWrongSideAndIllegalRequestsCannotChangeState() {
        val game = GameSession(config)
        val first = MoveRequest(PlayerColor.WHITE, 0, "e2e4")
        assertEquals(Rejection.WRONG_TURN, game.submit(first.copy(side = PlayerColor.BLACK)))
        assertEquals(Rejection.ILLEGAL_MOVE, game.submit(first.copy(uci = "e2e6")))
        assertNull(game.submit(first))
        val after = game.state
        assertEquals(Rejection.OUT_OF_ORDER, game.submit(first))
        assertEquals(Rejection.OUT_OF_ORDER, game.submit(MoveRequest(PlayerColor.BLACK, 5, "e7e5")))
        assertSame(after, game.state)
        assertTrue(game.undo())
        assertEquals(GameSession(config).state, game.state)
    }

    @Test fun restoringAMatedGameKeepsResultAndNotation() {
        val game = GameSession.restore(config, listOf("f2f3", "e7e5", "g2g4", "d8h4"))
        assertTrue(game.state.isFinished)
        assertEquals(PlayerColor.BLACK, game.state.position.winner)
        assertEquals(Rejection.FINISHED, game.submit(MoveRequest(PlayerColor.WHITE, 4, "a2a3")))
        assertTrue(game.pgn().contains("[White \"Alex\"]"))
        assertTrue(game.pgn().endsWith("0-1"))
    }

    @Test fun restoringPreservesDrawClaims() {
        val config = config.copy(drawPolicy = DrawPolicy.ON_CLAIM)
        val loop = listOf("g1f3", "g8f6", "f3g1", "f6g8")
        val game = GameSession.restore(config, loop + loop)
        assertFalse(game.claimDraw(PlayerColor.BLACK))
        assertTrue(game.claimDraw(PlayerColor.WHITE))
        assertEquals(Ending.REPETITION, game.state.ending)
        assertEquals(game.state, GameSession.restore(config, loop + loop, claimed = true).state)
        assertTrue(game.pgn().endsWith("1/2-1/2"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidSavedGameCannotBePartiallyRestored() {
        GameSession.restore(config, listOf("e2e4","d7d4"))
    }
}

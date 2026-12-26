package com.evglukhov.twobrotherschess.ui.screens.board

import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.game.GameConfig
import com.evglukhov.twobrotherschess.game.GameSession
import com.evglukhov.twobrotherschess.ui.kit.Cue
import org.junit.Assert.assertEquals
import org.junit.Test

class BoardAudioTest {
    private fun state(vararg moves: String) = GameSession.restore(GameConfig("A", "B"), moves.toList()).state

    @Test fun captureAndUndo() {
        val before = state("e2e4", "d7d5")
        val after = state("e2e4", "d7d5", "e4d5")
        assertEquals(listOf(Cue.Capture), boardCues(before, after, null))
        assertEquals(emptyList<Cue>(), boardCues(after, before, null))
        assertEquals(emptyList<Cue>(), boardCues(after, after, null))
    }

    @Test fun castlingMovesTwoPieces() {
        val moves = arrayOf("e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "g8f6")
        assertEquals(listOf(Cue.Move, Cue.Rook), boardCues(state(*moves), state(*moves, "e1g1"), null))
    }

    @Test fun checkmateDependsOnLocalSide() {
        val before = state("f2f3", "e7e5", "g2g4")
        val after = state("f2f3", "e7e5", "g2g4", "d8h4")
        assertEquals(listOf(Cue.Move, Cue.Victory), boardCues(before, after, PlayerColor.BLACK))
        assertEquals(listOf(Cue.Move, Cue.Defeat), boardCues(before, after, PlayerColor.WHITE))
    }
}

package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.game.ClockReading
import com.evglukhov.twobrotherschess.game.GameState
import com.evglukhov.twobrotherschess.ui.kit.Cue
import com.evglukhov.twobrotherschess.ui.kit.LocalAudio
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlin.math.abs

private const val CUE_DELAY_MS = 240L
private const val MS_PER_SECOND = 1000L
private const val TICK_SECONDS = 10L

internal fun boardCues(before: GameState, after: GameState, side: PlayerColor?): List<Cue> = buildList {
    val moved = after.ply == before.ply + 1
    if (moved) addMoveCues(before, after)
    if (after.isFinished && !before.isFinished) addFinishCues(after, side)
    else if (moved && after.position.inCheck) add(Cue.Check)
}

private fun MutableList<Cue>.addMoveCues(before: GameState, after: GameState) {
    val move = after.moves.last()
    add(if (after.capturesByPly.lastOrNull() != null) Cue.Capture else Cue.Move)
    if (before.position.pieces[move.from]?.lowercaseChar() == 'k' && abs(move.from[0] - move.to[0]) == 2) {
        add(Cue.Rook)
    }
    if (move.promotion != null) add(Cue.Promotion)
}

private fun MutableList<Cue>.addFinishCues(after: GameState, side: PlayerColor?) {
    if (after.timedOut != null) add(Cue.Timeout)
    add(when {
        after.winner == null -> Cue.Draw
        side == null || after.winner == side -> Cue.Victory
        else -> Cue.Defeat
    })
}

@Composable
internal fun BoardAudio(state: GameState, side: PlayerColor?, clock: () -> ClockReading?, paused: Boolean) {
    val audio = LocalAudio.current
    var last by remember { mutableStateOf(state) }
    LaunchedEffect(state) {
        val cues = boardCues(last, state, side)
        last = state
        cues.forEachIndexed { index, cue ->
            if (index > 0) delay(CUE_DELAY_MS)
            audio.play(cue)
        }
    }
    val reading by rememberUpdatedState(clock)
    val turn = state.position.turn
    val localTurn = side == null || side == turn
    LaunchedEffect(state.ply, paused, state.isFinished, side) {
        if (paused || state.isFinished || !localTurn) return@LaunchedEffect
        snapshotFlow { reading()?.get(turn)?.let { (it + MS_PER_SECOND - 1) / MS_PER_SECOND } }
            .drop(1)
            .collect { if (it != null && it in 1L..TICK_SECONDS) audio.play(Cue.Tick) }
    }
}

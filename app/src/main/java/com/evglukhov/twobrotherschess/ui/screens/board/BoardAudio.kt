package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.runtime.*
import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.game.ClockReading
import com.evglukhov.twobrotherschess.game.GameState
import com.evglukhov.twobrotherschess.ui.kit.Cue
import com.evglukhov.twobrotherschess.ui.kit.LocalAudio
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlin.math.abs

internal fun boardCues(before: GameState, after: GameState, side: PlayerColor?): List<Cue> = buildList {
    val moved = after.ply == before.ply + 1
    if (moved) {
        val move = after.moves.last()
        add(if (after.capturesByPly.lastOrNull() != null) Cue.Capture else Cue.Move)
        if (before.position.pieces[move.from]?.lowercaseChar() == 'k' && abs(move.from[0] - move.to[0]) == 2) {
            add(Cue.Rook)
        }
        if (move.promotion != null) add(Cue.Promotion)
    }
    if (after.isFinished && !before.isFinished) {
        if (after.timedOut != null) add(Cue.Timeout)
        add(when {
            after.winner == null -> Cue.Draw
            side == null || after.winner == side -> Cue.Victory
            else -> Cue.Defeat
        })
    } else if (moved && after.position.inCheck) add(Cue.Check)
}

@Composable
internal fun BoardAudio(state: GameState, side: PlayerColor?, clock: () -> ClockReading?, paused: Boolean) {
    val audio = LocalAudio.current
    var last by remember { mutableStateOf(state) }
    LaunchedEffect(state) {
        val cues = boardCues(last, state, side)
        last = state
        cues.forEachIndexed { index, cue ->
            if (index > 0) delay(240)
            audio.play(cue)
        }
    }
    val reading by rememberUpdatedState(clock)
    val turn = state.position.turn
    LaunchedEffect(state.ply, paused, state.isFinished, side) {
        if (paused || state.isFinished || side != null && side != turn) return@LaunchedEffect
        snapshotFlow { reading()?.get(turn)?.let { (it + 999) / 1000 } }
            .drop(1)
            .collect { if (it != null && it in 1L..10L) audio.play(Cue.Tick) }
    }
}

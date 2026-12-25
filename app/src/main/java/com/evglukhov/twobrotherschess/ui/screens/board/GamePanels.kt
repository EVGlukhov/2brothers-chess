package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.game.*
import com.evglukhov.twobrotherschess.ui.kit.ChessUi
import com.evglukhov.twobrotherschess.ui.screens.settings.AppPreferences
import com.evglukhov.twobrotherschess.ui.screens.settings.PlayerAvatar
import com.evglukhov.twobrotherschess.ui.theme.*

@Composable
internal fun GamePlayerCard(
    side: PlayerColor,
    state: GameState,
    config: GameConfig,
    profile: AppPreferences,
    clock: () -> ClockReading?,
) {
    val white = side == PlayerColor.WHITE
    val active = !state.isFinished && side == state.position.turn
    val avatar = if (white) profile else remember(config.black) { AppPreferences(playerName = config.black) }
    val captured = remember(state.capturesByPly, side) {
        state.capturesByPly.filterNotNull().filter { it.isLowerCase() == white }
    }
    val lead = if (white) state.materialBalance else -state.materialBalance
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp)
            .background(ChessSurface, ChessUi.shape)
            .border(1.dp, if (active) ChessPrimary else ChessOutline, ChessUi.shape)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PlayerAvatar(avatar, 38.dp)
        Column(Modifier.weight(1f)) {
            Text(config.player(side), color = ChessOnBackground, style = MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(stringResource(if (white) R.string.game_side_white else R.string.game_side_black),
                    color = if (active) ChessPrimary else ChessMutedText, style = MaterialTheme.typography.labelMedium)
                if (lead > 0) Text("+$lead", color = ChessPrimary, style = MaterialTheme.typography.labelMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy((-3).dp)) {
                    captured.forEach { piece -> Box(Modifier.size(17.dp)) { PieceArt(piece) } }
                }
            }
        }
        PlayerClock(side, active, clock)
    }
}

@Composable
private fun PlayerClock(side: PlayerColor, active: Boolean, clock: () -> ClockReading?) {
    val seconds = clock()?.get(side)?.let { (it + 999) / 1000 }
    val label = if (seconds == null) "∞" else
        (seconds / 60).toString().padStart(2, '0') + ":" + (seconds % 60).toString().padStart(2, '0')
    Box(Modifier.background(if (active) ChessPrimary else ChessSurfaceVariant, ChessUi.selectionShape)
        .widthIn(min = 80.dp).padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center) {
        Text(label, color = if (active) ChessOnPrimary else ChessOnBackground,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
internal fun GameControls(state: GameState, paused: Boolean, onPause: () -> Unit, onUndo: () -> Unit, onBack: () -> Unit, locked: Boolean) {
    var history by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).background(ChessSurface, ChessUi.shape),
        horizontalArrangement = Arrangement.SpaceEvenly) {
        TextButton(onClick = { if (!locked) onUndo() }, enabled = state.moves.isNotEmpty()) { Text(stringResource(R.string.game_undo)) }
        TextButton(onClick = { if (!locked) history = true }, enabled = state.moves.isNotEmpty()) {
            Text(stringResource(R.string.game_move_history))
        }
        TextButton(onClick = { if (!locked) { if (state.isFinished) onBack() else onPause() } }) {
            Text(stringResource(if (state.isFinished) R.string.game_close else R.string.game_pause))
        }
    }
    if (paused) {
        AlertDialog(onDismissRequest = onPause, containerColor = ChessSurface,
            title = { Text(stringResource(R.string.game_paused)) },
            text = { Text(stringResource(R.string.game_leave_note)) },
            confirmButton = { Button(onClick = onPause) { Text(stringResource(R.string.game_resume)) } },
            dismissButton = { TextButton(onClick = onBack) { Text(stringResource(R.string.game_leave)) } })
    }
    if (history) {
        AlertDialog(onDismissRequest = { history = false }, containerColor = ChessSurface,
            title = { Text(stringResource(R.string.game_move_history)) },
            text = {
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items((state.ply + 1) / 2) { row ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                            Text("${row + 1}.", Modifier.weight(.6f), color = ChessMutedText)
                            Text(state.moves[row * 2].uci, Modifier.weight(1f))
                            Text(state.moves.getOrNull(row * 2 + 1)?.uci.orEmpty(), Modifier.weight(1f))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { history = false }) { Text(stringResource(R.string.game_close)) } })
    }
}

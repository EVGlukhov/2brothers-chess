package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.chess.*
import com.evglukhov.twobrotherschess.game.GameState
import com.evglukhov.twobrotherschess.ui.kit.*
import com.evglukhov.twobrotherschess.ui.theme.*

@Composable
internal fun GameBoardScreen(
    state: GameState,
    rotate: Boolean,
    showMoves: Boolean,
    showCoordinates: Boolean,
    showLast: Boolean,
    confirmMoves: Boolean,
    onMove: (String) -> Unit,
    onUndo: () -> Unit,
    boardModel: BoardModel?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val position = state.position
    var selected by rememberSaveable(state.ply) { mutableStateOf<String?>(null) }
    var pending by rememberSaveable(state.ply) { mutableStateOf<String?>(null) }
    var preview by rememberSaveable { mutableStateOf(false) }
    val targets = position.legalMoves.filter { it.from == selected }
    fun tap(square: String) {
        val options = targets.filter { it.to == square }
        when {
            square == selected -> selected = null
            options.isNotEmpty() -> {
                if (options.size > 1 || confirmMoves) pending = square
                else onMove(options.single().uci)
            }
            position.legalMoves.any { it.from == square } -> selected = square
            else -> selected = null
        }
    }

    Column(modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = ChessUi.topInset),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ChessBackButton(onBack)
            Spacer(Modifier.weight(1f))
            if (boardModel != null) BoardModeSelector(preview) { preview = it }
        }
        Text(if (preview) stringResource(R.string.game_demo) else gameStatus(state),
            color = ChessOnBackground, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            if (preview && boardModel != null) {
                ChessBoard3D(boardModel, visible = true)
            } else {
                PlayableBoard(
                    state, selected, if (showMoves) targets.map { it.to }.toSet() else emptySet(),
                    flipped = rotate && position.turn == PlayerColor.BLACK,
                    showCoordinates = showCoordinates, showLast = showLast, onSquare = ::tap,
                    modifier = Modifier.aspectRatio(1f),
                )
            }
        }
        if (!preview) {
            if (state.moves.isNotEmpty()) {
                Text(state.moves.takeLast(4).joinToString("   ") { it.uci }, color = ChessMutedText,
                    style = MaterialTheme.typography.bodyMedium)
            }
            if (!state.isFinished) Text(stringResource(R.string.game_select),
                color = ChessMutedText, style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onUndo, enabled = state.moves.isNotEmpty()) {
                Text(stringResource(R.string.game_undo))
            }
        }
    }

    val choices = targets.filter { it.to == pending }
    if (choices.isNotEmpty()) {
        val promotion = choices.first().promotion != null
        AlertDialog(
            onDismissRequest = { pending = null },
            containerColor = ChessSurface,
            title = {
                ChessScreenTitle(if (promotion) stringResource(R.string.game_promote)
                    else stringResource(R.string.game_confirm, choices.first().uci))
            },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    choices.forEach { move ->
                        ChessPrimaryButton({ pending = null; onMove(move.uci) }, Modifier.fillMaxWidth()) {
                            Text(stringResource(move.promotion?.let(::pieceLabel) ?: R.string.game_move))
                        }
                    }
                }
            },
            dismissButton = { TextButton({ pending = null }) { Text(stringResource(R.string.game_back)) } },
        )
    }
}

@Composable
private fun gameStatus(state: GameState): String {
    val position = state.position
    val white = position.turn == PlayerColor.WHITE
    return when (state.ending) {
        Ending.CHECKMATE -> stringResource(if (white) R.string.game_mate_black else R.string.game_mate_white)
        Ending.STALEMATE -> stringResource(R.string.game_stalemate)
        Ending.INSUFFICIENT_MATERIAL -> stringResource(R.string.game_material)
        Ending.REPETITION -> stringResource(R.string.game_repeat)
        Ending.FIFTY_MOVES -> stringResource(R.string.game_fifty)
        Ending.SEVENTY_FIVE_MOVES -> stringResource(R.string.game_seventy)
        null -> {
            val turn = stringResource(if (white) R.string.pass_white else R.string.pass_black)
            if (position.inCheck) stringResource(R.string.game_turn, turn, stringResource(R.string.game_check)) else turn
        }
    }
}

internal fun squareAt(row: Int, column: Int, flipped: Boolean): String {
    val file = if (flipped) 'h' - column else 'a' + column
    val rank = if (flipped) 1 + row else 8 - row
    return "$file$rank"
}

private fun pieceLabel(symbol: Char) = when (symbol.lowercaseChar()) {
    'p' -> R.string.game_pawn
    'n' -> R.string.game_knight
    'b' -> R.string.game_bishop
    'r' -> R.string.game_rook
    'q' -> R.string.game_queen
    else -> R.string.game_king
}

@Composable
private fun PlayableBoard(
    state: GameState,
    selected: String?,
    targets: Set<String>,
    flipped: Boolean,
    showCoordinates: Boolean,
    showLast: Boolean,
    onSquare: (String) -> Unit,
    modifier: Modifier,
) {
    val position = state.position
    val last = state.moves.lastOrNull()
    val king = if (position.turn == PlayerColor.WHITE) 'K' else 'k'
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier.background(ChessSurface).border(2.dp, ChessAccent).padding(5.dp)) {
            repeat(8) { row ->
                Row(Modifier.weight(1f)) {
                    repeat(8) { column ->
                        val square = squareAt(row, column, flipped)
                        val piece = position.pieces[square]
                        val light = (row + column) % 2 == 0
                        val description = if (piece == null) square else {
                            val color = stringResource(if (piece.isUpperCase()) R.string.side_white else R.string.side_black)
                            "$square $color " + stringResource(pieceLabel(piece))
                        }
                        val highlighted = showLast && (square == last?.from || square == last?.to)
                        val color = when {
                            position.inCheck && piece == king -> Color(0xFFDC6140)
                            selected == square -> ChessPrimary
                            highlighted -> if (light) Color(0xFFFFDC76) else Color(0xFFC78924)
                            light -> Color(0xFFF4D49E)
                            else -> Color(0xFFA26132)
                        }
                        Box(Modifier.weight(1f).fillMaxHeight().background(color)
                            .clickable(enabled = !state.isFinished) { onSquare(square) }
                            .semantics {
                                contentDescription = description
                                this.selected = selected == square
                            }, contentAlignment = Alignment.Center) {
                            if (piece != null) PieceArt(piece)
                            if (square in targets) {
                                Canvas(Modifier.fillMaxSize()) {
                                    val radius = size.minDimension
                                    if (piece == null) drawCircle(Color(0x80341907), radius * .14f)
                                    else drawCircle(ChessPrimary, radius * .45f,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(radius * .08f))
                                }
                            }
                            if (showCoordinates) {
                                val ink = if (light || selected == square) ChessOutline else Color.White
                                if (column == 0) Text(square.last().toString(), Modifier.align(Alignment.TopStart),
                                    color = ink, fontSize = 9.sp, lineHeight = 10.sp)
                                if (row == 7) Text(square.first().toString(), Modifier.align(Alignment.BottomEnd),
                                    color = ink, fontSize = 9.sp, lineHeight = 10.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.chess.*
import androidx.activity.compose.BackHandler
import com.evglukhov.twobrotherschess.game.*
import com.evglukhov.twobrotherschess.ui.screens.settings.AppPreferences
import io.github.sceneview.ModelLoadState
import com.evglukhov.twobrotherschess.ui.kit.*
import com.evglukhov.twobrotherschess.ui.theme.*

@Composable
internal fun GameBoardScreen(
    state: GameState,
    config: GameConfig,
    profile: AppPreferences,
    clock: () -> ClockReading?,
    paused: Boolean,
    onPause: () -> Unit,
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
    startIn3D: Boolean = false,
    boardAngle: Int = 1,
    blackAtBottom: Boolean = false,
    previous: GameState? = null,
    onTransitionEnd: () -> Unit = {},
) {
    val position = state.position
    var selected by rememberSaveable(state.ply) { mutableStateOf<String?>(null) }
    var pending by rememberSaveable(state.ply) { mutableStateOf<String?>(null) }
    var use3D by rememberSaveable { mutableStateOf(startIn3D) }
    val flipped = if (rotate) position.turn == PlayerColor.BLACK else blackAtBottom
    val transition = remember(previous) {
        previous?.let { TurnTransition(it, state, rotate && !state.isFinished) }
    }
    val finish by rememberUpdatedState(onTransitionEnd)
    LaunchedEffect(transition) {
        if (transition != null) {
            transition.play()
            finish()
        }
    }
    val locked = transition != null
    val failed = use3D && boardModel?.state is ModelLoadState.Failed
    val finalFlip = if (rotate && state.isFinished) position.turn == PlayerColor.WHITE else flipped
    val topPlayer = if (finalFlip) PlayerColor.WHITE else PlayerColor.BLACK
    val bottomPlayer = if (finalFlip) PlayerColor.BLACK else PlayerColor.WHITE
    val targets = if (state.isFinished) emptyList() else position.legalMoves.filter { it.from == selected }
    BackHandler(enabled = (locked || !state.isFinished) && !paused) { if (!locked) onPause() }
    fun tap(square: String) {
        if (state.isFinished || paused || locked) return
        val options = position.legalMoves.filter { it.from == selected && it.to == square }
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

    Column(modifier.fillMaxSize().padding(vertical = ChessUi.topInset),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            ChessBackButton({ if (!locked) { if (state.isFinished) onBack() else onPause() } })
            Spacer(Modifier.weight(1f))
            if (boardModel != null) BoardModeSelector(use3D && !failed) {
                if (locked) return@BoardModeSelector
                if (it && failed) boardModel.retry()
                use3D = it
            }
        }
        TurnContent(transition, state) { shown ->
            Text(gameStatus(shown),
                color = ChessOnBackground, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp).semantics { liveRegion = LiveRegionMode.Polite })
        }
        TurnContent(transition, state) { shown ->
            val side = if (shown !== state && transition?.rotate == true) bottomPlayer else topPlayer
            GamePlayerCard(side, shown, config, profile, clock)
        }
        Box(Modifier.fillMaxWidth().weight(1f).graphicsLayer {
            alpha = transition?.brightness(use3D && !failed) ?: 1f
        }, contentAlignment = Alignment.Center) {
            val destinations = if (showMoves) targets.map { it.to }.toSet() else emptySet()
            if (use3D && boardModel != null && !failed) {
                ChessBoard3D(boardModel, visible = true, game = GameScene(
                    state, finalFlip, boardAngle, selected, destinations, showLast, showCoordinates, { tap(it) },
                    onProjectionFailed = { use3D = false }, transition = transition,
                ))
            } else {
                PlayableBoard(
                    transition, state, selected, destinations,
                    flipped = if (transition?.rotate == true && transition.milliseconds < 550) !finalFlip else finalFlip,
                    showCoordinates = showCoordinates, showLast = showLast, onSquare = { tap(it) },
                    modifier = Modifier.padding(horizontal = 12.dp).aspectRatio(1f),
                )
            }
        }
        TurnContent(transition, state) { shown ->
            val side = if (shown !== state && transition?.rotate == true) topPlayer else bottomPlayer
            GamePlayerCard(side, shown, config, profile, clock)
        }
        if (failed) Text(stringResource(R.string.board_fallback), color = ChessMutedText)
        TurnContent(transition, state) { shown ->
            Text(shown.moves.takeLast(4).joinToString("   ") { it.uci }, color = ChessMutedText,
                style = MaterialTheme.typography.bodyMedium)
        }
        GameControls(state, paused, onPause, onUndo, onBack, locked)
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
    if (state.timedOut != null) return stringResource(when (state.winner) {
        PlayerColor.WHITE -> R.string.game_time_white
        PlayerColor.BLACK -> R.string.game_time_black
        null -> R.string.game_time_draw
    })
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
private fun TurnContent(transition: TurnTransition?, state: GameState, content: @Composable (GameState) -> Unit) {
    Box(contentAlignment = Alignment.Center) {
        if (transition != null) {
            Box(Modifier.graphicsLayer { alpha = 1f - transition.swap }) { content(transition.before) }
        }
        Box(Modifier.graphicsLayer { alpha = transition?.swap ?: 1f }) { content(state) }
    }
}

@Composable
private fun PlayableBoard(
    transition: TurnTransition?,
    state: GameState,
    selected: String?,
    targets: Set<String>,
    flipped: Boolean,
    showCoordinates: Boolean,
    showLast: Boolean,
    onSquare: (String) -> Unit,
    modifier: Modifier,
) {
    val moving = transition?.takeIf { it.moving }
    val position = moving?.before?.position ?: state.position
    val last = if (moving == null) state.moves.lastOrNull() else null
    val king = if (position.turn == PlayerColor.WHITE) 'K' else 'k'
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        WoodenBoard(modifier, flipped, showCoordinates) {
            repeat(8) { row ->
                val movingRow = moving?.last?.from?.get(1) == squareAt(row, 0, flipped)[1]
                Row(Modifier.weight(1f).zIndex(if (movingRow) 1f else 0f)) {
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
                            else -> Color.Transparent
                        }
                        val destination = moving?.destinations?.get(square)
                        Box(Modifier.weight(1f).fillMaxHeight().background(color)
                            .zIndex(if (destination != null) 1f else 0f)
                            .clickable(enabled = !state.isFinished) { onSquare(square) }
                            .semantics {
                                contentDescription = description
                                this.selected = selected == square
                            }, contentAlignment = Alignment.Center) {
                            if (piece != null) {
                                if (moving == null || destination == null) PieceArt(piece)
                                else Box(Modifier.fillMaxSize().graphicsLayer {
                                    val direction = if (flipped) -1 else 1
                                    translationX = (destination[0] - square[0]) * size.width * moving.move * direction
                                    translationY = (square[1] - destination[1]) * size.height * moving.move * direction
                                }, contentAlignment = Alignment.Center) { PieceArt(piece) }
                            }
                            if (square in targets) {
                                Canvas(Modifier.fillMaxSize()) {
                                    val radius = size.minDimension
                                    if (piece == null) drawCircle(
                                        if (light || highlighted) Color(0x99341907) else Color(0xC0FFD18B),
                                        radius * .14f
                                    )
                                    else drawCircle(ChessPrimary, radius * .45f,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(radius * .08f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
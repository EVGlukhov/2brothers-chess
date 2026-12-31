package com.evglukhov.twobrotherschess.ui.screens.online

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.chess.PlayerColor
import androidx.compose.runtime.LaunchedEffect
import com.evglukhov.twobrotherschess.data.online.OnlineStatus
import com.evglukhov.twobrotherschess.game.Decision
import com.evglukhov.twobrotherschess.ui.screens.board.BoardModel
import com.evglukhov.twobrotherschess.ui.screens.board.GameBoardScreen
import com.evglukhov.twobrotherschess.ui.screens.board.GameDialog
import com.evglukhov.twobrotherschess.ui.screens.board.rememberGameExit
import com.evglukhov.twobrotherschess.ui.screens.settings.LocalPlayerSettings
import com.evglukhov.twobrotherschess.ui.screens.settings.Preference
import com.evglukhov.twobrotherschess.ui.theme.ChessPrimary

/** Доска онлайн-партии: тот же экран, что и в локальной игре, с адаптером состояния сервера. */
@Composable
internal fun OnlineGameRoute(
    viewModel: OnlineGameViewModel,
    boardModel: BoardModel?,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsState()
    val prefs = LocalPlayerSettings.current?.prefs ?: return
    val board = state.state
    val config = state.config
    var leaveRequested by remember { mutableStateOf(false) }
    val exit = rememberGameExit(viewModel)

    if (board == null || config == null) {
        LaunchedEffect(Unit) {
            if (!exit.exiting) onExit()
        }
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = ChessPrimary)
        }
        return
    }

    // Выход из активной партии — это сдача на сервере, затем закрытие сессии.
    // GameExit исключает двойное нажатие и даёт диалогу закрыться до ухода с экрана.
    val close = {
        exit.request {
            viewModel.closeBoard()
            onExit()
        }
    }
    LaunchedEffect(state.left) {
        if (state.left) close()
    }
    val leave: () -> Unit = {
        if (!viewModel.uiState.value.leaving && !exit.exiting) {
            leaveRequested = false
            viewModel.requestLeave()
        }
    }
    BackHandler(enabled = !exit.exiting) { if (!state.leaving) leaveRequested = true }

    val offline = state.status == OnlineStatus.Disconnected || state.status == OnlineStatus.Reconnecting
    val blocked = state.leaving || state.pending || state.offer != null ||
        state.opponentLeft || offline || state.finished

    GameBoardScreen(
        exiting = exit.exiting,
        state = board,
        config = config,
        profile = prefs,
        clock = { viewModel.clock.value },
        paused = false,
        onPause = { leaveRequested = true },
        rotate = false,
        showMoves = prefs[Preference.Legal] == 1,
        showCoordinates = prefs[Preference.Coordinates] == 1,
        showLast = prefs[Preference.Highlight] == 1,
        confirmMoves = prefs[Preference.Confirm] == 1,
        onMove = viewModel::move,
        onUndo = {},
        undoEnabled = false,
        boardModel = boardModel,
        onBack = leave,
        modifier = modifier,
        boardAngle = prefs[Preference.BoardAngle],
        blackAtBottom = state.color == PlayerColor.BLACK,
        swapped = state.color == PlayerColor.BLACK,
        previous = state.previous,
        preview = state.preview,
        onTransitionEnd = viewModel::animated,
        onNewGame = {},
        newGameEnabled = false,
        onRematch = viewModel::rematch,
        requestPause = {},
        pauseEnabled = false,
        increment = state.control.incrementSeconds,
        voice = null,
        peerDecision = { decision ->
            if (decision == Decision.AGREED_DRAW) viewModel.offerDraw() else viewModel.resign()
        },
        localSide = state.color,
        awaitingPeer = blocked && !state.finished,
    )

    val offer = state.offer
    when {
        exit.exiting -> Unit
        state.leaving -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = ChessPrimary)
        }
        state.leaveFailed -> GameDialog(
            title = stringResource(R.string.leave_title),
            prompt = stringResource(R.string.online_leave_failed),
            symbol = "!",
            primary = R.string.online_retry,
            accept = leave,
            secondary = R.string.game_close,
            alternate = close,
            dismiss = {},
        )
        leaveRequested -> GameDialog(
            title = stringResource(R.string.leave_title),
            prompt = stringResource(R.string.online_leave_note),
            symbol = "?",
            primary = R.string.leave_now,
            accept = leave,
            dismiss = { leaveRequested = false },
            secondary = R.string.game_back,
            alternate = { leaveRequested = false },
        )

        state.opponentLeft && !state.finished -> GameDialog(
            title = stringResource(R.string.online_opponent_left),
            prompt = stringResource(R.string.online_opponent_left_note),
            symbol = "!",
            primary = R.string.game_leave,
            accept = { leaveRequested = true },
            dismiss = {},
        )

        offer != null && !state.finished -> {
            val mine = offer.from == state.color
            if (mine) {
                // Автор отменяет своё предложение, а не отвечает за адресата.
                GameDialog(
                    title = stringResource(R.string.game_draw_offer),
                    prompt = stringResource(R.string.online_waiting_answer),
                    symbol = "…",
                    primary = R.string.game_back,
                    accept = { viewModel.cancelDraw() },
                    dismiss = { viewModel.cancelDraw() },
                )
            } else {
                GameDialog(
                    title = stringResource(R.string.game_draw_offer),
                    prompt = stringResource(R.string.online_draw_prompt),
                    symbol = "?",
                    primary = R.string.game_draw_accept,
                    accept = { viewModel.answerDraw(true) },
                    dismiss = { viewModel.answerDraw(false) },
                    secondary = R.string.game_draw_decline,
                    alternate = { viewModel.answerDraw(false) },
                )
            }
        }

        offline && !state.finished -> GameDialog(
            title = stringResource(R.string.online_reconnecting),
            prompt = stringResource(R.string.online_waiting_answer),
            symbol = "!",
            primary = R.string.game_leave,
            accept = leave,
            dismiss = {},
            secondary = R.string.game_back,
            alternate = { leaveRequested = false },
        )
    }
}

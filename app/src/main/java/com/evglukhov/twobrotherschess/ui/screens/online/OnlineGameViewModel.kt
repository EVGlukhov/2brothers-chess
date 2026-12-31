package com.evglukhov.twobrotherschess.ui.screens.online

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.data.online.OnlineRuntime
import com.evglukhov.twobrotherschess.data.online.OnlineStatus
import com.evglukhov.twobrotherschess.game.ClockReading
import com.evglukhov.twobrotherschess.game.Decision
import com.evglukhov.twobrotherschess.game.GameConfig
import com.evglukhov.twobrotherschess.game.GameSession
import com.evglukhov.twobrotherschess.game.GameState
import com.evglukhov.twobrotherschess.game.MoveRequest
import com.evglukhov.twobrotherschess.protocol.ClockState
import com.evglukhov.twobrotherschess.protocol.ClientMessage
import com.evglukhov.twobrotherschess.protocol.DrawOffer
import com.evglukhov.twobrotherschess.protocol.EndReason
import com.evglukhov.twobrotherschess.protocol.GameResult
import com.evglukhov.twobrotherschess.protocol.RejectionCode
import com.evglukhov.twobrotherschess.protocol.ResultSide
import com.evglukhov.twobrotherschess.protocol.ServerEvent
import com.evglukhov.twobrotherschess.protocol.TimeControl
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withTimeoutOrNull
import com.evglukhov.twobrotherschess.protocol.ErrorCode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.mutableStateOf
import com.evglukhov.twobrotherschess.chess.ChesslibEngine

private const val LEAVE_TIMEOUT_MS = 5_000L

data class OnlineGameUiState(
    val gameId: String = "",
    val round: Int = 0,
    val revision: Int = 0,
    val color: PlayerColor = PlayerColor.WHITE,
    val opponent: String = "",
    val control: TimeControl = TimeControl.NONE,
    val config: GameConfig? = null,
    val state: GameState? = null,
    val previous: GameState? = null,
    val preview: GameState? = null,
    val offer: DrawOffer? = null,
    val result: GameResult? = null,
    val pending: Boolean = false,
    val rematchRequested: Boolean = false,
    val opponentLeft: Boolean = false,
    val left: Boolean = false,
    val leaving: Boolean = false,
    val leaveFailed: Boolean = false,
    val status: OnlineStatus = OnlineStatus.Disconnected,
    val error: String? = null,
) {
    val finished: Boolean get() = result != null
}

/**
 * Состояние партии для экрана доски. Хранит подтверждённую GameSession и применяет
 * принятые ходы инкрементально, без восстановления всей истории. Позицию меняет
 * только сервер; локально существует лишь предварительный ход.
 */
class OnlineGameViewModel : ViewModel() {
    private val client = OnlineRuntime.client
    private val _uiState = MutableStateFlow(OnlineGameUiState())
    val uiState: StateFlow<OnlineGameUiState> = _uiState

    val clock = mutableStateOf<ClockReading?>(null)
    private var pendingId: String? = null

    /** Подтверждённая партия: ходы применяются к ней инкрементально. */
    private var session: GameSession? = null
    private var clockBase: ClockReading? = null
    private var clockTurn: PlayerColor = PlayerColor.WHITE
    private var clockAt: Long = 0
    private var clockActive: Boolean = false

    init {
        viewModelScope.launch { client.status.collect { status -> _uiState.update { it.copy(status = status) } } }
        viewModelScope.launch { client.events.collect { event -> onEvent(event) } }
        viewModelScope.launch {
            uiState.map { it.control.hasClock && !it.finished }.distinctUntilChanged().collectLatest { ticking ->
                while (ticking) {
                    delay(100)
                    clock.value = reading()
                }
            }
        }
    }

    fun move(uci: String) {
        val state = _uiState.value
        val current = state.state ?: return
        if (session == null) return sync()
        if (state.pending || state.finished || current.isFinished) return
        if (current.position.turn != state.color) return
        val config = state.config ?: return
        val simulation = GameSession(config, ChesslibEngine(current.position.fen, config.drawPolicy))
        if (simulation.submit(MoveRequest(state.color, 0, uci)) != null) return
        val preview = simulation.state.copy(
            moves = current.moves + simulation.state.moves,
            capturesByPly = current.capturesByPly + simulation.state.capturesByPly,
        )
        val commandId = nextCommand()
        val command = ClientMessage.Move(state.gameId, state.round, state.revision, current.ply, commandId, uci)
        if (!client.send(command)) {
            _uiState.update { it.copy(error = "Нет связи с сервером", preview = null) }
            return
        }
        pendingId = commandId
        _uiState.update { it.copy(previous = current, preview = preview, pending = true, error = null) }
    }

    fun offerDraw() {
        val state = _uiState.value
        if (state.finished || state.offer != null) return
        sendOrError(ClientMessage.OfferDraw(state.gameId, state.round, nextCommand()))
    }

    fun answerDraw(accept: Boolean) {
        val state = _uiState.value
        if (state.offer == null) return
        sendOrError(ClientMessage.AnswerDraw(state.gameId, state.round, nextCommand(), accept))
    }

    /** Автор предложения может отменить его до ответа соперника. */
    fun cancelDraw() {
        val state = _uiState.value
        val offer = state.offer ?: return
        if (offer.from != state.color) return
        sendOrError(ClientMessage.CancelDraw(state.gameId, state.round, nextCommand()))
    }

    fun resign() {
        val state = _uiState.value
        if (state.finished) return
        sendOrError(ClientMessage.Resign(state.gameId, state.round, nextCommand()))
    }

    /** Выход из партии: сервер трактует его как сдачу в активной игре. */
    private var leaveCommand: ClientMessage.LeaveGame? = null

    fun requestLeave() {
        if (!_uiState.value.leaving) viewModelScope.launch { leave() }
    }

    internal suspend fun leave(): Boolean {
        val state = _uiState.value
        if (state.left) return true
        val command = leaveCommand?.takeIf { it.gameId == state.gameId && it.round == state.round }
            ?: ClientMessage.LeaveGame(state.gameId, state.round, nextCommand())
        leaveCommand = command
        _uiState.update { it.copy(leaving = true, leaveFailed = false) }
        val confirmed = client.send(command) && withTimeoutOrNull(LEAVE_TIMEOUT_MS) {
            uiState.first { it.left || it.leaveFailed }.left
        } == true
        _uiState.update { it.copy(leaving = false, leaveFailed = !confirmed) }
        return confirmed
    }

    fun closeBoard() {
        client.disconnect()
        session = null
        pendingId = null
        leaveCommand = null
        clockBase = null
        clock.value = null
        _uiState.value = OnlineGameUiState()
    }

    fun rematch() {
        val state = _uiState.value
        if (!state.finished || state.rematchRequested) return
        val sent = client.send(ClientMessage.Rematch(state.gameId, state.round, nextCommand()))
        _uiState.update { it.copy(rematchRequested = sent) }
    }

    fun sync() {
        val state = _uiState.value
        if (state.gameId.isNotBlank()) client.send(ClientMessage.SyncRequest(state.gameId))
    }

    fun animated() = _uiState.update { it.copy(previous = null) }

    fun clearError() = _uiState.update { it.copy(error = null) }

    private fun sendOrError(message: ClientMessage) {
        if (!client.send(message)) _uiState.update { it.copy(error = "Нет связи с сервером") }
    }

    private fun nextCommand(): String = UUID.randomUUID().toString()

    internal suspend fun onEvent(event: ServerEvent) {
        when (event) {
            is ServerEvent.GameStarted -> onStarted(event)
            is ServerEvent.MoveAccepted -> onAccepted(event)
            is ServerEvent.MoveRejected -> onRejected(event)
            is ServerEvent.Snapshot -> onSnapshot(event)
            is ServerEvent.GameOver -> if (current(event.gameId, event.round, event.revision)) onGameOver(event)
            is ServerEvent.Clock -> if (current(event.gameId, event.round, event.revision)) setClock(event.clocks)
            else -> onNotice(event)
        }
    }

    private fun current(id: String, round: Int, revision: Int) = _uiState.value.let {
        id == it.gameId && round == it.round && revision >= it.revision
    }

    private fun onNotice(event: ServerEvent) {
        when (event) {
            is ServerEvent.DrawOffered -> _uiState.update {
                it.copy(offer = DrawOffer(event.from, opposite(event.from)), revision = event.revision)
            }

            is ServerEvent.DrawOfferClosed -> _uiState.update { it.copy(offer = null, revision = event.revision) }
            is ServerEvent.GameLeft -> _uiState.update {
                if (event.gameId == it.gameId && event.round == it.round) it.copy(left = true) else it
            }
            is ServerEvent.OpponentLeft -> _uiState.update { it.copy(opponentLeft = true) }
            is ServerEvent.OpponentReturned -> _uiState.update { it.copy(opponentLeft = false) }
            is ServerEvent.Failure -> onFailure(event)
            else -> Unit
        }
    }

    private fun onFailure(event: ServerEvent.Failure) {
        _uiState.update {
            val gone = event.code == ErrorCode.GAME_NOT_FOUND && it.gameId.isNotBlank() &&
                (event.gameId == null || event.gameId == it.gameId)
            it.copy(error = event.reason, pending = false, preview = null, previous = null,
                left = it.left || gone, leaveFailed = it.leaving && !gone)
        }
    }

    private fun onStarted(event: ServerEvent.GameStarted) {
        val old = _uiState.value
        if (event.gameId == old.gameId && event.round <= old.round) return
        val myName = client.playerName
        val whiteName = if (event.color == PlayerColor.WHITE) myName else event.opponent.name
        val blackName = if (event.color == PlayerColor.BLACK) myName else event.opponent.name
        val config = GameConfig(whiteName, blackName, event.control.minutes)
        val fresh = GameSession(config)
        session = fresh
        pendingId = null
        _uiState.value = OnlineGameUiState(
            gameId = event.gameId,
            round = event.round,
            revision = event.revision,
            color = event.color,
            opponent = event.opponent.name,
            control = event.control,
            config = config,
            state = fresh.state,
            status = _uiState.value.status,
        )
        clockBase = null
        clock.value = null
        clockActive = false
    }

    private fun onAccepted(event: ServerEvent.MoveAccepted) {
        val state = _uiState.value
        if (event.gameId != state.gameId || event.round != state.round || state.left) return
        val current = session ?: return sync()
        val before = current.state
        if (event.ply < before.ply) {
            if (before.moves.getOrNull(event.ply)?.uci != event.uci) sync()
            return
        }
        if (event.ply != before.ply || event.revision < state.revision) return sync()
        val request = MoveRequest(before.position.turn, event.ply, event.uci)
        if (current.submit(request) != null || current.state.position.fen != event.fen) {
            session = null
            sync()
            return
        }
        val predicted = pendingId == event.commandId && state.preview?.position?.fen == event.fen
        pendingId = null
        _uiState.update {
            it.copy(
                state = current.state,
                offer = null,
                previous = if (predicted) it.previous else before,
                preview = null,
                pending = false,
                revision = event.revision,
                error = null,
            )
        }
        setClock(event.clocks)
    }

    private fun onRejected(event: ServerEvent.MoveRejected) {
        val state = _uiState.value
        if (event.gameId != state.gameId || event.round != state.round || event.commandId != pendingId) return
        pendingId = null
        _uiState.update {
            it.copy(
                preview = null,
                pending = false,
                revision = event.revision,
                previous = null,
                error = rejectionText(event.code),
            )
        }
        if (event.code == RejectionCode.STALE_REVISION) client.send(ClientMessage.SyncRequest(event.gameId))
    }

    private suspend fun onSnapshot(event: ServerEvent.Snapshot) {
        val myId = event.players.entries.firstOrNull { it.value.playerId == client.currentPlayerId }?.key
        val white = event.players[PlayerColor.WHITE]?.name ?: "White"
        val black = event.players[PlayerColor.BLACK]?.name ?: "Black"
        val config = GameConfig(white, black, event.control.minutes)
        val old = _uiState.value
        if (old.gameId == event.gameId && !currentSnapshot(old, event)) return
        val restoredSession = withContext(Dispatchers.Default) {
            runCatching { GameSession.restore(config, event.moves) }.getOrNull()
        }
        if (_uiState.value.gameId == old.gameId) {
            if (restoredSession == null || restoredSession.state.position.fen != event.fen) {
                _uiState.update { it.copy(error = "Не удалось восстановить позицию") }
            } else {
                installSnapshot(event, restoredSession, myId ?: old.color)
            }
        }
    }

    private fun currentSnapshot(old: OnlineGameUiState, event: ServerEvent.Snapshot) =
        old.round < event.round || old.round == event.round && old.revision <= event.revision

    private fun installSnapshot(event: ServerEvent.Snapshot, restoredSession: GameSession, color: PlayerColor) {
        val config = restoredSession.config
        session = restoredSession
        pendingId = null
        val opponent = event.players[opposite(color)]?.name ?: ""
        _uiState.update {
            it.copy(
                gameId = event.gameId,
                round = event.round,
                revision = event.revision,
                color = color,
                opponent = opponent,
                control = event.control,
                config = config,
                state = restoredSession.state.let { base ->
                    event.result?.let { result -> applyResult(base, result) } ?: base
                },
                previous = null,
                preview = null,
                pending = false,
                offer = event.offer,
                opponentLeft = false,
                result = event.result,
                rematchRequested = false,
                error = null,
            )
        }
        setClock(event.clocks)
    }

    private fun onGameOver(event: ServerEvent.GameOver) {
        val current = _uiState.value
        _uiState.update { state ->
            val base = state.state ?: return@update state.copy(result = event.result, revision = event.revision)
            state.copy(
                state = applyResult(base, event.result),
                result = event.result,
                revision = event.revision,
                round = event.round,
                preview = null,
                pending = false,
                offer = null,
            )
        }
        clock.value = reading()
        clockBase = clock.value
        clockActive = false
    }

    private fun applyResult(state: GameState, result: GameResult): GameState = when (result.reason) {
        EndReason.RESIGNATION, EndReason.DISCONNECTION -> state.copy(
            decision = Decision.RESIGNATION,
            resigned = loser(result),
        )

        EndReason.AGREED_DRAW -> state.copy(decision = Decision.AGREED_DRAW)
        EndReason.TIMEOUT -> state.copy(timedOut = loser(result))
        else -> state
    }

    private fun loser(result: GameResult): PlayerColor? = when (result.side) {
        ResultSide.WHITE -> PlayerColor.BLACK
        ResultSide.BLACK -> PlayerColor.WHITE
        ResultSide.DRAW -> null
    }

    private fun setClock(clocks: ClockState) {
        // Без контроля часов отсчёт не показываем.
        if (!_uiState.value.control.hasClock) {
            clockBase = null
            clockActive = false
            clock.value = null
            return
        }
        clockBase = ClockReading(clocks.whiteMs, clocks.blackMs)
        clockTurn = clocks.turn
        clockAt = SystemClock.elapsedRealtime()
        clockActive = _uiState.value.state?.isFinished != true && _uiState.value.result == null
        clock.value = reading()
    }

    private fun reading(): ClockReading? {
        val base = clockBase ?: return null
        if (!clockActive) return base
        val elapsed = (SystemClock.elapsedRealtime() - clockAt).coerceAtLeast(0)
        return base.withTime(clockTurn, (base[clockTurn] - elapsed).coerceAtLeast(0))
    }

    private fun opposite(color: PlayerColor): PlayerColor =
        if (color == PlayerColor.WHITE) PlayerColor.BLACK else PlayerColor.WHITE

    private fun rejectionText(code: RejectionCode): String = when (code) {
        RejectionCode.STALE_REVISION -> "Позиция устарела, синхронизация…"
        RejectionCode.WRONG_TURN -> "Сейчас не ваш ход"
        RejectionCode.ILLEGAL_MOVE -> "Ход недоступен"
        RejectionCode.FINISHED -> "Партия завершена"
        RejectionCode.OUT_OF_ORDER -> "Команда устарела"
        RejectionCode.DUPLICATE_COMMAND -> "Повтор команды"
        RejectionCode.NOT_PARTICIPANT -> "Вы не участник партии"
        RejectionCode.BAD_REQUEST -> "Некорректная команда"
        RejectionCode.GAME_NOT_FOUND -> "Матч не найден"
    }
}

package com.evglukhov.twobrotherschess.multiplayer

import com.evglukhov.twobrotherschess.chess.Ending
import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.game.ChessClock
import com.evglukhov.twobrotherschess.game.Decision
import com.evglukhov.twobrotherschess.game.GameConfig
import com.evglukhov.twobrotherschess.game.GameSession
import com.evglukhov.twobrotherschess.game.GameState
import com.evglukhov.twobrotherschess.game.MoveRequest
import com.evglukhov.twobrotherschess.game.Rejection
import com.evglukhov.twobrotherschess.protocol.ClockState
import com.evglukhov.twobrotherschess.protocol.ClientMessage
import com.evglukhov.twobrotherschess.protocol.DrawOffer
import com.evglukhov.twobrotherschess.protocol.EndReason
import com.evglukhov.twobrotherschess.protocol.ErrorCode
import com.evglukhov.twobrotherschess.protocol.GameResult
import com.evglukhov.twobrotherschess.protocol.PlayerInfo
import com.evglukhov.twobrotherschess.protocol.RejectionCode
import com.evglukhov.twobrotherschess.protocol.ResultSide
import com.evglukhov.twobrotherschess.protocol.ServerEvent
import com.evglukhov.twobrotherschess.protocol.TimeControl

/** Ключ повтора: раунд, игрок и идентификатор команды. */
private data class CommandKey(val round: Int, val playerId: String, val commandId: String)

private class Cached(val message: ClientMessage?, val events: List<ServerEvent>)

/**
 * Единственный объект, который изменяет подтверждённую партию матча.
 * Владеет цветами, раундом, ревизией, GameSession, ChessClock, предложениями
 * и результатами недавних команд. Не знает о сокетах и Android.
 *
 * Возвращает плоский список событий. Адресата выбирает MatchLoop: отказ, ошибка,
 * снимок и подтверждение выхода уходят только инициатору.
 */
class MatchController(
    val gameId: String,
    players: Map<PlayerColor, PlayerInfo>,
    val control: TimeControl,
    private val clock: MonotonicClock,
    private val config: OnlineConfig = OnlineConfig(),
) {
    private val roster = players.toMutableMap()
    private var session = newSession()
    private var chessClock = control.minutes?.let { ChessClock(it, control.incrementSeconds) }
    private var drawOffer: DrawOffer? = null
    private val rematchVotes = mutableSetOf<PlayerColor>()
    private val disconnectedAt = mutableMapOf<PlayerColor, Long>()
    private val leftPlayers = mutableSetOf<PlayerColor>()
    private val recent = object : LinkedHashMap<CommandKey, Cached>(16, 0.75f, false) {
        override fun removeEldestEntry(eldest: Map.Entry<CommandKey, Cached>) = size > config.recentCommands
    }

    var round = 0
        private set
    var revision = 0
        private set

    /** Ближайший таймер часов. MatchLoop перепланирует его после каждого события. */
    var deadline: Deadline? = null
        private set

    /** Момент завершения партии для срока хранения реванша. */
    var finishedAt: Long? = null
        private set

    /** Срок ожидания возврата игрока после обрыва. */
    val resumeWindowMs: Long get() = config.resumeWindowMs

    val finished: Boolean get() = session.state.isFinished

    fun sideOf(playerId: String): PlayerColor? = roster.entries.firstOrNull { it.value.playerId == playerId }?.key

    fun playerId(side: PlayerColor): String = roster.getValue(side).playerId

    fun players(): Map<PlayerColor, PlayerInfo> = roster.toMap()

    fun opponentOf(side: PlayerColor): PlayerColor = if (side == PlayerColor.WHITE) PlayerColor.BLACK else PlayerColor.WHITE

    fun isDisconnected(side: PlayerColor): Boolean = disconnectedAt.containsKey(side)

    /** Старт матча: стороны назначены, часы запущены у белых. */
    fun begin(now: Long = clock.now()): List<ServerEvent> {
        chessClock?.resume(PlayerColor.WHITE, now)
        deadline = deadlineFor(PlayerColor.WHITE, now)
        return startedEvents(now)
    }

    fun apply(message: ClientMessage, actor: String, receivedAt: Long = clock.now()): List<ServerEvent> {
        val side = sideOf(actor)
            ?: return listOf(failure(ErrorCode.NOT_PARTICIPANT, "игрок не участник матча"))
        return when (message) {
            is ClientMessage.Move -> onMove(message, side, receivedAt)
            is ClientMessage.Resign -> onDecision(message.round, message.commandId, side, receivedAt) {
                session.finish(Decision.RESIGNATION, side)
            }

            is ClientMessage.OfferDraw -> onOfferDraw(message, side)
            is ClientMessage.AnswerDraw -> onAnswerDraw(message, side, receivedAt)
            is ClientMessage.CancelDraw -> onCancelDraw(message, side)
            is ClientMessage.Rematch -> onRematch(message, side, receivedAt)
            is ClientMessage.LeaveGame -> onLeave(message, side, receivedAt)
            is ClientMessage.SyncRequest -> if (message.gameId == gameId) listOf(snapshot()) else wrongGame()
            else -> listOf(failure(ErrorCode.BAD_REQUEST, "команда не поддерживается в матче"))
        }
    }

    /** Задачи таймеров, которые нужно запланировать. MatchLoop берёт ближайшую. */
    fun timers(now: Long): List<MatchTimer> = buildList {
        if (!finished) {
            deadline?.let { add(MatchTimer(TimerKind.CLOCK, it.round, it.side, it.atMs)) }
            val bothExpired = disconnectedAt.size == roster.size &&
                disconnectedAt.values.all { now - it >= config.resumeWindowMs }
            if (!bothExpired) disconnectedAt.forEach { (side, at) ->
                add(MatchTimer(TimerKind.RESUME, round, side, at + config.resumeWindowMs))
            }
        }
        releaseAt(now)?.let { add(MatchTimer(TimerKind.RELEASE, round, null, it)) }
    }

    /** Срабатывание таймера. Повторное и запоздалое срабатывание не меняет состояние. */
    fun onTimer(timer: MatchTimer, now: Long = clock.now()): List<ServerEvent> = when (timer.kind) {
        TimerKind.CLOCK ->
            if (timer.round == round && timer.side == session.state.position.turn) tick(now) else emptyList()

        TimerKind.RESUME ->
            if (timer.round == round && timer.side != null) resumeWindowExpired(timer.side, now) else emptyList()

        TimerKind.RELEASE -> emptyList()
    }

    /** Пора освобождать матч: истёк срок реванша, оба вышли или оба давно отсутствуют. */
    fun shouldRelease(now: Long = clock.now()): Boolean {
        if (leftPlayers.size == roster.size) return true
        val finishedAt = finishedAt
        val rematchExpired = finished && finishedAt != null && now - finishedAt >= config.rematchWindowMs
        if (rematchExpired) return true
        val abandoned = if (disconnectedAt.size == roster.size) {
            now - disconnectedAt.values.max() >= config.abandonedMatchMs
        } else {
            false
        }
        return abandoned
    }

    /** Срабатывание таймера часов. Решение об окончании принимает только этот объект. */
    fun tick(now: Long = clock.now()): List<ServerEvent> {
        if (finished) return emptyList()
        val remaining = chessClock?.read(now) ?: return emptyList()
        if (remaining[session.state.position.turn] > 0) return emptyList()
        return expire(session.state.position.turn, now)
    }

    /** Повторное отключение того же игрока не продлевает срок возврата. */
    fun disconnected(side: PlayerColor, now: Long = clock.now()): List<ServerEvent> {
        if (finished) return emptyList()
        if (disconnectedAt.containsKey(side)) return emptyList()
        disconnectedAt[side] = now
        return listOf(ServerEvent.OpponentLeft(gameId, (config.resumeWindowMs / MILLIS_PER_SECOND).toInt()))
    }

    fun reconnected(side: PlayerColor, now: Long = clock.now()): List<ServerEvent> {
        disconnectedAt.remove(side) ?: return emptyList()
        return listOf(ServerEvent.OpponentReturned(gameId, revision))
    }

    /**
     * Истёк срок возврата игрока. Если срок возврата второго тоже истёк,
     * решение не принимаем: матч переходит в ожидание очистки по сроку хранения.
     */
    fun resumeWindowExpired(side: PlayerColor, now: Long = clock.now()): List<ServerEvent> {
        if (finished) return emptyList()
        val at = disconnectedAt[side] ?: return emptyList()
        if (now - at < config.resumeWindowMs) return emptyList()
        val other = opponentOf(side)
        val otherAt = disconnectedAt[other]
        if (otherAt != null && now - otherAt >= config.resumeWindowMs) return emptyList()
        session.finish(Decision.RESIGNATION, side)
        revision++
        deadline = null
        return gameOverEvents(now, EndReason.DISCONNECTION)
    }

    fun snapshot(): ServerEvent.Snapshot {
        val state = session.state
        return ServerEvent.Snapshot(
            gameId = gameId,
            round = round,
            revision = revision,
            fen = state.position.fen,
            moves = state.moves.map { it.uci },
            clocks = clockState(clock.now()),
            players = roster.toMap(),
            control = control,
            offer = drawOffer,
            result = resultOf(state),
        )
    }

    // --- Команды --------------------------------------------------------------------------------

    private fun onMove(message: ClientMessage.Move, side: PlayerColor, now: Long): List<ServerEvent> {
        val key = CommandKey(message.round, playerId(side), message.commandId)
        recent[key]?.let { cached ->
            return if (cached.message == message) cached.events
            else listOf(rejected(message, RejectionCode.DUPLICATE_COMMAND))
        }
        if (message.gameId != gameId) return wrongGame()
        if (message.round != round) return listOf(rejected(message, RejectionCode.OUT_OF_ORDER))
        if (message.expectedRevision != revision) return listOf(rejected(message, RejectionCode.STALE_REVISION))
        if (finished) return listOf(rejected(message, RejectionCode.FINISHED))
        if (message.ply != session.state.ply) return listOf(rejected(message, RejectionCode.OUT_OF_ORDER))
        if (side != session.state.position.turn) return listOf(rejected(message, RejectionCode.WRONG_TURN))

        // Ход с оставшейся миллисекундой принимается, при нуле выигрывает истечение времени.
        val remaining = chessClock?.read(now)
        if (remaining != null && remaining[side] <= 0) return expire(side, now)

        val rejection = session.submit(MoveRequest(side, message.ply, message.uci))
        if (rejection != null) return listOf(rejected(message, rejection.code))

        // Добавка и новый таймер только для принятого хода.
        chessClock?.let { running ->
            running.moved(side, now)
            val next = opponentOf(side)
            if (!finished) running.resume(next, now)
        }
        revision++
        drawOffer = null
        deadline = if (finished) null else deadlineFor(opponentOf(side), now)
        val events = mutableListOf<ServerEvent>(accepted(message, now))
        if (finished) events += gameOverEvents(now)
        recent[key] = Cached(message, events)
        return events
    }

    private inline fun onDecision(
        round: Int,
        commandId: String,
        side: PlayerColor,
        now: Long,
        action: () -> Boolean,
    ): List<ServerEvent> {
        val key = CommandKey(round, playerId(side), commandId)
        recent[key]?.let { return it.events }
        if (round != this.round) return listOf(failure(ErrorCode.BAD_REQUEST, "команда из другого раунда"))
        if (!action()) return listOf(failure(ErrorCode.BAD_REQUEST, "решение уже принято"))
        revision++
        deadline = null
        drawOffer = null
        val events = gameOverEvents(now)
        recent[key] = Cached(null, events)
        return events
    }

    private fun onOfferDraw(message: ClientMessage.OfferDraw, side: PlayerColor): List<ServerEvent> {
        if (message.gameId != gameId) return wrongGame()
        if (message.round != round) return listOf(failure(ErrorCode.BAD_REQUEST, "команда из другого раунда"))
        if (finished || drawOffer != null) return listOf(failure(ErrorCode.BAD_REQUEST, "предложение ничьей недоступно"))
        drawOffer = DrawOffer(side, opponentOf(side))
        revision++
        return listOf(ServerEvent.DrawOffered(gameId, round, revision, side))
    }

    private fun onAnswerDraw(message: ClientMessage.AnswerDraw, side: PlayerColor, now: Long): List<ServerEvent> {
        if (message.gameId != gameId) return wrongGame()
        if (message.round != round) return listOf(failure(ErrorCode.BAD_REQUEST, "команда из другого раунда"))
        val offer = drawOffer ?: return listOf(failure(ErrorCode.BAD_REQUEST, "предложения ничьей нет"))
        if (side != offer.to) return listOf(failure(ErrorCode.BAD_REQUEST, "предложение адресовано другому"))
        drawOffer = null
        revision++
        if (!message.accept) return listOf(ServerEvent.DrawOfferClosed(gameId, round, revision))
        session.finish(Decision.AGREED_DRAW, side)
        deadline = null
        return gameOverEvents(now)
    }

    private fun onCancelDraw(message: ClientMessage.CancelDraw, side: PlayerColor): List<ServerEvent> {
        if (message.gameId != gameId) return wrongGame()
        if (message.round != round) return listOf(failure(ErrorCode.BAD_REQUEST, "команда из другого раунда"))
        val offer = drawOffer
        if (offer == null) return listOf(failure(ErrorCode.BAD_REQUEST, "предложения ничьей нет"))
        if (offer.from != side) return listOf(failure(ErrorCode.BAD_REQUEST, "отменить можно только своё предложение"))
        drawOffer = null
        revision++
        return listOf(ServerEvent.DrawOfferClosed(gameId, round, revision))
    }

    private fun onRematch(message: ClientMessage.Rematch, side: PlayerColor, now: Long): List<ServerEvent> {
        if (message.gameId != gameId) return wrongGame()
        val key = CommandKey(message.round, playerId(side), message.commandId)
        recent[key]?.let { return it.events }
        if (message.round != round) return listOf(failure(ErrorCode.BAD_REQUEST, "команда из другого раунда"))
        if (!finished) return listOf(failure(ErrorCode.BAD_REQUEST, "реванш доступен после завершения"))
        if (leftPlayers.isNotEmpty()) return listOf(failure(ErrorCode.BAD_REQUEST, "соперник вышел"))
        rematchVotes += side
        if (rematchVotes.size < roster.size) {
            recent[key] = Cached(message, emptyList())
            return emptyList()
        }
        val events = newRound(now)
        recent[key] = Cached(message, events)
        return events
    }

    /**
     * Явный выход. В активной партии это сдача, после завершения — только закрытие
     * возможности реванша. Повтор команды безопасен.
     */
    private fun onLeave(message: ClientMessage.LeaveGame, side: PlayerColor, now: Long): List<ServerEvent> {
        if (message.gameId != gameId) return wrongGame()
        val key = CommandKey(message.round, playerId(side), message.commandId)
        recent[key]?.let { return it.events }
        if (message.round != round) return listOf(failure(ErrorCode.BAD_REQUEST, "команда из другого раунда"))
        leftPlayers += side
        val events = if (finished) {
            listOf(ServerEvent.GameLeft(gameId, round))
        } else {
            session.finish(Decision.RESIGNATION, side)
            revision++
            deadline = null
            drawOffer = null
            gameOverEvents(now) + ServerEvent.GameLeft(gameId, round)
        }
        recent[key] = Cached(message, events)
        return events
    }

    /** Реванш: новый раунд, смена сторон, новые часы и GameSession. */
    private fun newRound(now: Long): List<ServerEvent> {
        round++
        revision++
        val white = roster.getValue(PlayerColor.BLACK)
        val black = roster.getValue(PlayerColor.WHITE)
        roster[PlayerColor.WHITE] = white
        roster[PlayerColor.BLACK] = black
        session = newSession()
        chessClock = control.minutes?.let { ChessClock(it, control.incrementSeconds) }
        drawOffer = null
        rematchVotes.clear()
        disconnectedAt.clear()
        leftPlayers.clear()
        finishedAt = null
        recent.clear()
        return begin(now)
    }

    // --- Завершение ------------------------------------------------------------------------------

    private fun expire(side: PlayerColor, now: Long): List<ServerEvent> {
        session.expire()
        revision++
        deadline = null
        return gameOverEvents(now)
    }

    private fun gameOverEvents(now: Long, override: EndReason? = null): List<ServerEvent> {
        val state = session.state
        val result = resultOf(state, override) ?: return emptyList()
        if (finishedAt == null) finishedAt = now
        return listOf(ServerEvent.GameOver(gameId, round, revision, result, state.position.fen), clockEvent(now))
    }

    private fun resultOf(state: GameState, override: EndReason? = null): GameResult? {
        if (!state.isFinished) return null
        val reason = override ?: when {
            state.decision == Decision.RESIGNATION -> EndReason.RESIGNATION
            state.timedOut != null -> EndReason.TIMEOUT
            state.decision == Decision.AGREED_DRAW -> EndReason.AGREED_DRAW
            state.ending != null -> endingReason(state.ending!!)
            else -> return null
        }
        val side = when (state.winner) {
            PlayerColor.WHITE -> ResultSide.WHITE
            PlayerColor.BLACK -> ResultSide.BLACK
            null -> ResultSide.DRAW
        }
        return GameResult(side, reason)
    }

    // --- Вспомогательные -------------------------------------------------------------------------

    private fun newSession() = GameSession(
        GameConfig(
            white = roster.getValue(PlayerColor.WHITE).name,
            black = roster.getValue(PlayerColor.BLACK).name,
            minutesPerPlayer = control.minutes,
        ),
    )

    private fun deadlineFor(side: PlayerColor, now: Long): Deadline? {
        val running = chessClock ?: return null
        val remaining = running.read(now)
        if (finished || remaining[side] <= 0) return null
        return Deadline(round, side, now + remaining[side])
    }

    private fun releaseAt(now: Long): Long? = when {
        leftPlayers.size == roster.size -> now
        finished && finishedAt != null -> finishedAt!! + config.rematchWindowMs
        disconnectedAt.size == roster.size -> disconnectedAt.values.max() + config.abandonedMatchMs
        else -> null
    }

    private fun clockState(now: Long): ClockState {
        val turn = session.state.position.turn
        val reading = chessClock?.read(now) ?: return ClockState(0, 0, turn)
        return ClockState(reading.whiteMs, reading.blackMs, turn)
    }

    private fun clockEvent(now: Long) = ServerEvent.Clock(gameId, round, revision, clockState(now))

    private fun accepted(message: ClientMessage.Move, now: Long) = ServerEvent.MoveAccepted(
        gameId = gameId,
        round = round,
        revision = revision,
        ply = message.ply,
        commandId = message.commandId,
        uci = message.uci,
        fen = session.state.position.fen,
        clocks = clockState(now),
    )

    private fun rejected(message: ClientMessage.Move, code: RejectionCode) =
        ServerEvent.MoveRejected(gameId, round, revision, message.commandId, code, session.state.position.fen)

    private fun startedEvents(now: Long): List<ServerEvent> =
        listOf(PlayerColor.WHITE, PlayerColor.BLACK).map { side ->
            ServerEvent.GameStarted(
                gameId = gameId,
                round = round,
                color = side,
                revision = revision,
                fen = session.state.position.fen,
                control = control,
                opponent = roster.getValue(opponentOf(side)),
            )
        } + clockEvent(now)

    private fun wrongGame() = listOf(failure(ErrorCode.GAME_NOT_FOUND, "матч не найден"))

    private fun failure(code: ErrorCode, reason: String) = ServerEvent.Failure(code, reason, gameId, revision)

    companion object {
        private const val MILLIS_PER_SECOND = 1_000L

        fun endingReason(ending: Ending): EndReason = when (ending) {
            Ending.CHECKMATE -> EndReason.CHECKMATE
            Ending.STALEMATE -> EndReason.STALEMATE
            Ending.INSUFFICIENT_MATERIAL -> EndReason.INSUFFICIENT_MATERIAL
            Ending.REPETITION -> EndReason.REPETITION
            Ending.FIFTY_MOVES -> EndReason.FIFTY_MOVES
            Ending.SEVENTY_FIVE_MOVES -> EndReason.SEVENTY_FIVE_MOVES
        }
    }
}

/** Причина отказа для клиента. Внутренние причины движка сюда не попадают. */
private val Rejection.code: RejectionCode
    get() = when (this) {
        Rejection.FINISHED -> RejectionCode.FINISHED
        Rejection.OUT_OF_ORDER -> RejectionCode.OUT_OF_ORDER
        Rejection.WRONG_TURN -> RejectionCode.WRONG_TURN
        Rejection.ILLEGAL_MOVE -> RejectionCode.ILLEGAL_MOVE
    }

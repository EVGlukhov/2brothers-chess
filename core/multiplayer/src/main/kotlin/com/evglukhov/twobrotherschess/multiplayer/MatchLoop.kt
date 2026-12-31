package com.evglukhov.twobrotherschess.multiplayer

import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.protocol.ClientMessage
import com.evglukhov.twobrotherschess.protocol.ServerEvent
import com.evglukhov.twobrotherschess.protocol.ServerEvent.Failure
import com.evglukhov.twobrotherschess.protocol.ServerEvent.GameLeft
import com.evglukhov.twobrotherschess.protocol.ServerEvent.MoveRejected
import com.evglukhov.twobrotherschess.protocol.ServerEvent.Snapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

private const val INPUT_CAPACITY = 64

/** События, которые обрабатывает один игровой цикл последовательно. */
sealed interface MatchInput {
    data object Begin : MatchInput

    data class Command(val message: ClientMessage, val actor: String, val at: Long) : MatchInput

    /** Срабатывание таймера матча. Раунд и сторона сверяются в контроллере. */
    data class Timer(val timer: MatchTimer) : MatchInput

    data class Disconnect(val side: PlayerColor) : MatchInput

    data class Reconnect(val side: PlayerColor) : MatchInput
}

/**
 * Один обработчик на матч. Очередь команд и задач таймера, вызов MatchController
 * и передача результатов в очереди отправки обоих подключений.
 *
 * Получатель определяется по идентификатору игрока из текущего состава матча,
 * поэтому смена сторон после реванша и замена сокета не путают адресатов.
 */
class MatchLoop(
    val gameId: String,
    private val controller: MatchController,
    private val sinkFor: (String) -> MatchSink?,
    private val scope: CoroutineScope,
    private val scheduler: Scheduler,
    private val clock: MonotonicClock,
    private val onRelease: (String) -> Unit = {},
    private val onDetach: (String) -> Unit = {},
) {
    private val input = Channel<MatchInput>(INPUT_CAPACITY)
    private var timerTask: Cancellable? = null
    private var closed = false

    fun start() {
        scope.launch {
            for (item in input) {
                handle(item)
                if (closed) break
            }
        }
    }

    /** Приостанавливает отправителя, если очередь матча переполнена. */
    suspend fun submit(item: MatchInput) {
        if (!closed) input.send(item)
    }

    /** Останавливает задачи и очередь ровно один раз. */
    fun close() {
        if (closed) return
        closed = true
        timerTask?.cancel()
        timerTask = null
        input.close()
    }

    fun sideOf(playerId: String): PlayerColor? = controller.sideOf(playerId)

    val finished: Boolean get() = controller.finished

    val round: Int get() = controller.round

    val revision: Int get() = controller.revision

    fun isDisconnected(side: PlayerColor): Boolean = controller.isDisconnected(side)

    /** Снимок подтверждённого состояния для восстановления после обрыва. */
    fun snapshot(): ServerEvent.Snapshot = controller.snapshot()

    private suspend fun handle(item: MatchInput) {
        when (item) {
            MatchInput.Begin -> publish(controller.begin(clock.now()))

            is MatchInput.Command -> {
                val events = controller.apply(item.message, item.actor, item.at)
                publish(events, initiator = item.actor)
                if (events.any { it is GameLeft }) onDetach(item.actor)
            }

            is MatchInput.Timer -> publish(controller.onTimer(item.timer, clock.now()))

            is MatchInput.Disconnect -> publish(controller.disconnected(item.side, clock.now()))

            is MatchInput.Reconnect -> {
                val playerId = controller.playerId(item.side)
                // Снимок читается в очереди матча, поэтому ход между чтением и подключением не теряется.
                publish(listOf(controller.snapshot()), initiator = playerId)
                publish(controller.reconnected(item.side, clock.now()))
            }
        }
        if (!closed && controller.shouldRelease(clock.now())) {
            close()
            onRelease(gameId)
            return
        }
        reschedule()
    }

    /**
     * Отказ, ошибка, снимок и подтверждение выхода уходят только инициатору.
     * Подтверждение хода, итог и события соперника видят оба игрока.
     * Отправка не ждёт ACK соперника.
     */
    private suspend fun publish(events: List<ServerEvent>, initiator: String? = null) {
        for (event in events) {
            val recipients = when (event) {
                is MoveRejected, is Failure, is Snapshot, is GameLeft -> listOfNotNull(initiator)
                // Каждый участник получает GameStarted со своим цветом.
                is ServerEvent.GameStarted -> listOf(controller.playerId(event.color))
                else -> listOf(controller.playerId(PlayerColor.WHITE), controller.playerId(PlayerColor.BLACK))
            }
            for (playerId in recipients) {
                val sink = sinkFor(playerId) ?: continue
                try {
                    sink.send(event)
                } catch (_: Exception) {
                    // Ошибка отправки не прерывает игровой цикл; состояние матча уже сохранено.
                }
            }
        }
    }

    /** Планирует ближайший таймер матча. Отменённая задача не срабатывает. */
    private fun reschedule() {
        timerTask?.cancel()
        timerTask = null
        if (closed) return
        val next = controller.timers(clock.now()).minByOrNull { it.atMs } ?: return
        val wait = (next.atMs - clock.now()).coerceAtLeast(0)
        timerTask = scheduler.schedule(wait) { submit(MatchInput.Timer(next)) }
    }
}

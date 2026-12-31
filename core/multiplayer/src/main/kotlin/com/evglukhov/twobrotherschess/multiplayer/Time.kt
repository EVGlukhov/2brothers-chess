package com.evglukhov.twobrotherschess.multiplayer

import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.protocol.ServerEvent
import java.util.concurrent.atomic.AtomicLong

private const val MILLIS_PER_SECOND = 1_000L

/** Монотонные миллисекунды. Абсолютное время в матч не попадает. */
fun interface MonotonicClock {
    fun now(): Long
}

object SystemMonotonicClock : MonotonicClock {
    override fun now(): Long = System.nanoTime() / MILLIS_PER_SECOND
}

/**
 * Отменяемая задача таймера. Идентификатор раунда и стороны проверяет MatchController,
 * поэтому запоздалое срабатывание не влияет на новый раунд.
 */
data class Deadline(val round: Int, val side: PlayerColor, val atMs: Long)

/** Вид отложенной задачи матча. */
enum class TimerKind { CLOCK, RESUME, RELEASE }

/**
 * Задача таймера с идентификатором раунда. Запоздалое или отменённое срабатывание
 * сверяется с текущим состоянием матча и не влияет на новый раунд.
 */
data class MatchTimer(val kind: TimerKind, val round: Int, val side: PlayerColor? = null, val atMs: Long)

/** Очередь отправки одного подключения. Медленный клиент не блокирует игровой цикл. */
fun interface MatchSink {
    suspend fun send(event: ServerEvent)
}

/** Источник идентификаторов сущностей. Префиксы совпадают с примерами архитектуры. */
class IdGenerator(private val prefix: String) {
    private val counter = AtomicLong()

    fun next(): String = "$prefix${counter.incrementAndGet()}"
}

private const val MILLIS_PER_MINUTE = 60_000L

/** Настройки первой версии. Значения выбраны как предварительный согласованный вариант. */
data class OnlineConfig(
    /** Срок ожидания возврата игрока после обрыва связи. */
    val resumeWindowMs: Long = MILLIS_PER_MINUTE,
    /** Сколько результатов недавних команд помнит матч для повторов. */
    val recentCommands: Int = 64,
    /** Сколько ждём голос за реванш после завершения партии. */
    val rematchWindowMs: Long = 2 * MILLIS_PER_MINUTE,
    /** Сколько храним матч, если оба игрока отсутствуют. */
    val abandonedMatchMs: Long = 5 * MILLIS_PER_MINUTE,
    /** Срок жизни неактивной гостевой сессии. */
    val sessionTtlMs: Long = 30 * MILLIS_PER_MINUTE,
)

package com.evglukhov.twobrotherschess.multiplayer

import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.protocol.PlayerInfo
import com.evglukhov.twobrotherschess.protocol.ServerEvent
import com.evglukhov.twobrotherschess.protocol.TimeControl
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel

private const val OUTGOING_CAPACITY = 128

/**
 * Очередь отправки одного подключения. Медленный клиент не блокирует игровой цикл:
 * при переполнении очередь закрывается, а соединение считается потерянным.
 */
class Connection(capacity: Int = OUTGOING_CAPACITY, private val onClosed: () -> Unit = {}) : MatchSink {
    private val outgoing = Channel<ServerEvent>(capacity)
    private val open = AtomicBoolean(true)

    val events: ReceiveChannel<ServerEvent> get() = outgoing

    val closed: Boolean get() = !open.get()

    override suspend fun send(event: ServerEvent) {
        if (closed) return
        if (outgoing.trySend(event).isFailure) close()
    }

    fun close() {
        if (open.compareAndSet(true, false)) {
            outgoing.close()
            onClosed()
        }
    }
}

/** Индекс gameId → MatchLoop и игрок → активная партия. */
class MatchRegistry(
    private val gameIds: IdGenerator = IdGenerator("g"),
) {
    private val loops = mutableMapOf<String, MatchLoop>()
    private val byPlayer = mutableMapOf<String, String>()

    @Synchronized
    fun activeGameOf(playerId: String): String? = byPlayer[playerId]

    @Synchronized
    fun loop(gameId: String): MatchLoop? = loops[gameId]

    @Synchronized
    fun isInMatch(playerId: String): Boolean = byPlayer.containsKey(playerId)

    /**
     * Регистрирует матч. Возвращает null, если хотя бы один игрок уже занят другой партией.
     * Цвета назначает создатель комнаты.
     */
    @Synchronized
    fun create(
        host: GuestSession,
        guest: GuestSession,
        control: TimeControl,
        hostColor: PlayerColor,
        clock: MonotonicClock,
        config: OnlineConfig,
        scope: CoroutineScope,
        scheduler: Scheduler,
        sinkFor: (String) -> MatchSink?,
    ): MatchLoop? {
        if (isInMatch(host.playerId) || isInMatch(guest.playerId)) return null
        val gameId = gameIds.next()
        val guestColor = if (hostColor == PlayerColor.WHITE) PlayerColor.BLACK else PlayerColor.WHITE
        val controller = MatchController(
            gameId = gameId,
            players = mapOf(
                hostColor to PlayerInfo(host.playerId, host.name),
                guestColor to PlayerInfo(guest.playerId, guest.name),
            ),
            control = control,
            clock = clock,
            config = config,
        )
        val loop = MatchLoop(
            gameId = gameId,
            controller = controller,
            sinkFor = sinkFor,
            scope = scope,
            scheduler = scheduler,
            clock = clock,
            onRelease = { id -> release(id) },
            onDetach = { playerId -> detach(gameId, playerId) },
        )
        loops[gameId] = loop
        byPlayer[host.playerId] = gameId
        byPlayer[guest.playerId] = gameId
        return loop
    }

    /** Освобождает записи после окончания срока хранения. Повторный вызов безопасен. */
    @Synchronized
    fun release(gameId: String) {
        val loop = loops.remove(gameId) ?: return
        byPlayer.entries.removeAll { it.value == gameId }
        loop.close()
    }

    /** Игрок вышел из партии: его привязка снимается, при уходе обоих матч освобождается. */
    @Synchronized
    fun detach(gameId: String, playerId: String) {
        if (byPlayer[playerId] == gameId) byPlayer.remove(playerId)
        if (byPlayer.values.none { it == gameId }) release(gameId)
    }

    @Synchronized
    fun activeCount(): Int = loops.size

    @Synchronized
    fun playersInMatch(gameId: String): List<String> = byPlayer.filterValues { it == gameId }.keys.toList()

    /** Игроки всех активных матчей. Их сессии не удаляются при очистке. */
    @Synchronized
    fun playersInMatchAll(): Set<String> = byPlayer.keys.toSet()
}

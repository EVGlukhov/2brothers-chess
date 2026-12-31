package com.evglukhov.twobrotherschess.multiplayer

/**
 * Связь гостевой сессии с текущим подключением. Имя игрока служит только для показа,
 * право вернуться даёт секрет resumeToken.
 */
data class GuestSession(
    val playerId: String,
    val name: String,
    val resumeToken: String,
    val connectionId: String,
)

class SessionRegistry(
    private val sessionIds: IdGenerator = IdGenerator("p"),
    private val connectionIds: IdGenerator = IdGenerator("s"),
) {
    private val sessions = mutableMapOf<String, GuestSession>()
    private val byToken = mutableMapOf<String, GuestSession>()
    private val sinks = mutableMapOf<String, MatchSink>()
    private val lastSeen = mutableMapOf<String, Long>()

    /** Выдаёт временную гостевую сессию. Два гостя с одинаковым именем получают разные идентификаторы. */
    @Synchronized
    fun register(name: String, now: Long = 0): GuestSession {
        val session = GuestSession(
            sessionIds.next(), name.trim(), java.util.UUID.randomUUID().toString(), connectionIds.next()
        )
        sessions[session.playerId] = session
        byToken[session.resumeToken] = session
        lastSeen[session.playerId] = now
        return session
    }

    /** Привязывает сокет. Возвращает новый connectionId; старый сокет считается заменённым. */
    @Synchronized
    fun bind(session: GuestSession, sink: MatchSink, now: Long = 0): String {
        val connectionId = connectionIds.next()
        sessions[session.playerId]?.let { sinks.remove(it.connectionId) }
        sessions[session.playerId] = session.copy(connectionId = connectionId)
        sinks[connectionId] = sink
        lastSeen[session.playerId] = now
        return connectionId
    }

    @Synchronized
    fun touch(playerId: String, now: Long) {
        if (sessions.containsKey(playerId)) lastSeen[playerId] = now
    }

    @Synchronized
    fun current(session: GuestSession): GuestSession? = sessions[session.playerId]

    /** Соединение активно только если connectionId совпадает с текущим. */
    @Synchronized
    fun isCurrent(session: GuestSession, connectionId: String): Boolean =
        sessions[session.playerId]?.connectionId == connectionId

    @Synchronized
    fun sink(session: GuestSession): MatchSink? = sinks[session.connectionId]

    @Synchronized
    fun sinkOf(connectionId: String): MatchSink? = sinks[connectionId]

    /** Текущее соединение игрока. После переподключения возвращает новый сокет. */
    @Synchronized
    fun sinkForPlayer(playerId: String): MatchSink? =
        sessions[playerId]?.let { sinks[it.connectionId] }

    /** Закрытие старого сокета после замены не должно убирать новое соединение. */
    @Synchronized
    fun unbind(session: GuestSession, connectionId: String, now: Long = 0): Boolean {
        if (sessions[session.playerId]?.connectionId != connectionId) return false
        sinks.remove(connectionId)
        sessions[session.playerId] = session.copy(connectionId = "")
        lastSeen[session.playerId] = now
        return true
    }

    /**
     * Удаляет неактивные сессии вместе с индексом токена. Сессии игроков
     * из активных партий сохраняются, чтобы возврат по секрету продолжал работать.
     */
    @Synchronized
    fun sweep(now: Long, ttlMs: Long, keep: Set<String>): List<String> {
        val expired = sessions.values.filter { session ->
            session.connectionId.isEmpty() &&
                session.playerId !in keep &&
                now - (lastSeen[session.playerId] ?: now) >= ttlMs
        }
        for (session in expired) {
            sessions.remove(session.playerId)
            byToken.remove(session.resumeToken)
            lastSeen.remove(session.playerId)
        }
        return expired.map { it.playerId }
    }

    @Synchronized
    fun byResumeToken(token: String): GuestSession? = byToken[token]?.let { sessions[it.playerId] }

    @Synchronized
    fun byPlayer(playerId: String): GuestSession? = sessions[playerId]

    @Synchronized
    fun all(): Collection<GuestSession> = sessions.values.toList()
}

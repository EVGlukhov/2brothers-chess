package com.evglukhov.twobrotherschess.multiplayer

import com.evglukhov.twobrotherschess.protocol.ClientMessage
import com.evglukhov.twobrotherschess.protocol.Decoded
import com.evglukhov.twobrotherschess.protocol.ErrorCode
import com.evglukhov.twobrotherschess.protocol.ProtocolCodec
import com.evglukhov.twobrotherschess.protocol.ServerEvent
import kotlinx.coroutines.CoroutineScope

/**
 * Точка входа для одного WebSocket-соединения. Хранит гостевую сессию этого сокета,
 * проверяет право вернуться по секрету и направляет команды в лобби или матч.
 * Постоянного состояния, кроме ссылки на сессию сокета, не держит.
 *
 * Получатели событий определяются по идентификатору игрока из текущего состава матча,
 * поэтому смена сторон после реванша и замена сокета не путают адресатов.
 */
class OnlineHub(
    private val scope: CoroutineScope,
    private val clock: MonotonicClock = SystemMonotonicClock,
    private val config: OnlineConfig = OnlineConfig(),
    private val scheduler: Scheduler = CoroutineScheduler(scope),
    val codec: ProtocolCodec = ProtocolCodec(),
    val sessions: SessionRegistry = SessionRegistry(),
    val lobby: LobbyService = LobbyService(),
    val matches: MatchRegistry = MatchRegistry(),
) {
    /** Состояние одного сокета. */
    class Client internal constructor(val connection: Connection) {
        internal var session: GuestSession? = null
        internal var connectionId: String = ""
    }

    fun open(connection: Connection): Client = Client(connection)

    /** Кадр от клиента. Повреждённые данные не доходят до движка. */
    suspend fun onText(client: Client, text: String) {
        touch(client)
        when (val decoded = codec.decode(text)) {
            is Decoded.Invalid -> client.connection.send(ServerEvent.Failure(decoded.code, decoded.reason))
            is Decoded.Ok -> onMessage(client, decoded.message)
        }
    }

    /** Сокет закрылся. Запоздалое закрытие заменённого соединения игнорируется. */
    suspend fun onClose(client: Client) {
        val session = client.session ?: return
        if (!sessions.unbind(session, client.connectionId, clock.now())) return
        val gameId = matches.activeGameOf(session.playerId)
        if (gameId != null) {
            val loop = matches.loop(gameId) ?: return
            val side = loop.sideOf(session.playerId) ?: return
            loop.submit(MatchInput.Disconnect(side))
            return
        }
        if (lobby.dropHost(session.playerId).isNotEmpty()) broadcastRooms()
    }

    /** Периодическая очистка неактивных сессий. Возвращает число удалённых. */
    fun sweep(): Int = sessions.sweep(clock.now(), config.sessionTtlMs, matches.playersInMatchAll()).size

    private fun touch(client: Client) {
        client.session?.let { sessions.touch(it.playerId, clock.now()) }
        // Лёгкая очистка на каждом кадре: срок жизни сессии не требует отдельного потока.
        sweep()
    }

    private suspend fun onMessage(client: Client, message: ClientMessage) {
        if (message is ClientMessage.Hello) {
            onHello(client, message)
            return
        }
        val session = client.session
        if (session == null || !sessions.isCurrent(session, client.connectionId)) {
            client.connection.send(ServerEvent.Failure(ErrorCode.NOT_AUTHENTICATED, "сначала отправьте Hello"))
            return
        }
        when (message) {
            is ClientMessage.CreateRoom -> onCreateRoom(client, session, message)
            is ClientMessage.CancelRoom -> onCancelRoom(client, session, message)
            is ClientMessage.ListRooms -> client.connection.send(ServerEvent.RoomList(lobby.list()))
            is ClientMessage.JoinRoom -> onJoinRoom(client, session, message)
            else -> onMatchCommand(client, session, message)
        }
    }

    private suspend fun onHello(client: Client, message: ClientMessage.Hello) {
        val token = message.resumeToken
        if (token != null) {
            val existing = sessions.byResumeToken(token)
            if (existing == null) {
                client.connection.send(ServerEvent.Failure(ErrorCode.NOT_AUTHENTICATED, "сессия не найдена"))
                return
            }
            val oldSink = sessions.sink(existing)
            val connectionId = sessions.bind(existing, client.connection, clock.now())
            (oldSink as? Connection)?.close()
            val session = sessions.current(existing) ?: existing
            client.session = session
            client.connectionId = connectionId
            client.connection.send(ServerEvent.Welcome(session.playerId, session.resumeToken))
            val gameId = matches.activeGameOf(session.playerId)
            if (gameId != null && (message.gameId == null || message.gameId == gameId)) {
                val loop = matches.loop(gameId) ?: return
                val side = loop.sideOf(session.playerId) ?: return
                // Снимок отправляется в очереди матча, чтобы ход между чтением и подключением не потерялся.
                loop.submit(MatchInput.Reconnect(side))
            } else if (message.gameId != null) {
                client.connection.send(ServerEvent.Failure(ErrorCode.GAME_NOT_FOUND, "матч не найден", message.gameId))
            }
            return
        }

        if (client.session != null) {
            client.connection.send(ServerEvent.Failure(ErrorCode.BAD_REQUEST, "сессия уже установлена"))
            return
        }
        val session = sessions.register(message.name, clock.now())
        val connectionId = sessions.bind(session, client.connection, clock.now())
        val bound = sessions.current(session) ?: session
        client.session = bound
        client.connectionId = connectionId
        client.connection.send(ServerEvent.Welcome(bound.playerId, bound.resumeToken))
    }

    private suspend fun onCreateRoom(client: Client, session: GuestSession, message: ClientMessage.CreateRoom) {
        if (matches.isInMatch(session.playerId)) {
            client.connection.send(ServerEvent.Failure(ErrorCode.BAD_REQUEST, "вы уже в партии"))
            return
        }
        val room = lobby.create(session, message.control, message.color)
        if (room == null) {
            client.connection.send(ServerEvent.Failure(ErrorCode.BAD_REQUEST, "у вас уже есть открытая игра"))
            return
        }
        broadcastRooms()
    }

    private suspend fun onCancelRoom(client: Client, session: GuestSession, message: ClientMessage.CancelRoom) {
        if (!lobby.cancel(message.roomId, session)) {
            client.connection.send(ServerEvent.Failure(ErrorCode.ROOM_NOT_FOUND, "комната не найдена"))
            return
        }
        broadcastRooms()
    }

    private suspend fun onJoinRoom(client: Client, session: GuestSession, message: ClientMessage.JoinRoom) {
        if (matches.isInMatch(session.playerId)) {
            client.connection.send(ServerEvent.Failure(ErrorCode.BAD_REQUEST, "вы уже в партии"))
            return
        }
        val outcome = lobby.join(message.roomId, session)
        val joined = outcome as? JoinOutcome.Joined
        if (joined == null) {
            val reason = when (outcome) {
                is JoinOutcome.Taken -> outcome.reason
                is JoinOutcome.NotAllowed -> outcome.reason
                else -> "комната недоступна"
            }
            client.connection.send(ServerEvent.RoomUnavailable(message.roomId, reason))
            client.connection.send(ServerEvent.RoomList(lobby.list()))
            return
        }

        val room = joined.room
        val host = sessions.byPlayer(room.host.playerId) ?: room.host
        val loop = matches.create(
            host = host,
            guest = session,
            control = room.control,
            hostColor = room.hostColor,
            clock = clock,
            config = config,
            scope = scope,
            scheduler = scheduler,
            sinkFor = { playerId -> sessions.sinkForPlayer(playerId) },
        )
        if (loop == null) {
            // Резерв не удался: возвращаем комнату в список.
            lobby.restore(room)
            client.connection.send(ServerEvent.RoomUnavailable(message.roomId, "игрок уже занят другой партией"))
            client.connection.send(ServerEvent.RoomList(lobby.list()))
            return
        }
        loop.start()
        loop.submit(MatchInput.Begin)
        broadcastRooms()
    }

    private suspend fun onMatchCommand(client: Client, session: GuestSession, message: ClientMessage) {
        val active = matches.activeGameOf(session.playerId)
        if (active == null) {
            client.connection.send(ServerEvent.Failure(ErrorCode.GAME_NOT_FOUND, "матч не найден"))
            return
        }
        val requested = requestedGameId(message)
        if (requested != null && requested != active) {
            client.connection.send(ServerEvent.Failure(ErrorCode.GAME_NOT_FOUND, "матч не найден", requested))
            return
        }
        val loop = matches.loop(active) ?: return
        loop.submit(MatchInput.Command(message, session.playerId, clock.now()))
    }

    private fun requestedGameId(message: ClientMessage): String? = when (message) {
        is ClientMessage.Move -> message.gameId
        is ClientMessage.Resign -> message.gameId
        is ClientMessage.OfferDraw -> message.gameId
        is ClientMessage.AnswerDraw -> message.gameId
        is ClientMessage.CancelDraw -> message.gameId
        is ClientMessage.Rematch -> message.gameId
        is ClientMessage.LeaveGame -> message.gameId
        is ClientMessage.SyncRequest -> message.gameId
        else -> null
    }

    private suspend fun broadcastRooms() {
        val list = ServerEvent.RoomList(lobby.list())
        for (session in sessions.all()) {
            if (matches.isInMatch(session.playerId)) continue
            sessions.sinkForPlayer(session.playerId)?.send(list)
        }
    }
}

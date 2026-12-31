package com.evglukhov.twobrotherschess.multiplayer

import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.protocol.ClientMessage
import com.evglukhov.twobrotherschess.protocol.ErrorCode
import com.evglukhov.twobrotherschess.protocol.ProtocolCodec
import com.evglukhov.twobrotherschess.protocol.ServerEvent
import com.evglukhov.twobrotherschess.protocol.TimeControl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Сценарии O2–O4 и O8 на уровне хаба: без сокетов и Android.
 * Проверяем гостевые сессии, лобби, гонку за место, ходы и восстановление.
 */
class OnlineHubTest {

    private var now = 0L
    private val clock = MonotonicClock { now }
    private val scheduler = ManualScheduler()

    private fun hub(scope: CoroutineScope) = OnlineHub(
        scope = scope,
        clock = clock,
        scheduler = scheduler,
    )

    private class Peer(val connection: Connection, val client: OnlineHub.Client)

    private fun OnlineHub.peer(): Peer {
        val connection = Connection()
        return Peer(connection, open(connection))
    }

    private fun Connection.drain(): List<ServerEvent> = buildList {
        while (true) {
            val next = events.tryReceive().getOrNull() ?: break
            add(next)
        }
    }

    private suspend fun OnlineHub.hello(peer: Peer, name: String, resumeToken: String? = null): ServerEvent.Welcome {
        val message = ClientMessage.Hello(name = name, resumeToken = resumeToken)
        onText(peer.client, ProtocolCodec().encodeClient(message))
        return peer.connection.drain().filterIsInstance<ServerEvent.Welcome>().single()
    }

    @Test
    fun `два гостя с одинаковым именем получают разные идентификаторы`() = runBlocking {
        val hub = hub(CoroutineScope(Dispatchers.Unconfined))
        val first = hub.peer()
        val second = hub.peer()

        val welcomeFirst = hub.hello(first, "Алекс")
        val welcomeSecond = hub.hello(second, "Алекс")

        assertTrue(welcomeFirst.playerId != welcomeSecond.playerId)
        assertTrue(welcomeFirst.resumeToken != welcomeSecond.resumeToken)
    }

    @Test
    fun `неверный JSON и несовместимая версия дают предсказуемую ошибку`() = runBlocking {
        val hub = hub(CoroutineScope(Dispatchers.Unconfined))
        val peer = hub.peer()

        hub.onText(peer.client, "{oops")
        hub.onText(peer.client, """{"v":9,"type":"hello","name":"Алекс"}""")

        val errors = peer.connection.drain().filterIsInstance<ServerEvent.Failure>()
        assertEquals(ErrorCode.MALFORMED_MESSAGE, errors[0].code)
        assertEquals(ErrorCode.UNSUPPORTED_VERSION, errors[1].code)
    }

    @Test
    fun `команда до Hello отклоняется`() = runBlocking {
        val hub = hub(CoroutineScope(Dispatchers.Unconfined))
        val peer = hub.peer()

        hub.onText(peer.client, ProtocolCodec().encodeClient(ClientMessage.ListRooms))

        assertEquals(
            ErrorCode.NOT_AUTHENTICATED,
            peer.connection.drain().filterIsInstance<ServerEvent.Failure>().single().code,
        )
    }

    @Test
    fun `создание, отмена и список открытых игр`() = runBlocking {
        val hub = hub(CoroutineScope(Dispatchers.Unconfined))
        val host = hub.peer()
        val guest = hub.peer()
        hub.hello(host, "Алекс")
        hub.hello(guest, "Брат")

        hub.onText(host.client, ProtocolCodec().encodeClient(ClientMessage.CreateRoom(TimeControl(minutes = 5))))
        val created = host.connection.drain().filterIsInstance<ServerEvent.RoomList>().last()
        assertEquals(1, created.rooms.size)
        assertEquals("Алекс", created.rooms.single().host)
        assertEquals(5, created.rooms.single().control.minutes)

        hub.onText(guest.client, ProtocolCodec().encodeClient(ClientMessage.ListRooms))
        assertEquals(1, guest.connection.drain().filterIsInstance<ServerEvent.RoomList>().last().rooms.size)

        val roomId = created.rooms.single().roomId
        hub.onText(host.client, ProtocolCodec().encodeClient(ClientMessage.CancelRoom(roomId)))
        val afterCancel = guest.connection.drain().filterIsInstance<ServerEvent.RoomList>().last()
        assertTrue(afterCancel.rooms.isEmpty())
    }

    @Test
    fun `отключение создателя убирает свободную игру`() = runBlocking {
        val hub = hub(CoroutineScope(Dispatchers.Unconfined))
        val host = hub.peer()
        val guest = hub.peer()
        hub.hello(host, "Алекс")
        hub.hello(guest, "Брат")
        hub.onText(host.client, ProtocolCodec().encodeClient(ClientMessage.CreateRoom()))
        val room = host.connection.drain().filterIsInstance<ServerEvent.RoomList>().last().rooms.single()

        hub.onClose(host.client)

        val list = guest.connection.drain().filterIsInstance<ServerEvent.RoomList>().last()
        assertTrue(list.rooms.isEmpty())
        assertEquals(0, hub.lobby.activeCount())
        assertNotNull(room)
    }

    @Test
    fun `три клиента и гонка за одно место дают один матч`() = runBlocking {
        val hub = hub(CoroutineScope(Dispatchers.Unconfined))
        val host = hub.peer()
        val second = hub.peer()
        val third = hub.peer()
        hub.hello(host, "Алекс")
        hub.hello(second, "Брат")
        hub.hello(third, "Гость")
        hub.onText(host.client, ProtocolCodec().encodeClient(ClientMessage.CreateRoom()))
        val roomId = host.connection.drain().filterIsInstance<ServerEvent.RoomList>().last().rooms.single().roomId

        hub.onText(second.client, ProtocolCodec().encodeClient(ClientMessage.JoinRoom(roomId)))
        hub.onText(third.client, ProtocolCodec().encodeClient(ClientMessage.JoinRoom(roomId)))

        val started = (host.connection.drain() + second.connection.drain()).filterIsInstance<ServerEvent.GameStarted>()
        assertEquals(2, started.size)
        val unavailable = third.connection.drain()
        assertTrue(unavailable.any { it is ServerEvent.RoomUnavailable })
        assertTrue(unavailable.filterIsInstance<ServerEvent.RoomList>().last().rooms.isEmpty())
        assertEquals(1, hub.matches.activeCount())
    }

    @Test
    fun `одновременный вход из двух потоков создаёт один матч`() = runBlocking {
        val hub = hub(CoroutineScope(Dispatchers.Unconfined))
        val host = hub.peer()
        val first = hub.peer()
        val second = hub.peer()
        hub.hello(host, "Алекс")
        hub.hello(first, "Брат")
        hub.hello(second, "Гость")
        hub.onText(host.client, ProtocolCodec().encodeClient(ClientMessage.CreateRoom()))
        val roomId = host.connection.drain().filterIsInstance<ServerEvent.RoomList>().last().rooms.single().roomId

        val pool = Executors.newFixedThreadPool(2)
        val latch = CountDownLatch(1)
        val done = CountDownLatch(2)
        val codec = ProtocolCodec()
        for (peer in listOf(first, second)) {
            pool.submit {
                latch.await()
                runBlocking {
                    hub.onText(peer.client, codec.encodeClient(ClientMessage.JoinRoom(roomId)))
                }
                done.countDown()
            }
        }
        latch.countDown()
        assertTrue(done.await(5, TimeUnit.SECONDS))
        pool.shutdownNow()

        assertEquals(1, hub.matches.activeCount())
        val started = (host.connection.drain() + first.connection.drain() + second.connection.drain())
            .filterIsInstance<ServerEvent.GameStarted>()
        assertEquals(2, started.size)
    }

    @Test
    fun `два клиента играют до мата и получают одинаковую историю`() = runBlocking {
        val hub = hub(CoroutineScope(Dispatchers.Unconfined))
        val white = hub.peer()
        val black = hub.peer()
        hub.hello(white, "Алекс")
        hub.hello(black, "Брат")
        hub.onText(white.client, ProtocolCodec().encodeClient(ClientMessage.CreateRoom()))
        val roomId = white.connection.drain().filterIsInstance<ServerEvent.RoomList>().last().rooms.single().roomId
        hub.onText(black.client, ProtocolCodec().encodeClient(ClientMessage.JoinRoom(roomId)))
        val gameId = white.connection.drain().filterIsInstance<ServerEvent.GameStarted>().single().gameId
        black.connection.drain()
        white.connection.drain()

        val codec = ProtocolCodec()
        var revision = 0
        val moves = listOf("f2f3", "e7e5", "g2g4", "d8h4")
        var lastEvents = emptyList<ServerEvent>()
        for ((ply, uci) in moves.withIndex()) {
            val peer = if (ply % 2 == 0) white else black
            white.connection.drain()
            black.connection.drain()
            hub.onText(peer.client, codec.encodeClient(ClientMessage.Move(gameId, 0, revision, ply, "c$ply", uci)))
            lastEvents = peer.connection.drain()
            val accepted = lastEvents.filterIsInstance<ServerEvent.MoveAccepted>().single()
            revision = accepted.revision
        }

        val whiteOver = white.connection.drain().filterIsInstance<ServerEvent.GameOver>().single()
        val blackOver = lastEvents.filterIsInstance<ServerEvent.GameOver>().single()
        assertEquals(whiteOver, blackOver)
        assertEquals(com.evglukhov.twobrotherschess.protocol.ResultSide.BLACK, whiteOver.result.side)
    }

    @Test
    fun `ход не в свою очередь получает отказ только отправителю`() = runBlocking {
        val hub = hub(CoroutineScope(Dispatchers.Unconfined))
        val white = hub.peer()
        val black = hub.peer()
        hub.hello(white, "Алекс")
        hub.hello(black, "Брат")
        hub.onText(white.client, ProtocolCodec().encodeClient(ClientMessage.CreateRoom()))
        val roomId = white.connection.drain().filterIsInstance<ServerEvent.RoomList>().last().rooms.single().roomId
        hub.onText(black.client, ProtocolCodec().encodeClient(ClientMessage.JoinRoom(roomId)))
        val gameId = white.connection.drain().filterIsInstance<ServerEvent.GameStarted>().single().gameId
        white.connection.drain()
        black.connection.drain()

        hub.onText(black.client, ProtocolCodec().encodeClient(ClientMessage.Move(gameId, 0, 0, 0, "c1", "e7e5")))

        val rejected = black.connection.drain().filterIsInstance<ServerEvent.MoveRejected>().single()
        assertEquals(com.evglukhov.twobrotherschess.protocol.RejectionCode.WRONG_TURN, rejected.code)
        assertTrue(white.connection.drain().none { it is ServerEvent.MoveRejected })
    }

    @Test
    fun `переподключение по секрету возвращает снимок и заменяет старый сокет`() = runBlocking {
        val hub = hub(CoroutineScope(Dispatchers.Unconfined))
        val white = hub.peer()
        val black = hub.peer()
        val whiteWelcome = hub.hello(white, "Алекс")
        hub.hello(black, "Брат")
        hub.onText(white.client, ProtocolCodec().encodeClient(ClientMessage.CreateRoom()))
        val roomId = white.connection.drain().filterIsInstance<ServerEvent.RoomList>().last().rooms.single().roomId
        hub.onText(black.client, ProtocolCodec().encodeClient(ClientMessage.JoinRoom(roomId)))
        val gameId = white.connection.drain().filterIsInstance<ServerEvent.GameStarted>().single().gameId
        black.connection.drain()
        white.connection.drain()

        // Игрок уходит и возвращается новым сокетом с тем же секретом.
        hub.onClose(white.client)
        assertTrue(black.connection.drain().any { it is ServerEvent.OpponentLeft })
        val fresh = hub.peer()
        hub.onText(
            fresh.client,
            ProtocolCodec().encodeClient(ClientMessage.Hello("Алекс", resumeToken = whiteWelcome.resumeToken)),
        )
        val resumed = fresh.connection.drain()
        val welcome = resumed.filterIsInstance<ServerEvent.Welcome>().single()
        assertEquals(whiteWelcome.playerId, welcome.playerId)

        val snapshot = resumed.filterIsInstance<ServerEvent.Snapshot>().single()
        assertEquals(gameId, snapshot.gameId)
        assertTrue(black.connection.drain().any { it is ServerEvent.OpponentReturned })

        // Запоздалое закрытие старого сокета не мешает новому.
        hub.onClose(white.client)
        hub.onText(fresh.client, ProtocolCodec().encodeClient(ClientMessage.Move(gameId, 0, 0, 0, "c1", "e2e4")))
        assertTrue(fresh.connection.drain().any { it is ServerEvent.MoveAccepted })
        assertTrue(black.connection.drain().any { it is ServerEvent.MoveAccepted })
    }

    @Test
    fun `чужой секрет не даёт места в партии`() = runBlocking {
        val hub = hub(CoroutineScope(Dispatchers.Unconfined))
        val peer = hub.peer()
        hub.onText(peer.client, ProtocolCodec().encodeClient(ClientMessage.Hello("Вор", resumeToken = "t999")))

        assertEquals(
            ErrorCode.NOT_AUTHENTICATED,
            peer.connection.drain().filterIsInstance<ServerEvent.Failure>().single().code,
        )
    }

    @Test
    fun `игрок не может играть в двух партиях одновременно`() = runBlocking {
        val hub = hub(CoroutineScope(Dispatchers.Unconfined))
        val a = hub.peer()
        val b = hub.peer()
        val c = hub.peer()
        hub.hello(a, "Алекс")
        hub.hello(b, "Брат")
        hub.hello(c, "Третий")
        hub.onText(a.client, ProtocolCodec().encodeClient(ClientMessage.CreateRoom()))
        val roomId = a.connection.drain().filterIsInstance<ServerEvent.RoomList>().last().rooms.single().roomId
        hub.onText(b.client, ProtocolCodec().encodeClient(ClientMessage.JoinRoom(roomId)))
        a.connection.drain()
        b.connection.drain()

        hub.onText(c.client, ProtocolCodec().encodeClient(ClientMessage.CreateRoom()))
        hub.onText(a.client, ProtocolCodec().encodeClient(ClientMessage.CreateRoom()))

        assertEquals(
            ErrorCode.BAD_REQUEST,
            a.connection.drain().filterIsInstance<ServerEvent.Failure>().single().code,
        )
        assertNotNull(c)
    }

    @Test
    fun `two expired reconnect windows schedule only cleanup`() = runBlocking {
        val hub = hub(CoroutineScope(Dispatchers.Unconfined))
        val white = hub.peer()
        val black = hub.peer()
        hub.hello(white, "Алекс")
        hub.hello(black, "Брат")
        hub.onText(white.client, ProtocolCodec().encodeClient(ClientMessage.CreateRoom()))
        val roomId = white.connection.drain().filterIsInstance<ServerEvent.RoomList>().last().rooms.single().roomId
        hub.onText(black.client, ProtocolCodec().encodeClient(ClientMessage.JoinRoom(roomId)))
        hub.onClose(white.client)
        hub.onClose(black.client)
        now = OnlineConfig().resumeWindowMs
        scheduler.runUntil(now)
        assertEquals(1, scheduler.pendingCount())
        now = OnlineConfig().abandonedMatchMs
        scheduler.runUntil(now)
        assertEquals(0, scheduler.pendingCount())
    }

    @Test
    fun `overflow closes transport once`() = runBlocking {
        var closes = 0
        val socket = Connection(1) { closes++ }
        repeat(3) { socket.send(ServerEvent.RoomList(emptyList())) }
        socket.close()
        assertTrue(socket.closed)
        assertEquals(1, closes)
    }

    @Test
    fun `rejected leave keeps player attached`() = runBlocking {
        val hub = hub(CoroutineScope(Dispatchers.Unconfined))
        val white = hub.peer()
        val black = hub.peer()
        hub.hello(white, "Алекс")
        hub.hello(black, "Брат")
        hub.onText(white.client, ProtocolCodec().encodeClient(ClientMessage.CreateRoom()))
        val roomId = white.connection.drain().filterIsInstance<ServerEvent.RoomList>().last().rooms.single().roomId
        hub.onText(black.client, ProtocolCodec().encodeClient(ClientMessage.JoinRoom(roomId)))
        val start = white.connection.drain().filterIsInstance<ServerEvent.GameStarted>().single()
        val invalid = ClientMessage.LeaveGame(start.gameId, start.round + 1, "wrong")
        hub.onText(white.client, ProtocolCodec().encodeClient(invalid))
        assertTrue(white.connection.drain().any { it is ServerEvent.Failure })
        hub.onText(white.client, ProtocolCodec().encodeClient(ClientMessage.SyncRequest(start.gameId)))
        assertTrue(white.connection.drain().any { it is ServerEvent.Snapshot })
    }
}

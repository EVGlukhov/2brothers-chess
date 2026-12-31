package com.evglukhov.twobrotherschess.server

import com.evglukhov.twobrotherschess.protocol.ClientMessage
import com.evglukhov.twobrotherschess.protocol.ErrorCode
import com.evglukhov.twobrotherschess.protocol.ProtocolCodec
import com.evglukhov.twobrotherschess.protocol.ServerEvent
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Сквозная проверка O2–O4 через настоящий WebSocket и маршрут /ws.
 * Два клиента проходят Hello, лобби, матч и получают одинаковый итог.
 */
class OnlineFlowTest {

    private val codec = ProtocolCodec()

    private inner class TestClient(
        val incoming: Channel<ServerEvent>,
        val raw: Channel<String>,
        val job: Job,
    ) {
        suspend fun send(message: ClientMessage) = raw.send(codec.encodeClient(message))

        suspend fun await(predicate: (ServerEvent) -> Boolean): ServerEvent = withTimeout(5_000) {
            while (true) {
                val event = incoming.receive()
                if (predicate(event)) return@withTimeout event
            }
            @Suppress("UNREACHABLE_CODE")
            error("недостижимо")
        }

        suspend fun awaitWelcome(): ServerEvent.Welcome = await { it is ServerEvent.Welcome } as ServerEvent.Welcome
        suspend fun awaitRoomList(): ServerEvent.RoomList = await { it is ServerEvent.RoomList } as ServerEvent.RoomList
        suspend fun awaitStarted(): ServerEvent.GameStarted = await { it is ServerEvent.GameStarted } as ServerEvent.GameStarted
        suspend fun awaitError(): ServerEvent.Failure = await { it is ServerEvent.Failure } as ServerEvent.Failure
    }

    private suspend fun openClient(client: HttpClient): TestClient {
        val events = Channel<ServerEvent>(Channel.UNLIMITED)
        val outgoing = Channel<String>(Channel.UNLIMITED)
        val ready = CompletableDeferred<Unit>()
        val job = CoroutineScope(Dispatchers.Default).launch {
            client.webSocket("/ws") {
                ready.complete(Unit)
                launch {
                    for (text in outgoing) send(Frame.Text(text))
                }
                for (frame in incoming) {
                    if (frame is Frame.Text) events.trySend(codec.decodeServer(frame.readText()))
                }
            }
        }
        ready.await()
        return TestClient(events, outgoing, job)
    }

    @Test
    fun `два клиента проходят лобби и играют ход`() = testApplication {
        application { module() }
        val client = createClient { install(WebSockets) }

        val alex = openClient(client)
        alex.send(ClientMessage.Hello("Алекс"))
        val alexWelcome = alex.awaitWelcome()

        val brother = openClient(client)
        brother.send(ClientMessage.Hello("Брат"))
        val brotherWelcome = brother.awaitWelcome()
        assertTrue(alexWelcome.playerId != brotherWelcome.playerId)

        alex.send(ClientMessage.CreateRoom())
        val room = alex.awaitRoomList().rooms.single()
        assertEquals("Алекс", room.host)

        brother.send(ClientMessage.ListRooms)
        assertEquals(room.roomId, brother.awaitRoomList().rooms.single().roomId)

        brother.send(ClientMessage.JoinRoom(room.roomId))
        val alexStarted = alex.awaitStarted()
        val brotherStarted = brother.awaitStarted()
        assertEquals(alexStarted.gameId, brotherStarted.gameId)
        assertTrue(alexStarted.color != brotherStarted.color)

        alex.send(ClientMessage.Move(alexStarted.gameId, 0, 0, 0, "c1", "e2e4"))
        val accepted = alex.await { it is ServerEvent.MoveAccepted } as ServerEvent.MoveAccepted
        assertEquals(1, accepted.revision)
        assertEquals("e2e4", accepted.uci)
        brother.await { it is ServerEvent.MoveAccepted }

        alex.job.cancel()
        brother.job.cancel()
    }

    @Test
    fun `неверный JSON и чужая версия дают ошибку без разрыва связи`() = testApplication {
        application { module() }
        val client = createClient { install(WebSockets) }

        val peer = openClient(client)
        peer.raw.send("{oops")
        assertEquals(ErrorCode.MALFORMED_MESSAGE, peer.awaitError().code)

        peer.raw.send("""{"v":9,"type":"hello","name":"Алекс"}""")
        assertEquals(ErrorCode.UNSUPPORTED_VERSION, peer.awaitError().code)

        peer.send(ClientMessage.Hello("Алекс"))
        assertTrue(peer.awaitWelcome().playerId.isNotBlank())

        peer.job.cancel()
    }
}

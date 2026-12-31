package com.evglukhov.twobrotherschess

import androidx.test.platform.app.InstrumentationRegistry
import com.evglukhov.twobrotherschess.data.online.lan.LanServer
import com.evglukhov.twobrotherschess.data.online.lan.LanDiscovery
import com.evglukhov.twobrotherschess.data.online.lan.wifiAddress
import com.evglukhov.twobrotherschess.protocol.RoomInfo
import androidx.lifecycle.viewModelScope
import com.evglukhov.twobrotherschess.data.online.OnlineRuntime
import com.evglukhov.twobrotherschess.ui.screens.online.OnlineGameViewModel
import com.evglukhov.twobrotherschess.ui.screens.online.LanViewModel
import com.evglukhov.twobrotherschess.ui.screens.online.LanPhase
import com.evglukhov.twobrotherschess.ui.screens.online.OnlineLobbyViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import com.evglukhov.twobrotherschess.data.online.OnlineClient
import com.evglukhov.twobrotherschess.data.online.OnlineSessionStore
import com.evglukhov.twobrotherschess.protocol.ClientMessage
import com.evglukhov.twobrotherschess.protocol.ServerEvent
import com.evglukhov.twobrotherschess.protocol.TimeControl
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Test

/** Pass onlineTestUrl pointing at an isolated test server. */
class OnlineSessionTest {
    private class Player(val client: OnlineClient = OnlineClient()) {
        val inbox = Channel<ServerEvent>(Channel.UNLIMITED)

        suspend inline fun <reified T : ServerEvent> next(): T {
            while (true) {
                val event = kotlinx.coroutines.withTimeoutOrNull(10_000L) { inbox.receive() }
                    ?: error("Missing ${T::class.simpleName}, connection=${client.status.value}")
                check(event !is ServerEvent.Failure) { event.toString() }
                if (event is T) return event
            }
        }

        fun send(command: ClientMessage) = assertTrue(client.send(command))
    }

    @Test
    fun discoverAndJoinHostedGame() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = context.applicationContext as android.app.Application
        assumeNotNull(app.wifiAddress())
        val host = LanViewModel(app)
        val lobby = OnlineLobbyViewModel()
        val game = OnlineGameViewModel()
        val guest = Player()
        val reader = launch(start = CoroutineStart.UNDISPATCHED) {
            guest.client.events.collect { guest.inbox.send(it) }
        }
        try {
            withTimeout(SESSION_TIMEOUT_MS) {
                withContext(Dispatchers.Main) { host.host("Alice", lobby.uiState.value) }
                host.state.first { it.phase == LanPhase.Waiting || it.error != null }
                assertNull(host.state.value.error)
                val games = LanDiscovery(app).browse().first { rooms -> rooms.any { it.room.host == "Alice" } }
                val match = games.first { it.room.host == "Alice" }
                guest.client.connectLan("Bob", match.url)
                guest.next<ServerEvent.Welcome>()
                guest.send(ClientMessage.JoinRoom(match.room.roomId))
                val start = guest.next<ServerEvent.GameStarted>()
                val board = game.uiState.first { it.gameId == start.gameId }
                assertEquals("Bob", board.opponent)
                assertEquals(start.fen, board.state?.position?.fen)
                host.state.first { it.phase == LanPhase.Playing }
                withContext(Dispatchers.Main) { game.move("e2e4") }
                assertEquals("e2e4", guest.next<ServerEvent.MoveAccepted>().uci)
                assertTrue(withContext(Dispatchers.Main) { game.leave() })
                guest.next<ServerEvent.GameOver>()
                withContext(Dispatchers.Main) { game.closeBoard() }
                host.state.first { it.phase == LanPhase.Menu }
            }
        } finally {
            reader.cancel()
            guest.client.disconnect()
            OnlineRuntime.client.disconnect()
            listOf(host, lobby, game).forEach { it.viewModelScope.cancel() }
        }
        Unit
    }

    @Test
    fun discoverPhoneOnWifi() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val address = context.wifiAddress()
        assumeNotNull(address)
        val server = LanServer(requireNotNull(address).hostAddress!!)
        try {
            withTimeout(SESSION_TIMEOUT_MS) {
                val port = server.start()
                val room = RoomInfo("r1", "Alice", "", TimeControl(10, 2), 1)
                val ad = launch { LanDiscovery(context).advertise(room, port).collect {} }
                val found = LanDiscovery(context).browse().first { games -> games.any { it.url.endsWith(":$port/ws") } }
                assertEquals(room, found.single { it.url.endsWith(":$port/ws") }.room)
                ad.cancel()
            }
        } finally {
            server.stop()
        }
    }

    @Test
    fun phoneHostsWithoutExternalServer() = runBlocking {
        val server = LanServer("127.0.0.1")
        val host = Player()
        val guest = Player()
        val readers = listOf(host, guest).map { player ->
            launch(start = CoroutineStart.UNDISPATCHED) { player.client.events.collect { player.inbox.send(it) } }
        }
        try {
            withTimeout(SESSION_TIMEOUT_MS) {
                val url = "ws://127.0.0.1:${server.start()}/ws"
                host.client.connectLan("Alice", url, server.hub)
                host.next<ServerEvent.Welcome>()
                host.send(ClientMessage.CreateRoom(TimeControl(10, 2)))
                val room = host.next<ServerEvent.RoomList>().rooms.single()
                guest.client.connectLan("Bob", url)
                guest.next<ServerEvent.Welcome>()
                guest.send(ClientMessage.JoinRoom(room.roomId))
                val game = host.next<ServerEvent.GameStarted>()
                assertEquals(game.gameId, guest.next<ServerEvent.GameStarted>().gameId)
                host.send(ClientMessage.Move(game.gameId, game.round, game.revision, 0, "a", "e2e4"))
                val first = guest.next<ServerEvent.MoveAccepted>()
                host.next<ServerEvent.MoveAccepted>()
                guest.send(ClientMessage.Move(game.gameId, game.round, first.revision, 1, "b", "e7e5"))
                assertEquals("e7e5", host.next<ServerEvent.MoveAccepted>().uci)
                guest.send(ClientMessage.LeaveGame(game.gameId, game.round, "exit"))
                assertEquals(game.gameId, host.next<ServerEvent.GameOver>().gameId)
                assertEquals(game.gameId, guest.next<ServerEvent.GameLeft>().gameId)
            }
        } finally {
            readers.forEach { it.cancel() }
            host.client.disconnect()
            guest.client.disconnect()
            server.stop()
        }
    }

    @Test
    fun twoClientsResumeAndLeave() = runBlocking {
        val url = InstrumentationRegistry.getArguments().getString("onlineTestUrl")
        assumeNotNull(url)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val host = Player()
        val guest = Player(OnlineRuntime.client)
        val model = withContext(Dispatchers.Main) { OnlineGameViewModel() }
        val resumed = Player()
        val store = OnlineSessionStore(context, "test_session")
        store.clear()
        host.client.store = store
        val players = listOf(host, guest, resumed)
        val readers = players.map { player ->
            launch(start = CoroutineStart.UNDISPATCHED) { player.client.events.collect { player.inbox.send(it) } }
        }
        try {
            withTimeout(SESSION_TIMEOUT_MS) {
                host.client.connect(requireNotNull(url), "White")
                guest.client.connect(url, "Black")
                val id = host.next<ServerEvent.Welcome>().playerId
                guest.next<ServerEvent.Welcome>()
                host.send(ClientMessage.CreateRoom(TimeControl(17, 2)))
                val room = guest.next<ServerEvent.RoomList>().rooms.single { it.hostId == id }
                guest.send(ClientMessage.JoinRoom(room.roomId))
                val game = host.next<ServerEvent.GameStarted>()
                assertEquals(game.gameId, guest.next<ServerEvent.GameStarted>().gameId)
                host.send(ClientMessage.Move(game.gameId, game.round, game.revision, 0, "c1", "e2e4"))
                guest.next<ServerEvent.MoveAccepted>()
                host.next<ServerEvent.MoveAccepted>()
                val reply = verifyPreview(model, host)
                host.client.disconnect()
                guest.next<ServerEvent.OpponentLeft>()
                resumed.client.store = OnlineSessionStore(context, "test_session")
                resumed.client.connect(url, "White")
                assertEquals(id, resumed.next<ServerEvent.Welcome>().playerId)
                val snapshot = resumed.next<ServerEvent.Snapshot>()
                assertEquals(reply.fen, snapshot.fen)
                assertEquals(listOf("e2e4", "e7e5"), snapshot.moves)
                val round = playRematches(resumed, guest, game)
                resumed.send(ClientMessage.LeaveGame(game.gameId, round, "exit"))
                assertEquals(game.gameId, resumed.next<ServerEvent.GameLeft>().gameId)
                assertEquals(game.gameId, guest.next<ServerEvent.GameOver>().gameId)
                assertNull(store.load())
                model.uiState.first { it.round == round && it.finished }
                assertTrue(withContext(Dispatchers.Main) { model.leave() })
                assertEquals(round, guest.next<ServerEvent.GameLeft>().round)
            }
        } finally {
            model.viewModelScope.cancel()
            players.forEach { it.client.disconnect() }
            readers.forEach { it.cancel() }
            store.clear()
        }
    }

    private suspend fun verifyPreview(model: OnlineGameViewModel, host: Player): ServerEvent.MoveAccepted {
        model.uiState.first { it.state?.ply == 1 }
        withContext(Dispatchers.Main) {
            model.move("e7e5")
            assertEquals(2, model.uiState.value.preview?.ply)
            assertEquals(1, model.uiState.value.previous?.ply)
            model.animated()
        }
        val reply = host.next<ServerEvent.MoveAccepted>()
        val confirmed = model.uiState.first { it.state?.ply == 2 && !it.pending }
        assertEquals(reply.fen, confirmed.state?.position?.fen)
        assertNull(confirmed.previous)
        return reply
    }

    private suspend fun playRematches(host: Player, guest: Player, game: ServerEvent.GameStarted): Int {
        var current = game
        repeat(3) { index ->
            host.send(ClientMessage.Resign(game.gameId, current.round, "resign$index"))
            host.next<ServerEvent.GameOver>()
            guest.next<ServerEvent.GameOver>()
            val vote = ClientMessage.Rematch(game.gameId, current.round, "again$index")
            host.send(vote)
            guest.send(vote)
            val next = host.next<ServerEvent.GameStarted>()
            val other = guest.next<ServerEvent.GameStarted>()
            assertEquals(current.round + 1, next.round)
            assertEquals(current.color, other.color)
            assertTrue(current.color != next.color)
            current = next
        }
        return current.round
    }

    private companion object {
        const val SESSION_TIMEOUT_MS = 30_000L
    }
}

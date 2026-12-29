package com.evglukhov.twobrotherschess.data.bluetooth

import com.evglukhov.twobrotherschess.chess.ChesslibEngine
import com.evglukhov.twobrotherschess.chess.PlayerColor
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test

class PeerGameTest {
    @Test fun voiceChangesReachBothPlayersDuringPlay() {
        connected { a, b ->
            val host = PeerGame(true, PlayerColor.WHITE, "Host")
            val guest = PeerGame(false, PlayerColor.BLACK, "Guest")
            play(host, a)
            play(guest, b)
            host.awaitBoard { true }
            guest.localVoice.value = true
            host.peerVoice.first { it }
            assertFalse(guest.peerVoice.value)
            host.move("e2e4")
            host.localVoice.value = true
            guest.localVoice.value = false
            guest.peerVoice.first { it }
            host.peerVoice.first { !it }
            guest.awaitBoard { it.state.ply == 1 }
            guest.localVoice.value = true
            host.peerVoice.first { it }
        }
    }

    @Test fun roomPreservesSideAndClock() {
        for (side in Side.entries) {
            assertNull(BluetoothGameService.timeFor(BluetoothGameService.newGame(side, 60)))
            for (time in listOf(PeerTime(), PeerTime(5), PeerTime(15, 3), PeerTime(180, 60))) {
                val id = BluetoothGameService.room(side, 60, time)
                assertTrue(BluetoothGameService.isGame(id))
                assertEquals(side, BluetoothGameService.hostSideFor(id))
                assertEquals(time, BluetoothGameService.timeFor(id))
            }
        }
    }

    @Test fun negotiatedActionsKeepBothPeersInSync() {
        for (hostWhite in listOf(true, false)) connected { a, b ->
            val time = java.util.concurrent.atomic.AtomicLong()
            val white = PeerGame(hostWhite, PlayerColor.WHITE, "Alex", PeerTime(1, 3), now = time::get)
            val black = PeerGame(!hostWhite, PlayerColor.BLACK, "Guest", PeerTime(1, 3), now = time::get)
            play(white, a)
            play(black, b)
            val peers = listOf(white, black)
            suspend fun both(condition: (PeerBoard) -> Boolean) {
                peers.forEach { it.awaitBoard(condition) }
            }
            suspend fun request(action: PeerAction, reply: PeerAction = PeerAction.ACCEPT) {
                white.act(action)
                both { it.request == action }
                (if (reply == PeerAction.CANCEL) white else black).act(reply)
                both { it.offer == null }
            }
            both { true }
            time.set(4000)
            white.move("e2e4")
            both { it.state.ply == 1 }
            peers.forEach { it.animated() }
            time.set(6000)
            request(PeerAction.UNDO, PeerAction.DECLINE)
            request(PeerAction.RESTART, PeerAction.CANCEL)
            request(PeerAction.PAUSE)
            both { it.paused && it.state.ply == 1 }
            val frozen = black.reading()
            time.set(90000)
            black.move("e7e5")
            peers.forEach { assertEquals(frozen, it.reading()) }
            request(PeerAction.RESUME)
            both { !it.paused }
            request(PeerAction.UNDO)
            both { it.state.ply == 0 && it.remaining?.whiteMs == 60000L }
            white.move("d2d4")
            both { it.state.ply == 1 }
            peers.forEach { it.animated() }
            request(PeerAction.RESTART)
            both { it.state.ply == 0 && it.round == 0 && it.remaining?.whiteMs == 60000L }
            assertEquals(PlayerColor.WHITE, white.side)
        }
    }

    private fun connected(test: suspend CoroutineScope.(Socket, Socket) -> Unit) = runBlocking {
        val loopback = InetAddress.getLoopbackAddress()
        ServerSocket(0, 1, loopback).use { server ->
            Socket(loopback, server.localPort).use { client ->
                server.accept().use { host ->
                    host.soTimeout = 5000
                    client.soTimeout = 5000
                    withTimeout(6000) {
                        try { test(host, client) } finally { client.close(); host.close() }
                    }
                }
            }
        }
    }

    private fun CoroutineScope.play(peer: PeerGame, socket: Socket) = launch(Dispatchers.IO) {
        peer.run(socket.getInputStream(), socket.getOutputStream()) { socket.close() }
    }

    @Test fun bothHostColorsReachIdenticalCheckmate() {
        for (hostWhite in listOf(true, false)) connected { a, b ->
            val white = PeerGame(hostWhite, PlayerColor.WHITE, "Алекс")
            val black = PeerGame(!hostWhite, PlayerColor.BLACK, "Guest")
            play(white, a)
            play(black, b)
            val peers = listOf(white, black)
            for (peer in peers) {
                val config = peer.board.filterNotNull().first().config
                assertEquals("Алекс", config.white)
                assertEquals("Guest", config.black)
            }
            black.move("e7e5")
            white.move("e2e5")
            for ((index, uci) in listOf("f2f3", "e7e5", "g2g4", "d8h4").withIndex()) {
                peers[index % 2].move(uci)
                peers[index % 2].move(uci)
                val boards = peers.map { peer ->
                    peer.board.filterNotNull().first { it.state.ply == index + 1 }
                }
                assertEquals(boards[0].state.position.fen, boards[1].state.position.fen)
                for (peer in peers) peer.animated()
            }
            for (peer in peers) {
                assertEquals(PlayerColor.BLACK, peer.board.value!!.state.winner)
                assertFalse(peer.board.value!!.disconnected)
            }
        }
    }

    @Test fun hostClockOverridesGuestAndRejectsLateMove() {
        for (hostWhite in listOf(true, false)) connected { a, b ->
            val time = java.util.concurrent.atomic.AtomicLong()
            val white = PeerGame(hostWhite, PlayerColor.WHITE, "Alex", PeerTime(1, 3), 7, time::get)
            val black = PeerGame(!hostWhite, PlayerColor.BLACK, "Guest",
                if (hostWhite) PeerTime(10) else PeerTime(1, 3), 33, time::get)
            play(white, a)
            play(black, b)
            assertEquals(33, white.board.filterNotNull().first().opponentAvatar)
            assertEquals(7, black.board.filterNotNull().first().opponentAvatar)
            time.set(4000)
            white.move("e2e4")
            val peers = listOf(white, black)
            for (peer in peers) {
                val board = peer.board.filterNotNull().first { it.state.ply == 1 }
                assertEquals(1, board.config.minutesPerPlayer)
                assertEquals(59000L, board.remaining!!.whiteMs)
                peer.animated()
            }
            time.set(4180)
            for (peer in peers) assertEquals(60000L, peer.reading()!!.blackMs)
            time.set(4900)
            for (peer in peers) assertEquals(59280L, peer.reading()!!.blackMs)
            time.set(65000)
            black.move("e7e5")
            for (peer in peers) {
                val result = peer.board.filterNotNull().first { it.state.isFinished }
                assertEquals(PlayerColor.WHITE, result.state.winner)
                assertEquals(1, result.state.ply)
                assertEquals(0L, peer.reading()!!.blackMs)
                assertFalse(result.disconnected)
            }
        }
    }

    private suspend fun PeerGame.awaitBoard(predicate: (PeerBoard) -> Boolean) =
        board.filterNotNull().first { !it.pending && !it.disconnected && predicate(it) }

    @Test fun drawRematchResignationAndExplicitExit() {
        for (hostWhite in listOf(true, false)) connected { a, b ->
            val white = PeerGame(hostWhite, PlayerColor.WHITE, "Alex", PeerTime(5))
            val black = PeerGame(!hostWhite, PlayerColor.BLACK, "Guest", PeerTime(5))
            val peers = listOf(white, black)
            play(white, a)
            play(black, b)
            peers.forEach { it.awaitBoard { true } }
            white.act(PeerAction.DRAW)
            peers.forEach { it.awaitBoard { board -> board.offer == PlayerColor.WHITE } }
            black.act(PeerAction.DECLINE)
            peers.forEach { it.awaitBoard { board -> board.offer == null && !board.state.isFinished } }
            white.act(PeerAction.DRAW)
            peers.forEach { it.awaitBoard { board -> board.offer == PlayerColor.WHITE } }
            black.act(PeerAction.ACCEPT)
            peers.forEach { assertNull(it.awaitBoard { board -> board.state.isFinished }.state.winner) }
            black.act(PeerAction.REMATCH)
            peers.forEach { it.awaitBoard { board -> board.offer == PlayerColor.BLACK } }
            white.act(PeerAction.ACCEPT)
            for (p in peers) {
                val next = p.awaitBoard { it.round == 1 }
                assertEquals("Guest", next.config.white)
                assertEquals(300000L, next.remaining!!.whiteMs)
                assertFalse(next.state.isFinished)
            }
            assertEquals(PlayerColor.BLACK, white.side)
            white.act(PeerAction.RESIGN)
            for (p in peers) assertEquals(PlayerColor.WHITE, p.awaitBoard { it.state.isFinished }.state.winner)
            black.act(PeerAction.LEAVE)
            peers.forEach { it.awaitBoard { board -> board.closed } }
        }
    }

    @Test fun freshSocketReplaysHistoryAndFreezesClockDuringOutage() {
        val time = java.util.concurrent.atomic.AtomicLong()
        val host = PeerGame(true, PlayerColor.BLACK, "Host", PeerTime(5), now = time::get)
        val guest = PeerGame(false, PlayerColor.WHITE, "Guest", now = time::get)
        val peers = listOf(host, guest)
        connected { a, b ->
            play(host, a)
            play(guest, b)
            peers.forEach { it.awaitBoard { true } }
            time.set(2000)
            guest.move("e2e4")
            peers.forEach { it.awaitBoard { board -> board.state.ply == 1 } }
            time.set(4180)
            a.close()
            peers.forEach { it.board.filterNotNull().first { board -> board.disconnected } }
        }
        time.set(50000)
        connected { a, b ->
            play(host, a)
            play(guest, b)
            for (p in peers) {
                val restored = p.awaitBoard { it.state.ply == 1 }
                assertEquals(298000L, restored.remaining!!.whiteMs)
                assertEquals(298000L, restored.remaining.blackMs)
                assertEquals("e2e4", restored.state.moves.single().uci)
            }
            host.move("e7e5")
            peers.forEach { it.awaitBoard { board -> board.state.ply == 2 } }
        }
    }

    @Test fun guestAnimatesBeforeHostReply() {
        for (accept in listOf(true, false)) connected { a, b ->
            val guest = PeerGame(false, PlayerColor.WHITE, "Guest")
            play(guest, a)
            val input = DataInputStream(b.getInputStream())
            val output = DataOutputStream(b.getOutputStream())
            val engine = ChesslibEngine()
            input.readUTF()
            output.writeUTF("TBC4 0 0 -1 Host")
            output.writeUTF("SESSION ${java.util.UUID.randomUUID()}")
            output.writeUTF("BOARD 0 0 0 0 -:-:false - - ${engine.position.fen}")
            assertEquals("ACK 0 0", input.readUTF())
            val initial = guest.awaitBoard { true }
            guest.move("e2e4")
            assertEquals("TRY 0 0 e2e4", input.readUTF())
            val pending = guest.board.value!!
            assertEquals(initial.state, pending.previous)
            assertEquals(initial.state, pending.state)
            assertEquals('P', pending.preview!!.position.pieces["e4"])
            guest.animated()
            if (accept) {
                assertTrue(engine.play("e2e4"))
                output.writeUTF("BOARD 0 1 0 0 -:-:false - e2e4 ${engine.position.fen}")
            } else {
                output.writeUTF("BOARD 0 0 0 0 -:-:false FLAG - ${engine.position.fen}")
            }
            val result = guest.awaitBoard { true }
            assertNull(result.preview)
            assertNull(result.previous)
            assertEquals(engine.position.fen, result.state.position.fen)
        }
    }

    @Test fun lossBeforeAckKeepsHostCheckpoint() = connected { a, b ->
        val host = PeerGame(true, PlayerColor.WHITE, "Host")
        play(host, a)
        val input = DataInputStream(b.getInputStream())
        val output = DataOutputStream(b.getOutputStream())
        input.readUTF()
        output.writeUTF("TBC4 0 0 -1 Guest")
        input.readUTF()
        input.readUTF()
        output.writeUTF("ACK 0 0")
        host.awaitBoard { true }
        host.move("e2e4")
        assertTrue(input.readUTF().startsWith("BOARD 0 1 "))
        val pending = host.board.value!!
        assertEquals(0, pending.state.ply)
        assertEquals("e2e4", pending.preview!!.moves.single().uci)
        assertEquals(pending.state, pending.previous)
        b.close()
        val last = host.board.filterNotNull().first { it.disconnected }
        assertEquals(0, last.state.ply)
        assertFalse(last.pending)
        assertNull(last.preview)
        assertNull(last.previous)
    }

    @Test fun invalidRequestAndDisconnectLeaveLastConfirmedBoard() {
        for (request in listOf("TRY 0 0 e2e5", "TRY 0 1 e2e4", null)) connected { a, b ->
            val host = PeerGame(true, PlayerColor.BLACK, "Host")
            play(host, a)
            val input = DataInputStream(b.getInputStream())
            val output = DataOutputStream(b.getOutputStream())
            assertEquals("TBC4 +0 +0 -1 Host", input.readUTF())
            output.writeUTF("TBC4 0 0 -1 Guest")
            assertTrue(input.readUTF().startsWith("SESSION "))
            assertTrue(input.readUTF().startsWith("BOARD 0 0 "))
            output.writeUTF("ACK 0 0")
            host.board.filterNotNull().first()
            if (request == null) b.close() else output.writeUTF(request)
            assertEquals(0, host.board.filterNotNull().first { it.disconnected }.state.ply)
        }
    }
}

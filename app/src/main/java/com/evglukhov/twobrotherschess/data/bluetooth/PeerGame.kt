package com.evglukhov.twobrotherschess.data.bluetooth

import com.evglukhov.twobrotherschess.chess.ChesslibEngine
import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.game.*
import java.io.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal data class PeerTime(val minutes: Int = 0, val increment: Int = 0) {
    init {
        require(minutes in 0..180 && increment in 0..60 && (minutes > 0 || increment == 0))
    }
}

internal data class PeerBoard(
    val config: GameConfig,
    val state: GameState,
    val previous: GameState? = null,
    val opponentAvatar: Int = -1,
    val remaining: ClockReading? = null,
    val startsAt: Long = 0,
    val pending: Boolean = false,
    val disconnected: Boolean = false,
    val offer: PlayerColor? = null,
    val request: PeerAction? = null,
    val paused: Boolean = false,
    val increment: Int = 0,
    val round: Int = 0,
    val closed: Boolean = false,
    val reconnecting: Boolean = false,
    val preview: GameState? = null,
)

// Keep the running animation, or leave it finished if the ACK was slow.
private fun MutableStateFlow<PeerBoard?>.commit(next: PeerBoard) {
    update { old ->
        val preview = old?.preview ?: return@update next
        if (old.round != next.round || old.state != next.previous) return@update next
        val matches = preview.moves == next.state.moves && preview.position.fen == next.state.position.fen
        if (matches) next.copy(previous = old.previous) else next
    }
}

/** One ordered RFCOMM stream. Only the host publishes committed moves. */
internal enum class PeerAction { RESIGN, DRAW, REMATCH, UNDO, PAUSE, RESUME, RESTART, ACCEPT, DECLINE, CANCEL, LEAVE }

internal class PeerGame(
    val host: Boolean,
    private val initialSide: PlayerColor,
    private val name: String,
    private val control: PeerTime = PeerTime(),
    private val avatar: Int = -1,
    private val now: () -> Long = { System.nanoTime() / 1_000_000L },
) {
    val localVoice = MutableStateFlow(false)
    private val remoteVoice = MutableStateFlow(false)
    val peerVoice = remoteVoice.asStateFlow()

    internal var advertised: PeerTime? = null
    private var clockHistory: LongArray? = null
    val side get() = color(current.value?.round ?: 0)
    private fun color(round: Int) = if (round % 2 == 0) initialSide else initialSide.other()
    private fun PlayerColor.other() = if (this == PlayerColor.WHITE) PlayerColor.BLACK else PlayerColor.WHITE
    var remoteAddress: String? = null
    var service = java.util.UUID.randomUUID()
        private set

    fun reading(): ClockReading? {
        val b = current.value ?: return null
        val time = b.remaining ?: return null
        if (b.state.isFinished || b.paused || b.disconnected || b.closed) return time
        val turn = b.state.position.turn
        return time.withTime(turn, (time[turn] - (now() - b.startsAt).coerceAtLeast(0)).coerceAtLeast(0))
    }

    private val current = MutableStateFlow<PeerBoard?>(null)
    val board = current.asStateFlow()
    private data class Event(val local: Boolean, val text: String)
    private var events = Channel<Event>(8)

    fun act(action: PeerAction) {
        val b = current.value ?: return
        if (b.disconnected || b.closed || b.pending) return
        val allowed = when (action) {
            PeerAction.RESIGN -> !b.state.isFinished
            PeerAction.UNDO -> !b.paused && b.offer == null && !b.state.isFinished && b.state.ply > 0
            PeerAction.PAUSE, PeerAction.RESTART -> !b.paused && b.offer == null && !b.state.isFinished
            PeerAction.RESUME -> b.paused && b.offer == null
            PeerAction.DRAW -> !b.paused && !b.state.isFinished && b.offer == null && b.state.position.turn == side
            PeerAction.REMATCH -> b.state.isFinished && b.offer == null
            PeerAction.ACCEPT, PeerAction.DECLINE -> b.offer == side.other()
            PeerAction.CANCEL -> b.offer == side
            PeerAction.LEAVE -> true
        }
        if (allowed) enqueue(b, action.name)
    }

    private fun enqueue(b: PeerBoard, text: String) {
        if (current.compareAndSet(b, b.copy(pending = true))) {
            events.trySend(Event(true, "${b.round} ${b.state.ply} $text"))
        }
    }

    fun move(uci: String) {
        val b = current.value ?: return
        if (b.paused || b.pending || b.offer != null || b.closed || b.disconnected || b.previous != null || b.state.isFinished ||
            b.state.position.turn != side || b.state.position.legalMoves.none { it.uci == uci }) return
        enqueue(b, uci)
    }

    fun reconnecting(active: Boolean) {
        val b = current.value ?: return
        if (b.disconnected) current.value = b.copy(reconnecting = active)
    }

    fun animated() {
        current.update { it?.copy(previous = null) }
    }

    // Only the board sees this position. The clock and recovery checkpoint stay confirmed.
    private fun preview(before: GameState, after: GameState) {
        current.update { b ->
            if (b != null && b.pending && b.state == before) b.copy(previous = before, preview = after) else b
        }
    }

    private fun previewGuestMove(game: GameSession, text: String) {
        val before = game.state
        val uci = text.substringAfterLast(' ')
        if (before.position.legalMoves.none { it.uci == uci }) return
        val engine = ChesslibEngine(before.position.fen, game.config.drawPolicy)
        val copy = GameSession(game.config, engine)
        if (copy.submit(MoveRequest(side, 0, uci)) == null) {
            preview(before, copy.state.copy(
                moves = before.moves + copy.state.moves,
                capturesByPly = before.capturesByPly + copy.state.capturesByPly,
            ))
        }
    }

    suspend fun run(input: InputStream, output: OutputStream, close: () -> Unit) = coroutineScope {
        val events = Channel<Event>(8).also { this@PeerGame.events = it }
        val reader = DataInputStream(input)
        val writer = DataOutputStream(output)
        fun send(text: String) {
            writer.writeUTF(text)
            writer.flush()
        }
        fun verify(ok: Boolean) {
            if (!ok) throw IOException("Invalid chess message")
        }
        // Keep reading even on our own turn to detect an opponent leaving.
        launch(Dispatchers.IO) {
            try {
                while (isActive) events.send(Event(false, reader.readUTF()))
            } catch (e: IOException) {
                events.close(e)
            }
        }
        suspend fun receive(): Event = withTimeoutOrNull(10000) { events.receive() }
            ?: throw IOException("No chess acknowledgement")
        try {
            val localName = name.trim().take(40).filterNot { it.isISOControl() }.ifBlank { "Player" }
            // A signed positive increment advertises VOICE support. Older TBC4 peers
            // parse the same numeric value and never receive extra frames.
            // A leading plus on minutes negotiates the shorter clock pause the same way.
            send("TBC4 +${control.minutes} +${control.increment} $avatar $localName")
            val hello = receive()
            val fields = hello.text.split(' ', limit = 5)
            verify(!hello.local && fields.size == 5 && fields[0] == "TBC4")
            val moveWindow = if (fields[1].startsWith("+")) MOVE_WINDOW_MS.toLong() else 900L
            val supportsVoice = fields[2].startsWith("+")
            val peer = fields[4]
            verify(peer.isNotBlank() && peer.length <= 40 && peer.none { it.isISOControl() })
            val icon = fields[3].toIntOrNull()?.takeIf { it in 0..39 } ?: -1
            val minutes = fields[1].toIntOrNull() ?: -1
            val increment = fields[2].toIntOrNull() ?: -1
            verify(minutes in 0..180 && increment in 0..60 && (minutes > 0 || increment == 0))
            val time = if (host) control else PeerTime(minutes, increment)
            verify(host || advertised == null || time == advertised)
            val limit = time.minutes.takeIf { it > 0 }
            val saved = current.value
            if (host) send("SESSION $service") else {
                val id = receive().text.removePrefix("SESSION ")
                val uuid = runCatching { java.util.UUID.fromString(id) }.getOrNull()
                    ?: throw IOException("Invalid session")
                verify(saved == null || uuid == service)
                service = uuid
            }
            var round = saved?.round ?: 0
            fun config() = if (color(round) == PlayerColor.WHITE) GameConfig(localName, peer, limit)
                else GameConfig(peer, localName, limit)
            var game = GameSession(config())
            var timer = if (host && limit != null) ChessClock(limit, time.increment) else null
            var offer: PlayerColor? = null
            var request: PeerAction? = null
            var paused = saved?.paused == true

            // The host owns the checkpoint. Replay the history on a fresh socket only.
            if (host && saved != null) {
                game = GameSession.restore(config(), saved.state.moves.map { it.uci })
                saved.state.decision?.let { game.finish(it, saved.state.resigned ?: game.state.position.turn) }
                if (saved.state.timedOut != null) game.expire()
                saved.remaining?.let {
                    val history = clockHistory?.copyOf() ?: longArrayOf(it.whiteMs, it.blackMs)
                    history[history.lastIndex - 1] = it.whiteMs
                    history[history.lastIndex] = it.blackMs
                    timer = ChessClock(requireNotNull(limit), time.increment, history)
                }
            }

            val deferred = ArrayDeque<Event>()
            fun handleVoice(event: Event): Boolean {
                if (!supportsVoice || (event.text != "VOICE ON" && event.text != "VOICE OFF")) return false
                if (event.local) send(event.text) else remoteVoice.value = event.text == "VOICE ON"
                return true
            }

            suspend fun publish(command: String, previous: GameState?) {
                val state = game.state
                val remaining = timer?.read(now())
                val outcome = state.resigned?.name ?: state.decision?.name
                    ?: if (state.timedOut != null) "FLAG" else "-"
                val moves = if (command == "SYNC") state.moves.joinToString(",") { it.uci }.ifEmpty { "-" } else command
                send("BOARD $round ${state.ply} ${remaining?.whiteMs ?: 0} ${remaining?.blackMs ?: 0} " +
                    "${offer?.name ?: "-"}:${request?.name ?: "-"}:$paused $outcome $moves ${state.position.fen}")
                // A request can cross a broadcast in flight. Keep it until the guest
                // has verified this position. Never checkpoint an unacknowledged move.
                withTimeoutOrNull(10000) {
                    while (true) {
                        val response = events.receive()
                        if (handleVoice(response)) continue
                        if (response == Event(false, "ACK $round ${state.ply}")) break
                        verify(deferred.size < 8 && (response.local || response.text.startsWith("TRY ") || response.text == "BYE"))
                        deferred.addLast(response)
                    }
                    true
                } ?: throw IOException("Missing board acknowledgement")
                val start = now() + if (previous == null) 0L else moveWindow
                clockHistory = timer?.save(now())
                if (!state.isFinished && !paused) timer?.resume(state.position.turn, start)
                current.commit(PeerBoard(game.config, state, previous, icon, remaining, start,
                        offer = offer, round = round,
                    request = request, paused = paused, increment = time.increment))
            }

            fun applyFrame(text: String, initial: Boolean) {
                val parts = text.split(' ', limit = 9)
                verify(parts.size == 9 && parts[0] == "BOARD")
                fun number(i: Int) = parts[i].toIntOrNull()?.takeIf { it >= 0 } ?: throw IOException("Bad index")
                val next = number(1)
                val ply = number(2)
                val command = parts[7]
                var previous: GameState? = null
                if (initial) {
                    round = next
                    val moves = if (command == "-") emptyList() else command.split(',')
                    verify(moves.size == ply && ply <= 10000)
                    game = GameSession(config())
                    for (move in moves) {
                        verify(game.submit(MoveRequest(game.state.position.turn, game.state.ply, move)) == null)
                    }
                } else if (next != round) {
                    verify(next == round + 1 && game.state.isFinished && ply == 0)
                    round = next
                    game = GameSession(config())
                } else if (command == "RESET") {
                    verify(ply == 0 && !game.state.isFinished)
                    game = GameSession(config())
                } else if (command == "UNDO") {
                    verify(ply == game.state.ply - 1 && game.undo())
                } else if (ply == game.state.ply + 1) {
                    previous = game.state
                    verify(game.submit(MoveRequest(game.state.position.turn, game.state.ply, command)) == null)
                }
                verify(game.state.ply == ply && game.state.position.fen == parts[8])
                when (parts[6]) {
                    "FLAG" -> game.expire()
                    "WHITE", "BLACK" -> game.finish(Decision.RESIGNATION, PlayerColor.valueOf(parts[6]))
                    "AGREED_DRAW" -> game.finish(Decision.AGREED_DRAW)
                    "-" -> Unit
                    else -> throw IOException("Invalid result")
                }
                val status = parts[5].split(':')
                verify(status.size == 3)
                val from = PlayerColor.entries.firstOrNull { it.name == status[0] }
                val action = PeerAction.entries.firstOrNull { it.name == status[1] }
                verify((from == null) == (action == null))
                paused = status[2].toBooleanStrictOrNull() ?: throw IOException("Invalid pause")

                val remaining = limit?.let {
                    val max = it * 60000L + ply * time.increment * 1000L
                    fun ms(i: Int) = parts[i].toLongOrNull()?.takeIf { v -> v in 0..max } ?: throw IOException("Invalid clock")
                    ClockReading(ms(3), ms(4))
                }
                send("ACK $round $ply")
                current.commit(PeerBoard(game.config, game.state, previous, icon, remaining,
                    now() + if (previous == null) 0L else moveWindow, offer = from, round = round,
                    request = action, paused = paused, increment = time.increment))
            }

            if (host) publish("SYNC", null) else applyFrame(receive().text, true)
            if (supportsVoice) launch {
                localVoice.collect { enabled ->
                    events.send(Event(true, if (enabled) "VOICE ON" else "VOICE OFF"))
                }
            }
            while (isActive) {
                val before = game.state
                val active = timer?.takeUnless { before.isFinished || paused }
                val start = checkNotNull(current.value).startsAt
                val event = deferred.removeFirstOrNull() ?: if (active == null) events.receive() else {
                    val wait = active.read(now())[before.position.turn] + (start - now()).coerceAtLeast(0)
                    withTimeoutOrNull(wait) { events.receive() }
                }
                val received = now()
                if (event == null || active?.read(received)?.get(before.position.turn) == 0L) {
                    active?.pause(received)
                    game.expire()
                    request = null
                    offer = null
                    publish("-", null)
                    continue
                }
                if (handleVoice(event)) continue
                if (event.text == "BYE" || event.local && event.text.endsWith(" LEAVE")) {
                    if (event.local) send("BYE")
                    current.value = checkNotNull(current.value).copy(
                        closed = true, pending = false, preview = null, previous = null, remaining = reading()
                    )
                    break
                }
                if (!host) {
                    if (event.local) {
                        previewGuestMove(game, event.text)
                        send("TRY ${event.text}")
                    } else applyFrame(event.text, false)
                    continue
                }
                verify(event.local || event.text.startsWith("TRY "))
                val args = event.text.removePrefix("TRY ").split(' ')
                verify(args.size == 3)
                val actor = if (event.local) color(round) else color(round).other()
                val command = args[2]
                if (args[0] != round.toString() || args[1] != before.ply.toString()) {
                    if (before.isFinished || args[0].toIntOrNull()?.let { it < round } == true) continue
                    if (command == "RESIGN" && args[1].toIntOrNull() == before.ply - 1) {
                        game.finish(Decision.RESIGNATION, actor)
                        timer?.pause(received)
                        request = null
                        offer = null
                        publish("-", null)
                        continue
                    }
                    if (PeerAction.entries.any { it.name == command }) continue
                    throw IOException("Stale move")
                }
                var previous: GameState? = null
                var change = "-"
                val action = PeerAction.entries.firstOrNull { it.name == command }
                when (action) {
                    PeerAction.RESIGN -> if (!before.isFinished) game.finish(Decision.RESIGNATION, actor)
                    PeerAction.DRAW, PeerAction.REMATCH, PeerAction.UNDO, PeerAction.PAUSE,
                    PeerAction.RESUME, PeerAction.RESTART -> {
                        val allowed = when {
                            before.isFinished -> action == PeerAction.REMATCH
                            paused -> action == PeerAction.RESUME
                            action == PeerAction.DRAW -> actor == before.position.turn
                            action == PeerAction.UNDO -> before.ply > 0
                            else -> action == PeerAction.PAUSE || action == PeerAction.RESTART
                        }
                        if (allowed && offer == null) {
                            offer = actor
                            request = action
                        }
                    }
                    PeerAction.CANCEL -> if (offer == actor) {
                        offer = null
                        request = null
                    }
                    PeerAction.DECLINE, PeerAction.ACCEPT -> if (offer == actor.other()) {
                        if (action == PeerAction.ACCEPT) when (request) {
                            PeerAction.PAUSE -> paused = true
                            PeerAction.RESUME -> paused = false
                            PeerAction.UNDO -> {
                                verify(game.undo())
                                timer?.undo()
                                change = "UNDO"
                            }
                            PeerAction.REMATCH, PeerAction.RESTART -> {
                                if (request == PeerAction.REMATCH) round++
                                game = GameSession(config())
                                timer = limit?.let { ChessClock(it, time.increment) }
                                change = "RESET"
                            }
                            PeerAction.DRAW -> game.finish(Decision.AGREED_DRAW)
                            else -> throw IOException("Invalid offer")
                        }
                        offer = null
                        request = null
                    }
                    PeerAction.LEAVE -> throw IOException("Invalid exit")
                    null -> {
                        if (before.isFinished || paused || offer != null) continue
                        verify(command.length in 4..5 &&
                            game.submit(MoveRequest(actor, before.ply, command)) == null)
                        previous = before
                        if (event.local) preview(before, game.state)
                        timer?.moved(actor, received)
                    }
                }
                if (game.state.isFinished && !before.isFinished) {
                    offer = null
                    request = null
                    paused = false
                }
                timer?.pause(received)
                publish(if (previous == null) change else command, previous)
            }
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            val last = current.value ?: throw e
            current.value = last.copy(
                remaining = reading(), disconnected = true, pending = false,
                preview = null, previous = null, offer = null, request = null
            )
        } finally {
            coroutineContext.cancelChildren()
            remoteVoice.value = false
            close()
        }
    }
}

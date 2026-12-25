package com.evglukhov.twobrotherschess.data.bluetooth

import android.bluetooth.BluetoothSocket
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class GamePhase(val seconds: Int? = null) {
    Connected, Three(3), Two(2), One(1), Start, Playing
}

// Each phone keeps its own monotonic clock. The mark travels with the UI state
// so resuming or recreating a screen cannot restart the current second.
internal data class GameTick(
    val phase: GamePhase,
    val startedAt: TimeMark = TimeSource.Monotonic.markNow(),
    val match: PeerGame? = null,
) {
    fun progress(): Float = (startedAt.elapsedNow().inWholeMilliseconds.toFloat() / COUNTDOWN_STEP_MS)
        .coerceIn(0f, 1f)
}

private const val READY = 1
private const val START = 2
private const val ENTER_BOARD = 3
internal const val COUNTDOWN_STEP_MS = 1_000L

// Both players validate the invitation before READY. No shared wall clock is needed.
// START prevents a player entering the board if their peer left during the countdown.
internal suspend fun runGameStart(
    input: InputStream,
    output: OutputStream,
    onPhase: (GameTick) -> Unit,
) {
    suspend fun exchange(signal: Int) = withContext(Dispatchers.IO) {
        output.write(signal)
        output.flush()
        if (input.read() != signal) throw IOException("Peer did not confirm game start")
        TimeSource.Monotonic.markNow()
    }

    suspend fun waitUntil(mark: TimeMark) {
        if (!mark.hasPassedNow()) delay(-mark.elapsedNow())
    }

    // Always schedule from the handshake, even if a frame on the main thread is slow.
    val ready = exchange(READY)
    var next = ready + 350.milliseconds
    waitUntil(next)
    for (phase in listOf(GamePhase.Three, GamePhase.Two, GamePhase.One)) {
        val tick = GameTick(phase, next)
        next += COUNTDOWN_STEP_MS.milliseconds
        if (!next.hasPassedNow()) onPhase(tick)
        waitUntil(next)
    }
    val start = exchange(START)
    onPhase(GameTick(GamePhase.Start, start))
    waitUntil(start + 450.milliseconds)
    // The other player can still leave while the Start banner is visible.
    val playing = exchange(ENTER_BOARD)
    onPhase(GameTick(GamePhase.Playing, playing))
}

internal fun CoroutineScope.startGame(
    socket: BluetoothSocket,
    context: android.content.Context,
    match: PeerGame,
    onPhase: (GameTick) -> Unit,
    onFailure: () -> Unit,
): Job = launch {
    // BluetoothSocket.read blocks until data arrives or the socket is closed.
    val timeout = launch {
        delay(10_000)
        try {
            socket.close()
        } catch (_: IOException) {
            // The peer may have already disconnected.
        }
    }
    try {
        onPhase(GameTick(GamePhase.Connected))
        runGameStart(socket.inputStream, socket.outputStream) { tick ->
            onPhase(if (tick.phase == GamePhase.Playing) tick.copy(match = match) else tick)
        }
        timeout.cancel()
        withContext(Dispatchers.IO) {
            match.playConnected(context, socket)
        }
    } catch (_: IOException) {
        currentCoroutineContext().ensureActive()
        onFailure()
    } finally {
        timeout.cancel()
    }
}

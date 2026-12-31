package com.evglukhov.twobrotherschess.ui.screens.online

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.data.online.OnlineRuntime
import com.evglukhov.twobrotherschess.data.online.OnlineStatus
import com.evglukhov.twobrotherschess.data.online.lan.LanDiscovery
import com.evglukhov.twobrotherschess.data.online.lan.LanRoom
import com.evglukhov.twobrotherschess.data.online.lan.LanServer
import com.evglukhov.twobrotherschess.data.online.lan.wifiAddress
import com.evglukhov.twobrotherschess.protocol.ClientMessage
import com.evglukhov.twobrotherschess.protocol.Limits
import com.evglukhov.twobrotherschess.protocol.ServerEvent
import com.evglukhov.twobrotherschess.protocol.TimeControl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal enum class LanPhase { Menu, Searching, Connecting, Waiting, Playing }

internal data class LanState(
    val phase: LanPhase = LanPhase.Menu,
    val rooms: List<LanRoom> = emptyList(),
    val error: Int? = null,
)

private const val CONNECT_MS = 15_000L

/** Owned by the online lobby, including while the board covers it. */
internal class LanViewModel(private val app: Application) : AndroidViewModel(app) {
    val state = MutableStateFlow(LanState())
    private val client = OnlineRuntime.client
    private var task: Job? = null

    fun remoteSearch() { state.value = LanState(LanPhase.Searching) }

    fun gameStarted() {
        if (state.value.phase == LanPhase.Searching) task?.cancel()
        state.value = LanState(LanPhase.Playing)
    }

    fun remoteCreate() { state.value = LanState(LanPhase.Connecting) }

    fun cancel() {
        task?.cancel()
        task = null
        state.value = LanState()
    }

    fun search() = runSession(LanPhase.Searching) {
        LanDiscovery(app).browse().collect { state.value = LanState(LanPhase.Searching, it) }
    }

    fun host(name: String, options: OnlineLobbyUiState) = runSession(LanPhase.Connecting) { ip ->
        val server = LanServer(ip)
        try {
            val port = server.start()
            val create = ClientMessage.CreateRoom(
                TimeControl(options.minutes, options.incrementSeconds), options.preferredColor,
            )
            play(name, "ws://$ip:$port/ws", create, server, port)
        } finally {
            server.stop()
        }
    }

    fun join(name: String, match: LanRoom) = runSession(LanPhase.Connecting) {
        play(name, match.url, ClientMessage.JoinRoom(match.room.roomId))
    }

    private fun runSession(phase: LanPhase, action: suspend CoroutineScope.(String) -> Unit) {
        val old = task
        old?.cancel()
        state.value = LanState(phase)
        task = viewModelScope.launch {
            old?.join()
            val result = runCatching {
                val ip = app.wifiAddress()?.hostAddress ?: return@runCatching R.string.lan_network
                coroutineScope { action(ip) }
                null
            }
            val failure = result.exceptionOrNull()
            if (failure is CancellationException) throw failure
            val error = when (failure) {
                null -> result.getOrNull()
                is SecurityException -> R.string.lan_permission
                else -> R.string.lan_failed
            }
            state.value = LanState(if (phase == LanPhase.Searching) phase else LanPhase.Menu, error = error)
        }
    }

    private suspend fun CoroutineScope.play(
        name: String,
        url: String,
        command: ClientMessage,
        server: LanServer? = null,
        port: Int = 0,
    ) {
        val inbox = Channel<ServerEvent>(Channel.BUFFERED)
        val listener = launch(start = CoroutineStart.UNDISPATCHED) { client.events.collect { inbox.send(it) } }
        var ad: Job? = null
        try {
            client.connectLan(name.trim().take(Limits.MAX_NAME_LENGTH).ifBlank { "Player" }, url, server?.hub)
            val first = withTimeoutOrNull(CONNECT_MS) {
                check(inbox.receive() is ServerEvent.Welcome)
                check(client.send(command))
                inbox.receive()
            }
            if (server != null) {
                val room = (first as ServerEvent.RoomList).rooms.single()
                ad = launch {
                    LanDiscovery(app).advertise(room, port).collect {
                        state.value = LanState(LanPhase.Waiting)
                    }
                }
                while (inbox.receive() !is ServerEvent.GameStarted) {
                    check(client.status.value == OnlineStatus.Connected)
                }
            } else {
                check(first is ServerEvent.GameStarted)
            }
            state.value = LanState(LanPhase.Playing)
        } finally {
            listener.cancel()
            ad?.cancel()
            if (state.value.phase != LanPhase.Playing) client.disconnect()
        }
        client.status.first { it == OnlineStatus.Disconnected }
    }

    override fun onCleared() {
        if (state.value.phase in listOf(LanPhase.Connecting, LanPhase.Waiting, LanPhase.Playing)) client.disconnect()
    }
}

package com.evglukhov.twobrotherschess.ui.screens.online

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.evglukhov.twobrotherschess.data.online.OnlineClient
import com.evglukhov.twobrotherschess.data.online.OnlineRuntime
import com.evglukhov.twobrotherschess.data.online.OnlineStatus
import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.data.bluetooth.PeerTime
import com.evglukhov.twobrotherschess.data.bluetooth.Side
import com.evglukhov.twobrotherschess.protocol.ClientMessage
import com.evglukhov.twobrotherschess.protocol.Limits
import com.evglukhov.twobrotherschess.protocol.RoomInfo
import com.evglukhov.twobrotherschess.protocol.ServerEvent
import com.evglukhov.twobrotherschess.protocol.TimeControl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OnlineLobbyUiState(
    val serverUrl: String = OnlineClient.DEFAULT_URL,
    val playerName: String = "",
    val status: OnlineStatus = OnlineStatus.Disconnected,
    val playerId: String? = null,
    val rooms: List<RoomInfo> = emptyList(),
    val waitingRoomId: String? = null,
    val error: String? = null,
    val preferredColor: PlayerColor = PlayerColor.WHITE,
    val minutes: Int? = 5,
    val side: Side = Side.Random,
    val incrementSeconds: Int = 0,
) {
    val validTime: Boolean get() = minutes == null || minutes in Limits.MIN_MINUTES..Limits.MAX_MINUTES
}

/** Лобби онлайн-игры: создание открытой игры, список и вход. */
class OnlineLobbyViewModel : ViewModel() {
    private val client = OnlineRuntime.client
    private val _uiState = MutableStateFlow(OnlineLobbyUiState())
    val uiState: StateFlow<OnlineLobbyUiState> = _uiState

    init {
        viewModelScope.launch {
            client.status.collect { status ->
                _uiState.update { state ->
                    if (status == OnlineStatus.Disconnected) {
                        state.copy(status = status, rooms = emptyList(), waitingRoomId = null)
                    } else state.copy(status = status)
                }
            }
        }
        viewModelScope.launch {
            client.events.collect { event -> onEvent(event) }
        }
    }

    fun updateName(value: String) = _uiState.update { it.copy(playerName = value.take(Limits.MAX_NAME_LENGTH)) }

    private var createOnWelcome = false

    fun connect(create: Boolean = false) {
        val state = _uiState.value
        if (state.serverUrl.isBlank()) return
        createOnWelcome = create
        _uiState.update { it.copy(error = null, rooms = emptyList(), waitingRoomId = null) }
        client.connect(state.serverUrl, state.playerName)
    }

    fun refresh() {
        client.send(ClientMessage.ListRooms)
    }

    internal fun configure(time: PeerTime, side: Side): OnlineLobbyUiState {
        val color = if (side.resolveHost(Side.Random) == Side.White) PlayerColor.WHITE else PlayerColor.BLACK
        _uiState.update {
            it.copy(
                side = side,
                preferredColor = color,
                minutes = time.minutes.takeIf { minutes -> minutes > 0 },
                incrementSeconds = time.increment,
                error = null,
            )
        }
        return _uiState.value
    }

    private fun createGame() {
        val state = _uiState.value
        if (!state.validTime) return
        client.send(
            ClientMessage.CreateRoom(
                control = TimeControl(minutes = state.minutes, incrementSeconds = state.incrementSeconds),
                color = state.preferredColor,
            ),
        )
    }

    fun join(roomId: String) {
        client.send(ClientMessage.JoinRoom(roomId))
    }

    fun leaveOnline() {
        createOnWelcome = false
        client.disconnect()
        _uiState.update {
            it.copy(rooms = emptyList(), waitingRoomId = null, playerId = null, error = null)
        }
    }

    private fun onEvent(event: ServerEvent) {
        if (client.isLan) return
        when (event) {
            is ServerEvent.Welcome -> {
                _uiState.update { it.copy(playerId = event.playerId, error = null) }
                if (createOnWelcome) createGame() else refresh()
                createOnWelcome = false
            }

            is ServerEvent.RoomList -> {
                val me = _uiState.value.playerId
                val waiting = event.rooms.firstOrNull { it.hostId == me }?.roomId
                _uiState.update { it.copy(rooms = event.rooms, waitingRoomId = waiting) }
            }

            is ServerEvent.RoomUnavailable -> _uiState.update { it.copy(error = event.reason) }
            is ServerEvent.Failure -> _uiState.update { it.copy(error = event.reason) }
            else -> Unit
        }
    }
}

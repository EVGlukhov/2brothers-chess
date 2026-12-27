package com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby

import com.evglukhov.twobrotherschess.data.bluetooth.Side
import com.evglukhov.twobrotherschess.data.bluetooth.startGame
import com.evglukhov.twobrotherschess.data.bluetooth.InvitationDecision
import android.app.Application
import com.evglukhov.twobrotherschess.data.bluetooth.PeerTime
import com.evglukhov.twobrotherschess.data.bluetooth.PeerGame
import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.ui.screens.settings.AppPreferences
import com.evglukhov.twobrotherschess.ui.screens.settings.Preference
import com.evglukhov.twobrotherschess.ui.screens.settings.CUSTOM_PHOTO
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameService
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameBeacon
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameBeaconStartResult
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameServer
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameServerStartResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BluetoothLobbyViewModel(application: Application) : AndroidViewModel(application) {
    private val wifi = com.evglukhov.twobrotherschess.data.wifi.WifiRooms(application)
    private var advertisedRoom: java.util.UUID? = null

    internal fun publishWifi() {
        val room = advertisedRoom ?: return
        wifi.start(room, { message ->
            _uiState.update { if (it.status == BluetoothLobbyStatus.Hosting) it.copy(wifiStatus = message) else it }
        })
    }

    private fun stopAdvertising() {
        advertisedRoom = null
        wifi.stop()
        gameBeacon.stop()
    }

    private val gameServer = BluetoothGameServer(application)
    private val gameBeacon = BluetoothGameBeacon(application)

    private val _uiState = MutableStateFlow(BluetoothLobbyUiState())
    internal val uiState: StateFlow<BluetoothLobbyUiState> = _uiState.asStateFlow()

    private var hostingTimeoutJob: Job? = null
    private var startJob: Job? = null

    internal fun chooseTime(time: PeerTime) {
        _uiState.update { it.copy(control = time) }
    }

    internal fun onVisibilityRequestStarted(choice: Side) {
        _uiState.update { it.copy(error = null, hostSide = choice, showDeclined = false) }
    }

    fun onVisibilityPermissionDenied() {
        _uiState.update {
            it.copy(
                status = BluetoothLobbyStatus.Idle,
                error = BluetoothLobbyError.VisibilityNotEnabled,
                hostingSecondsRemaining = null
            )
        }
    }

    fun cancelHosting() {
        stopHostingResources()
        _uiState.update {
            it.copy(
                status = BluetoothLobbyStatus.Idle,
                error = null,
                hostingSecondsRemaining = null
            )
        }
    }

    fun onDiscoverabilityResult(durationSeconds: Int) {
        if (durationSeconds <= 0) {
            onVisibilityPermissionDenied()
            return
        }

        startHosting(durationSeconds)
    }

    fun sendInvitationDecision(accepted: Boolean) {
        val invitation = _uiState.value.status
            as? BluetoothLobbyStatus.IncomingInvitation
            ?: return

        if (invitation.isSendingDecision) return

        _uiState.update {
            it.copy(
                status = invitation.copy(sendingAcceptance = accepted),
                error = null
            )
        }

        gameServer.sendInvitationDecision(
            decision = if (accepted) InvitationDecision.forHost(_uiState.value.hostSide)
                else InvitationDecision.Declined,
            onSent = { socket ->
                if (accepted) {
                    val prefs = AppPreferences.read(getApplication<Application>().getSharedPreferences(AppPreferences.FILE, 0).all)
                    startJob = viewModelScope.startGame(
                        context = getApplication<Application>(),
                        socket = socket,
                        match = PeerGame(
                            true, if (_uiState.value.hostSide == Side.White) PlayerColor.WHITE else PlayerColor.BLACK,
                            prefs.playerName,
                            control = _uiState.value.control,
                            avatar = prefs[Preference.Avatar].takeIf { it < CUSTOM_PHOTO } ?: -1,
                        ),
                        onPhase = { tick ->
                            _uiState.update {
                                it.copy(status = BluetoothLobbyStatus.InvitationAccepted(tick))
                            }
                        },
                        onFailure = ::connectionFailed
                    )
                } else {
                    stopHostingResources()
                    _uiState.update {
                        it.copy(status = BluetoothLobbyStatus.Idle, showDeclined = true)
                    }
                    viewModelScope.launch {
                        delay(2500)
                        _uiState.update { it.copy(showDeclined = false) }
                    }
                }
            },
            onError = { connectionFailed() }
        )
    }

    private fun connectionFailed() {
        stopHostingResources()
        _uiState.update {
            it.copy(
                status = BluetoothLobbyStatus.Idle,
                error = BluetoothLobbyError.ServerFailed,
                hostingSecondsRemaining = null
            )
        }
    }

    private fun startHosting(durationSeconds: Int) {
        val preference = _uiState.value.hostSide
        val gameId = BluetoothGameService.room(preference, durationSeconds, _uiState.value.control)
        val beaconResult = gameBeacon.start(
            gameId = gameId,
            onError = {
                stopHostingResources()
                _uiState.update { current ->
                    current.copy(
                        status = BluetoothLobbyStatus.Idle,
                        error = BluetoothLobbyError.AdvertisingFailed,
                        hostingSecondsRemaining = null
                    )
                }
            }
        )
        val beaconError = beaconResult.toLobbyError()

        if (beaconError != null) {
            stopHostingResources()
            _uiState.update {
                it.copy(
                    status = BluetoothLobbyStatus.Idle,
                    error = beaconError,
                    hostingSecondsRemaining = null
                )
            }
            return
        }

        val serverResult = gameServer.start(
            gameId = gameId,
            onConnected = { guestPreference ->
                val hostSide = preference.resolveHost(guestPreference)
                stopHostingTimeout()
                stopAdvertising()
                _uiState.update {
                    it.copy(
                        hostSide = hostSide,
                        status = BluetoothLobbyStatus.IncomingInvitation(),
                        error = null,
                        hostingSecondsRemaining = null
                    )
                }
            },
            onError = {
                stopHostingResources()
                _uiState.update {
                    it.copy(
                        status = BluetoothLobbyStatus.Idle,
                        error = BluetoothLobbyError.ServerFailed,
                        hostingSecondsRemaining = null
                    )
                }
            }
        )
        val serverError = serverResult.toLobbyError()

        if (serverError != null) {
            stopHostingResources()
            _uiState.update {
                it.copy(
                    status = BluetoothLobbyStatus.Idle,
                    error = serverError,
                    hostingSecondsRemaining = null
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                status = BluetoothLobbyStatus.Hosting,
                error = null,
                hostingSecondsRemaining = durationSeconds
            )
        }

        advertisedRoom = gameId
        publishWifi()
        hostingTimeoutJob = viewModelScope.launch {
            var remainingSeconds = durationSeconds
            while (remainingSeconds > 0) {
                delay(1_000L)
                remainingSeconds--
                _uiState.update { current ->
                    if (current.status == BluetoothLobbyStatus.Hosting) {
                        current.copy(hostingSecondsRemaining = remainingSeconds)
                    } else {
                        current
                    }
                }
            }
            hostingTimeoutJob = null
            stopAdvertising()
            gameServer.stop()
            _uiState.update { current ->
                if (current.status == BluetoothLobbyStatus.Hosting) {
                    current.copy(
                        status = BluetoothLobbyStatus.Idle,
                        hostingSecondsRemaining = null
                    )
                } else {
                    current
                }
            }
        }
    }

    private fun stopHostingTimeout() {
        hostingTimeoutJob?.cancel()
        hostingTimeoutJob = null
    }

    private fun stopHostingResources() {
        startJob?.cancel()
        startJob = null
        stopHostingTimeout()
        stopAdvertising()
        gameServer.stop()
    }

    override fun onCleared() {
        stopHostingResources()
    }

    private fun BluetoothGameBeaconStartResult.toLobbyError(): BluetoothLobbyError? =
        when (this) {
            BluetoothGameBeaconStartResult.STARTED -> null
            BluetoothGameBeaconStartResult.BLUETOOTH_UNAVAILABLE ->
                BluetoothLobbyError.BluetoothUnavailable
            BluetoothGameBeaconStartResult.ADVERTISING_UNAVAILABLE ->
                BluetoothLobbyError.AdvertisingUnavailable
            BluetoothGameBeaconStartResult.BLUETOOTH_DISABLED ->
                BluetoothLobbyError.BluetoothDisabled
            BluetoothGameBeaconStartResult.PERMISSION_DENIED ->
                BluetoothLobbyError.PermissionDenied
            BluetoothGameBeaconStartResult.ALREADY_ADVERTISING,
            BluetoothGameBeaconStartResult.START_FAILED ->
                BluetoothLobbyError.AdvertisingFailed
        }

    private fun BluetoothGameServerStartResult.toLobbyError(): BluetoothLobbyError? =
        when (this) {
            BluetoothGameServerStartResult.STARTED -> null
            BluetoothGameServerStartResult.BLUETOOTH_UNAVAILABLE ->
                BluetoothLobbyError.BluetoothUnavailable
            BluetoothGameServerStartResult.BLUETOOTH_DISABLED ->
                BluetoothLobbyError.BluetoothDisabled
            BluetoothGameServerStartResult.PERMISSION_DENIED ->
                BluetoothLobbyError.PermissionDenied
            BluetoothGameServerStartResult.ALREADY_RUNNING ->
                BluetoothLobbyError.ServerAlreadyRunning
        }
}

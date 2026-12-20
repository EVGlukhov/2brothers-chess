package com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby

import android.app.Application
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
    private val gameServer = BluetoothGameServer(application)
    private val gameBeacon = BluetoothGameBeacon(application)

    private val _uiState = MutableStateFlow(BluetoothLobbyUiState())
    internal val uiState: StateFlow<BluetoothLobbyUiState> = _uiState.asStateFlow()

    private var hostingTimeoutJob: Job? = null

    fun onVisibilityRequestStarted() {
        _uiState.update { it.copy(error = null) }
    }

    fun onVisibilityPermissionDenied() {
        _uiState.update {
            it.copy(
                status = BluetoothLobbyStatus.Idle,
                error = BluetoothLobbyError.VisibilityNotEnabled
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
                status = invitation.copy(isSendingDecision = true),
                error = null
            )
        }

        gameServer.sendInvitationDecision(
            accepted = accepted,
            onSent = {
                if (accepted) {
                    _uiState.update {
                        it.copy(
                            status = BluetoothLobbyStatus.InvitationAccepted,
                            error = null
                        )
                    }
                } else {
                    stopHostingResources()
                    _uiState.update {
                        it.copy(
                            status = BluetoothLobbyStatus.Idle,
                            error = null
                        )
                    }
                }
            },
            onError = {
                stopHostingResources()
                _uiState.update {
                    it.copy(
                        status = BluetoothLobbyStatus.Idle,
                        error = BluetoothLobbyError.ServerFailed
                    )
                }
            }
        )
    }

    private fun startHosting(durationSeconds: Int) {
        val beaconResult = gameBeacon.start(
            onError = {
                stopHostingResources()
                _uiState.update { current ->
                    current.copy(
                        status = BluetoothLobbyStatus.Idle,
                        error = BluetoothLobbyError.AdvertisingFailed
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
                    error = beaconError
                )
            }
            return
        }

        val serverResult = gameServer.start(
            onConnected = {
                stopHostingTimeout()
                gameBeacon.stop()
                _uiState.update {
                    it.copy(
                        status = BluetoothLobbyStatus.IncomingInvitation(),
                        error = null
                    )
                }
            },
            onError = {
                stopHostingResources()
                _uiState.update {
                    it.copy(
                        status = BluetoothLobbyStatus.Idle,
                        error = BluetoothLobbyError.ServerFailed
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
                    error = serverError
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                status = BluetoothLobbyStatus.Hosting,
                error = null
            )
        }

        hostingTimeoutJob = viewModelScope.launch {
            delay(durationSeconds.toLong() * 1_000L)
            hostingTimeoutJob = null
            gameBeacon.stop()
            gameServer.stop()
            _uiState.update { current ->
                if (current.status == BluetoothLobbyStatus.Hosting) {
                    current.copy(status = BluetoothLobbyStatus.Idle)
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
        stopHostingTimeout()
        gameBeacon.stop()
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

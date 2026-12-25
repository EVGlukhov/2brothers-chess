package com.evglukhov.twobrotherschess.ui.screens.findgame

import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameService
import com.evglukhov.twobrotherschess.data.bluetooth.Side
import android.app.Application
import com.evglukhov.twobrotherschess.data.bluetooth.PeerGame
import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.ui.screens.settings.AppPreferences
import com.evglukhov.twobrotherschess.ui.screens.settings.Preference
import com.evglukhov.twobrotherschess.ui.screens.settings.CUSTOM_PHOTO
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.evglukhov.twobrotherschess.data.bluetooth.startGame
import kotlinx.coroutines.Job
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothDeviceScanner
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameClient
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameClientStartResult
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothScanStartResult
import com.evglukhov.twobrotherschess.data.bluetooth.NearbyBluetoothDevice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class FindGameViewModel(application: Application) : AndroidViewModel(application) {

    private val scanner = BluetoothDeviceScanner(application)
    private val client = BluetoothGameClient(application)
    private var startJob: Job? = null

    private val _uiState = MutableStateFlow(FindGameUiState())
    internal val uiState: StateFlow<FindGameUiState> = _uiState.asStateFlow()

    fun onSearchPermissionResult(granted: Boolean) {
        if (!granted) {
            _uiState.value = FindGameUiState(
                scan = ScanState.Failed(ScanError.PermissionDenied)
            )
            return
        }

        startSearch()
    }

    private fun startSearch() {
        _uiState.update {
            it.copy(
                scan = ScanState.Scanning,
                devices = emptyList(),
                connection = ConnectionState.Idle
            )
        }

        val result = scanner.startDiscovery(
            onDeviceFound = { device ->
                _uiState.update { current ->
                    current.copy(devices = current.devices + device)
                }
            },
            onDiscoveryFinished = {
                _uiState.update { current ->
                    current.copy(scan = ScanState.Finished)
                }
            },
            onScanError = { _ ->
                _uiState.update { current ->
                    current.copy(
                        scan = ScanState.Failed(ScanError.StartFailed)
                    )
                }
            }
        )

        val error = result.toScanError()
        if (error != null) {
            _uiState.update { current ->
                current.copy(scan = ScanState.Failed(error))
            }
        }
    }

    internal fun clearConnectionError() {
        _uiState.update { current ->
            if (current.connection is ConnectionState.Failed) {
                current.copy(connection = ConnectionState.Idle)
            } else current
        }
    }

    fun connectToDevice(device: NearbyBluetoothDevice, preference: Side) {
        if (!_uiState.value.canConnect) return

        scanner.stopDiscovery()

        val deviceName = device.name ?: device.address
        _uiState.update { current ->
            current.copy(
                scan = ScanState.Finished,
                connection = ConnectionState.Connecting(deviceName)
            )
        }

        val result = client.connect(
            address = device.address,
            gameId = device.gameId,
            guestPreference = preference,
            onConnected = { socket ->
                _uiState.update { current ->
                    current.copy(
                        connection =
                            ConnectionState.WaitingForHostDecision(deviceName)
                    )
                }

                client.awaitInvitationDecision(
                    onDecision = { decision ->
                        val assigned = decision.guestSide
                        val expected = device.assignedSide ?: preference.takeIf {
                            device.guestCanChoose && it != Side.Random
                        }
                        if (assigned == null || (expected != null && expected != assigned)) {
                            failConnection(
                                if (assigned == null) ConnectionError.InvitationDeclined
                                else ConnectionError.ConnectionFailed
                            )
                            client.stop()
                        } else {
                            val prefs = AppPreferences.read(getApplication<Application>().getSharedPreferences(AppPreferences.FILE, 0).all)
                            startJob = viewModelScope.startGame(
                                context = getApplication<Application>(),
                                socket = socket,
                                match = PeerGame(
                                    false, if (assigned == Side.White) PlayerColor.WHITE else PlayerColor.BLACK,
                                    prefs.playerName,
                                    avatar = prefs[Preference.Avatar].takeIf { it < CUSTOM_PHOTO } ?: -1,
                                ).apply { advertised = BluetoothGameService.timeFor(device.gameId) },
                                onPhase = { tick ->
                                    _uiState.update { current ->
                                        current.copy(
                                            guestSide = assigned,
                                            connection = ConnectionState.Accepted(tick)
                                        )
                                    }
                                },
                                onFailure = {
                                    client.stop()
                                    failConnection(ConnectionError.ConnectionFailed)
                                }
                            )
                        }
                    },
                    onError = {
                        failConnection(ConnectionError.ConnectionFailed)
                        client.stop()
                    }
                )
            },
            onError = {
                failConnection(ConnectionError.ConnectionFailed)
            }
        )

        val error = result.toConnectionError()
        if (error != null) {
            failConnection(error)
        }
    }

    private fun failConnection(error: ConnectionError) {
        _uiState.update { current ->
            current.copy(connection = ConnectionState.Failed(error))
        }
    }

    fun leaveGame() {
        startJob?.cancel()
        startJob = null
        client.stop()
        _uiState.update { it.copy(connection = ConnectionState.Idle) }
    }

    override fun onCleared() {
        scanner.stopDiscovery()
        client.stop()
    }

    private fun BluetoothScanStartResult.toScanError(): ScanError? =
        when (this) {
            BluetoothScanStartResult.STARTED -> null
            BluetoothScanStartResult.BLUETOOTH_UNAVAILABLE ->
                ScanError.BluetoothUnavailable

            BluetoothScanStartResult.BLUETOOTH_DISABLED ->
                ScanError.BluetoothDisabled

            BluetoothScanStartResult.PERMISSION_DENIED ->
                ScanError.PermissionDenied

            BluetoothScanStartResult.LOCATION_SERVICES_DISABLED ->
                ScanError.LocationServicesDisabled

            BluetoothScanStartResult.ALREADY_SCANNING ->
                ScanError.AlreadyScanning

            BluetoothScanStartResult.START_FAILED ->
                ScanError.StartFailed
        }

    private fun BluetoothGameClientStartResult.toConnectionError(): ConnectionError? =
        when (this) {
            BluetoothGameClientStartResult.STARTED -> null
            BluetoothGameClientStartResult.BLUETOOTH_UNAVAILABLE ->
                ConnectionError.BluetoothUnavailable

            BluetoothGameClientStartResult.BLUETOOTH_DISABLED ->
                ConnectionError.BluetoothDisabled

            BluetoothGameClientStartResult.PERMISSION_DENIED ->
                ConnectionError.PermissionDenied

            BluetoothGameClientStartResult.ALREADY_ACTIVE ->
                ConnectionError.AlreadyActive

            BluetoothGameClientStartResult.INVALID_ADDRESS ->
                ConnectionError.InvalidAddress
        }
}
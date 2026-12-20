package com.evglukhov.twobrotherschess.ui.screens.findgame

import android.app.Application
import androidx.lifecycle.AndroidViewModel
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

    fun connectToDevice(device: NearbyBluetoothDevice) {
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
            onConnected = {
                _uiState.update { current ->
                    current.copy(
                        connection =
                            ConnectionState.WaitingForHostDecision(deviceName)
                    )
                }

                client.awaitInvitationDecision(
                    onDecision = { accepted ->
                        if (accepted) {
                            _uiState.update { current ->
                                current.copy(
                                    connection = ConnectionState.Accepted
                                )
                            }
                        } else {
                            failConnection(ConnectionError.InvitationDeclined)
                            client.stop()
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
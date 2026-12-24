package com.evglukhov.twobrotherschess.ui.screens.findgame

import com.evglukhov.twobrotherschess.data.bluetooth.GameTick
import com.evglukhov.twobrotherschess.data.bluetooth.Side
import com.evglukhov.twobrotherschess.data.bluetooth.NearbyBluetoothDevice

internal sealed class ScanState {
    object Idle : ScanState()
    object Scanning : ScanState()
    object Finished : ScanState()
    data class Failed(val error: ScanError) : ScanState()
}


internal enum class ScanError {
    PermissionDenied,
    BluetoothUnavailable,
    BluetoothDisabled,
    LocationServicesDisabled,
    AlreadyScanning,
    StartFailed
}

internal sealed class ConnectionState {
    object Idle : ConnectionState()
    data class Connecting(val deviceName: String) : ConnectionState()
    data class WaitingForHostDecision(val deviceName: String) : ConnectionState()
    data class Accepted(val tick: GameTick) : ConnectionState()
    data class Failed(val error: ConnectionError) : ConnectionState()
}

internal enum class ConnectionError {
    BluetoothUnavailable,
    BluetoothDisabled,
    PermissionDenied,
    AlreadyActive,
    InvalidAddress,
    ConnectionFailed,
    InvitationDeclined
}

internal data class FindGameUiState(
    val scan: ScanState = ScanState.Idle,
    val devices: List<NearbyBluetoothDevice> = emptyList(),
    val connection: ConnectionState = ConnectionState.Idle,
    val guestSide: Side = Side.Black
) {
    val canConnect: Boolean
        get() = connection is ConnectionState.Idle ||
                connection is ConnectionState.Failed

    val canSearchAgain: Boolean
        get() = (scan is ScanState.Idle || scan is ScanState.Finished ||
                scan is ScanState.Failed) && canConnect

    val noDevicesFound: Boolean
        get() = scan is ScanState.Finished && devices.isEmpty()
}
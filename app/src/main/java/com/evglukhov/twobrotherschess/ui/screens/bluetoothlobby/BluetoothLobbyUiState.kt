package com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby

import com.evglukhov.twobrotherschess.data.bluetooth.PeerTime
import com.evglukhov.twobrotherschess.data.bluetooth.GameTick
import com.evglukhov.twobrotherschess.data.bluetooth.Side

internal sealed class BluetoothLobbyStatus {
    object Idle : BluetoothLobbyStatus()
    object Hosting : BluetoothLobbyStatus()
    data class IncomingInvitation(
        val sendingAcceptance: Boolean? = null
    ) : BluetoothLobbyStatus() {
        val isSendingDecision get() = sendingAcceptance != null
    }

    data class InvitationAccepted(val tick: GameTick) : BluetoothLobbyStatus()
}

internal enum class BluetoothLobbyError {
    VisibilityNotEnabled,
    BluetoothUnavailable,
    BluetoothDisabled,
    PermissionDenied,
    AdvertisingUnavailable,
    AdvertisingFailed,
    ServerAlreadyRunning,
    ServerFailed
}

internal data class BluetoothLobbyUiState(
    val control: PeerTime = PeerTime(5),
    val status: BluetoothLobbyStatus = BluetoothLobbyStatus.Idle,
    val error: BluetoothLobbyError? = null,
    val hostingSecondsRemaining: Int? = null,
    val hostSide: Side = Side.White,
    val wifiStatus: Int? = null,
    val showDeclined: Boolean = false
)

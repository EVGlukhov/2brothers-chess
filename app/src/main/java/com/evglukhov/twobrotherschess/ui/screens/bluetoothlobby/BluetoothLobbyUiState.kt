package com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby

internal sealed class BluetoothLobbyStatus {
    object Idle : BluetoothLobbyStatus()
    object Hosting : BluetoothLobbyStatus()
    data class IncomingInvitation(
        val isSendingDecision: Boolean = false
    ) : BluetoothLobbyStatus()

    object InvitationAccepted : BluetoothLobbyStatus()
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
    val status: BluetoothLobbyStatus = BluetoothLobbyStatus.Idle,
    val error: BluetoothLobbyError? = null,
    val hostingSecondsRemaining: Int? = null
)

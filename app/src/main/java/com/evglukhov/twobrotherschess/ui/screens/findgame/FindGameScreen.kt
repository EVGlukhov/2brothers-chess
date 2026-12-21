package com.evglukhov.twobrotherschess.ui.screens.findgame

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.data.bluetooth.NearbyBluetoothDevice
import com.evglukhov.twobrotherschess.ui.components.ChessBodyText
import com.evglukhov.twobrotherschess.ui.components.ChessCard
import com.evglukhov.twobrotherschess.ui.components.ChessCardTitle
import com.evglukhov.twobrotherschess.ui.components.ChessPrimaryButton
import com.evglukhov.twobrotherschess.ui.components.ChessScreenTitle
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme

@Composable
internal fun FindGameScreen(
    uiState: FindGameUiState,
    onBackClick: () -> Unit,
    onOpenBoardClick: () -> Unit,
    onSearchAgain: () -> Unit,
    onDeviceClick: (NearbyBluetoothDevice) -> Unit,
    modifier: Modifier = Modifier
) {
    val scanErrorString =
        (uiState.scan as? ScanState.Failed)?.error?.let { error ->
            when (error) {
                ScanError.PermissionDenied -> R.string.bluetooth_permissions_required
                ScanError.BluetoothUnavailable -> R.string.bluetooth_not_supported
                ScanError.BluetoothDisabled -> R.string.bluetooth_is_off
                ScanError.LocationServicesDisabled ->
                    R.string.bluetooth_location_services_required

                ScanError.AlreadyScanning -> R.string.bluetooth_scan_already_running
                ScanError.StartFailed -> R.string.bluetooth_scan_failed
            }
        }

    val connectionErrorString =
        (uiState.connection as? ConnectionState.Failed)?.error?.let { error ->
            when (error) {
                ConnectionError.BluetoothUnavailable -> R.string.bluetooth_not_supported
                ConnectionError.BluetoothDisabled -> R.string.bluetooth_is_off
                ConnectionError.PermissionDenied -> R.string.bluetooth_permissions_required
                ConnectionError.AlreadyActive ->
                    R.string.bluetooth_connection_already_active

                ConnectionError.InvalidAddress ->
                    R.string.bluetooth_invalid_device_address

                ConnectionError.ConnectionFailed ->
                    R.string.bluetooth_connection_failed

                ConnectionError.InvitationDeclined ->
                    R.string.bluetooth_invitation_declined
            }
        }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.Start
    ) {
        TextButton(onClick = onBackClick) {
            Text(stringResource(R.string.back))
        }

        ChessScreenTitle(stringResource(R.string.find_nearby_game))

        if (uiState.canSearchAgain) {
            ChessPrimaryButton(onClick = {
                onSearchAgain()
            }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.search_again))
            }
        }

        if (scanErrorString != null) {
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessBodyText(stringResource(scanErrorString))
            }
        }

        connectionErrorString?.let { messageId ->
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessBodyText(stringResource(messageId))
            }
        }

        when (val connection = uiState.connection) {
            ConnectionState.Idle -> Unit

            is ConnectionState.Connecting -> {
                ChessCard(modifier = Modifier.fillMaxWidth()) {
                    ChessCardTitle(stringResource(R.string.connecting_to_player))
                    ChessBodyText(connection.deviceName)
                }
            }

            is ConnectionState.WaitingForHostDecision -> {
                ChessCard(modifier = Modifier.fillMaxWidth()) {
                    ChessCardTitle(stringResource(R.string.connection_established))
                    ChessBodyText(
                        stringResource(R.string.bluetooth_waiting_for_host_decision)
                    )
                }
            }

            ConnectionState.Accepted -> {
                ChessCard(modifier = Modifier.fillMaxWidth()) {
                    ChessCardTitle(stringResource(R.string.connection_established))
                    ChessBodyText(
                        stringResource(R.string.bluetooth_connected_waiting_for_game)
                    )
                    ChessPrimaryButton(
                        onClick = onOpenBoardClick,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.open_chessboard))
                    }
                }
            }

            is ConnectionState.Failed -> Unit
        }

        if (uiState.scan is ScanState.Scanning) {
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessCardTitle(stringResource(R.string.scanning_nearby))
                ChessBodyText(stringResource(R.string.keep_bluetooth_on_and_stay_nearby))
            }
        }

        if (uiState.devices.isNotEmpty()) {
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessCardTitle(stringResource(R.string.nearby_devices))
                uiState.devices.forEach { device ->
                    TextButton(
                        onClick = { onDeviceClick(device) },
                        enabled = uiState.canConnect
                    ) {
                        Text(device.name ?: device.address)
                    }
                }
            }
        }

        if (uiState.noDevicesFound) {
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessBodyText(stringResource(R.string.no_nearby_devices_found))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FindGameScreenPreview() {
    TwoBrothersChessTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            FindGameScreen(
                uiState = FindGameUiState(),
                onBackClick = {},
                onOpenBoardClick = {},
                onSearchAgain = {},
                onDeviceClick = {}
            )
        }
    }
}
package com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby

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
import com.evglukhov.twobrotherschess.ui.components.ChessBodyText
import com.evglukhov.twobrotherschess.ui.components.ChessCard
import com.evglukhov.twobrotherschess.ui.components.ChessCardTitle
import com.evglukhov.twobrotherschess.ui.components.ChessPrimaryButton
import com.evglukhov.twobrotherschess.ui.components.ChessScreenTitle
import com.evglukhov.twobrotherschess.ui.components.ChessSecondaryButton
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme

@Composable
internal fun BluetoothLobbyScreen(
    uiState: BluetoothLobbyUiState,
    onBackClick: () -> Unit,
    onFindGameClick: () -> Unit,
    onOpenBoardClick: () -> Unit,
    onCreateGameClick: () -> Unit,
    onSendInvitationDecision: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val errorMessage = uiState.error?.let { error ->
        when (error) {
            BluetoothLobbyError.VisibilityNotEnabled ->
                R.string.bluetooth_visibility_not_enabled
            BluetoothLobbyError.BluetoothUnavailable ->
                R.string.bluetooth_not_supported
            BluetoothLobbyError.BluetoothDisabled ->
                R.string.bluetooth_is_off
            BluetoothLobbyError.PermissionDenied ->
                R.string.bluetooth_permissions_required
            BluetoothLobbyError.AdvertisingUnavailable ->
                R.string.bluetooth_le_advertising_not_supported
            BluetoothLobbyError.AdvertisingFailed ->
                R.string.bluetooth_advertising_failed
            BluetoothLobbyError.ServerAlreadyRunning ->
                R.string.bluetooth_server_already_running
            BluetoothLobbyError.ServerFailed ->
                R.string.bluetooth_server_failed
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

        ChessScreenTitle(stringResource(R.string.play_together_nearby))
        ChessBodyText(stringResource(R.string.bluetooth_nearby_explanation))

        errorMessage?.let { messageId ->
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessBodyText(stringResource(messageId))
            }
        }

        when (val status = uiState.status) {
            BluetoothLobbyStatus.Idle -> {
                ChessSecondaryButton(
                    onClick = onFindGameClick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.find_game))
                }
                ChessPrimaryButton(
                    onClick = onCreateGameClick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.create_game))
                }
            }

            BluetoothLobbyStatus.Hosting -> ChessCard(
                modifier = Modifier.fillMaxWidth()
            ) {
                ChessCardTitle(stringResource(R.string.device_visible))
                ChessBodyText(stringResource(R.string.nearby_players_can_find_game))
                ChessCardTitle(stringResource(R.string.waiting_for_player))
                ChessBodyText(stringResource(R.string.keep_screen_open))
            }

            is BluetoothLobbyStatus.IncomingInvitation -> ChessCard(
                modifier = Modifier.fillMaxWidth()
            ) {
                ChessCardTitle(stringResource(R.string.incoming_invitation))
                ChessBodyText(stringResource(R.string.player_wants_to_play))
                ChessBodyText(stringResource(R.string.accept_to_connect_over_bluetooth))

                if (status.isSendingDecision) {
                    ChessBodyText(stringResource(R.string.sending_invitation_decision))
                }

                ChessPrimaryButton(
                    onClick = { onSendInvitationDecision(true) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.accept))
                }

                ChessSecondaryButton(
                    onClick = { onSendInvitationDecision(false) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.decline))
                }
            }

            BluetoothLobbyStatus.InvitationAccepted -> ChessCard(
                modifier = Modifier.fillMaxWidth()
            ) {
                ChessCardTitle(stringResource(R.string.connection_established))
                ChessBodyText(stringResource(R.string.bluetooth_connected_waiting_for_game))
                ChessPrimaryButton(
                    onClick = onOpenBoardClick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.open_chessboard))
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun BluetoothLobbyScreenPreview() {
    TwoBrothersChessTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            BluetoothLobbyScreen(
                uiState = BluetoothLobbyUiState(),
                onBackClick = {},
                onFindGameClick = {},
                onOpenBoardClick = {},
                onCreateGameClick = {},
                onSendInvitationDecision = {}
            )
        }
    }
}

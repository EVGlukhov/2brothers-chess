package com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.evglukhov.twobrotherschess.ui.screens.board.BoardModel

@Composable
internal fun BluetoothLobbyRoute(
    viewModel: BluetoothLobbyViewModel,
    onBackClick: () -> Unit,
    onFindGameClick: () -> Unit,
    boardModel: BoardModel?,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()

    val discoverabilityLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.onDiscoverabilityResult(result.resultCode)
    }

    val requestDiscoverability = remember(discoverabilityLauncher) {
        {
            discoverabilityLauncher.launch(
                Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
            )
        }
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            permissions[Manifest.permission.BLUETOOTH_ADVERTISE] == true &&
            permissions[Manifest.permission.BLUETOOTH_CONNECT] == true
        ) {
            requestDiscoverability()
        } else {
            viewModel.onVisibilityPermissionDenied()
        }
    }

    val wifiPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { viewModel.publishWifi() }

    val accepting = (uiState.status as? BluetoothLobbyStatus.IncomingInvitation)?.sendingAcceptance == true
    BackHandler(enabled = accepting, onBack = viewModel::cancelHosting)
    BluetoothLobbyScreen(
        uiState = uiState,
        modifier = modifier,
        onBackClick = {
            if (accepting || uiState.status is BluetoothLobbyStatus.InvitationAccepted) viewModel.cancelHosting()
            else onBackClick()
        },
        onFindGameClick = onFindGameClick,
        onPublishWifi = { wifiPermission.launch(com.evglukhov.twobrotherschess.data.wifi.wifiPermissions) },
        boardModel = boardModel,
        onTimeSelected = viewModel::chooseTime,
        onCreateGameClick = {
            viewModel.onVisibilityRequestStarted(it)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                bluetoothPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.BLUETOOTH_ADVERTISE,
                        Manifest.permission.BLUETOOTH_CONNECT
                    )
                )
            } else {
                requestDiscoverability()
            }
        },
        onSendInvitationDecision = viewModel::sendInvitationDecision
    )
}

package com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember

@Composable
fun BluetoothLobbyRoute(
    viewModel: BluetoothLobbyViewModel,
    onBackClick: () -> Unit,
    onFindGameClick: () -> Unit,
    onOpenBoardClick: () -> Unit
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

    BluetoothLobbyScreen(
        uiState = uiState,
        onBackClick = onBackClick,
        onFindGameClick = onFindGameClick,
        onOpenBoardClick = onOpenBoardClick,
        onCreateGameClick = {
            viewModel.onVisibilityRequestStarted()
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

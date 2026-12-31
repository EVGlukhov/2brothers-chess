package com.evglukhov.twobrotherschess.ui.screens.findgame

import android.Manifest
import com.evglukhov.twobrotherschess.ui.screens.board.BoardModel
import com.evglukhov.twobrotherschess.data.bluetooth.NearbyBluetoothDevice
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.PaddingValues
import androidx.lifecycle.viewmodel.compose.viewModel

private fun bluetoothPermissionsForSearch(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT
        )
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

@Composable
internal fun FindGameRoute(
    onBackClick: () -> Unit,
    boardModel: BoardModel?,
    contentPadding: PaddingValues,
    invitation: NearbyBluetoothDevice? = null
) {
    val viewModel: FindGameViewModel = viewModel()
    val uiState by viewModel.uiState.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = bluetoothPermissionsForSearch()
            .all { results[it] == true }

        viewModel.onSearchPermissionResult(granted)
    }

    FindGameScreen(
        uiState = uiState,
        invitation = invitation,
        onBackClick = {
            if (uiState.connection is ConnectionState.Accepted) viewModel.leaveGame()
            onBackClick()
        },
        boardModel = boardModel,
        onSearchAgain = {
            val wifi = com.evglukhov.twobrotherschess.data.wifi.wifiPermissions
            permissionLauncher.launch((bluetoothPermissionsForSearch() + wifi).distinct().toTypedArray())
        },
        onDeviceClick = viewModel::connectToDevice,
        onLeaveSelection = viewModel::clearConnectionError,
        contentPadding = contentPadding
    )
}
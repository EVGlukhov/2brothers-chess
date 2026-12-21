package com.evglukhov.twobrotherschess.ui.screens.findgame

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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
fun FindGameRoute(
    onBackClick: () -> Unit,
    onOpenBoardClick: () -> Unit,
    modifier: Modifier = Modifier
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

    LaunchedEffect(Unit) {
        permissionLauncher.launch(bluetoothPermissionsForSearch())
    }

    FindGameScreen(
        uiState = uiState,
        onBackClick = onBackClick,
        onOpenBoardClick = onOpenBoardClick,
        onSearchAgain = {
            permissionLauncher.launch(bluetoothPermissionsForSearch())
        },
        onDeviceClick = viewModel::connectToDevice,
        modifier = modifier
    )
}
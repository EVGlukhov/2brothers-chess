package com.evglukhov.twobrotherschess.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothDeviceScanner
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothScanStartResult
import com.evglukhov.twobrotherschess.data.bluetooth.NearbyBluetoothDevice
import com.evglukhov.twobrotherschess.ui.components.ChessBodyText
import com.evglukhov.twobrotherschess.ui.components.ChessCard
import com.evglukhov.twobrotherschess.ui.components.ChessCardTitle
import com.evglukhov.twobrotherschess.ui.components.ChessPrimaryButton
import com.evglukhov.twobrotherschess.ui.components.ChessScreenTitle
import com.evglukhov.twobrotherschess.ui.components.ChessSecondaryButton
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme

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
fun FindGameScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showInvitation by remember { mutableStateOf(true) }
    var isConnecting by remember { mutableStateOf(false) }
    var isSearching by remember { mutableStateOf(false) }
    var noDevicesFound by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val scanner =
        remember(context, isPreview) { if (isPreview) null else BluetoothDeviceScanner(context) }
    val foundDevices = remember { mutableStateListOf<NearbyBluetoothDevice>() }
    var scanStartResult by remember {
        mutableStateOf<BluetoothScanStartResult?>(null)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = bluetoothPermissionsForSearch()
            .all { results[it] == true }

        if (allGranted) {
            permissionDenied = false
            noDevicesFound = false

            foundDevices.clear()

            val result = scanner?.startDiscovery(
                onDeviceFound = { device -> foundDevices.add(device) },
                onDiscoveryFinished = {
                    isSearching = false
                    noDevicesFound = foundDevices.isEmpty()
                }
            ) ?: BluetoothScanStartResult.BLUETOOTH_UNAVAILABLE

            scanStartResult = result
            isSearching = result == BluetoothScanStartResult.STARTED
        } else {
            permissionDenied = true
        }
    }

    DisposableEffect(scanner) {
        onDispose {
            scanner?.stopDiscovery()
        }
    }

    val scanErrorString = when (scanStartResult) {
        null, BluetoothScanStartResult.STARTED -> null
        BluetoothScanStartResult.BLUETOOTH_UNAVAILABLE -> R.string.bluetooth_not_supported
        BluetoothScanStartResult.BLUETOOTH_DISABLED -> R.string.bluetooth_is_off
        BluetoothScanStartResult.PERMISSION_DENIED -> R.string.bluetooth_permissions_required
        BluetoothScanStartResult.ALREADY_SCANNING -> R.string.bluetooth_scan_already_running
        BluetoothScanStartResult.START_FAILED -> R.string.bluetooth_scan_failed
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

        ChessPrimaryButton(onClick = {
            if (!isSearching) {
                permissionDenied = false
                scanStartResult = null
                permissionLauncher.launch(bluetoothPermissionsForSearch())
            }
        }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.search_for_nearby_games))
        }

        if (scanErrorString != null) {
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessBodyText(stringResource(scanErrorString))
            }
        }

        if (permissionDenied) {
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessBodyText(stringResource(R.string.bluetooth_permissions_required))
            }
        }

        if (isSearching) {
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessCardTitle(stringResource(R.string.scanning_nearby))
                ChessBodyText(stringResource(R.string.keep_bluetooth_on_and_stay_nearby))
            }
        }

        if (foundDevices.isNotEmpty()) {
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessCardTitle(stringResource(R.string.nearby_devices))
                foundDevices.forEach { device -> ChessBodyText(device.name ?: device.address) }
            }
        }

        if (noDevicesFound) {
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessBodyText(stringResource(R.string.no_nearby_devices_found))
            }
        }

        if (showInvitation) {
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessCardTitle(stringResource(R.string.incoming_invitation))
                ChessBodyText(stringResource(R.string.player_wants_to_play))
                ChessBodyText(stringResource(R.string.accept_to_connect_over_bluetooth))

                ChessPrimaryButton(onClick = {
                    showInvitation = false
                    isConnecting = true
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.accept))
                }

                ChessSecondaryButton(onClick = {
                    showInvitation = false
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.decline))
                }
            }
        }

        if (isConnecting) {
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessCardTitle(stringResource(R.string.connecting_to_player))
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
            FindGameScreen(onBackClick = {})
        }
    }
}
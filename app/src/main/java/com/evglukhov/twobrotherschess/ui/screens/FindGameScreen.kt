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
import androidx.compose.runtime.LaunchedEffect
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
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameClient
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameClientStartResult
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothScanStartResult
import com.evglukhov.twobrotherschess.data.bluetooth.NearbyBluetoothDevice
import com.evglukhov.twobrotherschess.ui.components.ChessBodyText
import com.evglukhov.twobrotherschess.ui.components.ChessCard
import com.evglukhov.twobrotherschess.ui.components.ChessCardTitle
import com.evglukhov.twobrotherschess.ui.components.ChessPrimaryButton
import com.evglukhov.twobrotherschess.ui.components.ChessScreenTitle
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
    var isSearching by remember { mutableStateOf(false) }
    var showSearchAgain by remember { mutableStateOf(false) }
    var noDevicesFound by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }
    var isConnecting by remember { mutableStateOf(false) }
    var isConnected by remember { mutableStateOf(false) }
    var isWaitingForHostDecision by remember { mutableStateOf(false) }
    var invitationAccepted by remember { mutableStateOf(false) }
    var selectedDeviceName by remember { mutableStateOf<String?>(null) }
    var connectionErrorMessage by remember { mutableStateOf<Int?>(null) }

    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val scanner = remember(context, isPreview) {
        if (isPreview) null else BluetoothDeviceScanner(context)
    }
    val client = remember(context, isPreview) {
        if (isPreview) null else BluetoothGameClient(context)
    }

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
            showSearchAgain = false

            foundDevices.clear()

            val result = scanner?.startDiscovery(
                onDeviceFound = { device -> foundDevices.add(device) },
                onDiscoveryFinished = {
                    isSearching = false
                    noDevicesFound = foundDevices.isEmpty()
                    showSearchAgain = true
                },
                onScanError = {
                    isSearching = false
                    noDevicesFound = false
                    scanStartResult = BluetoothScanStartResult.START_FAILED
                    showSearchAgain = true
                }
            ) ?: BluetoothScanStartResult.BLUETOOTH_UNAVAILABLE

            scanStartResult = result
            isSearching = result == BluetoothScanStartResult.STARTED
            if (!isSearching) {
                showSearchAgain = true
            }
        } else {
            permissionDenied = true
            showSearchAgain = true
        }
    }

    LaunchedEffect(isPreview) {
        if (!isPreview) {
            permissionLauncher.launch(bluetoothPermissionsForSearch())
        }
    }

    DisposableEffect(client) {
        onDispose {
            client?.stop()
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
        BluetoothScanStartResult.LOCATION_SERVICES_DISABLED ->
            R.string.bluetooth_location_services_required
        BluetoothScanStartResult.ALREADY_SCANNING -> R.string.bluetooth_scan_already_running
        BluetoothScanStartResult.START_FAILED -> R.string.bluetooth_scan_failed
    }

    val connectToDevice: (NearbyBluetoothDevice) -> Unit = { device ->
        if (!isConnecting && !isConnected) {
            scanner?.stopDiscovery()
            isSearching = false
            showSearchAgain = true
            connectionErrorMessage = null
            selectedDeviceName = device.name ?: device.address
            isConnecting = true
            isWaitingForHostDecision = false
            invitationAccepted = false

            val result = client?.connect(
                address = device.address,
                onConnected = {
                    isConnecting = false
                    isConnected = true
                    isWaitingForHostDecision = true

                    client.awaitInvitationDecision(
                        onDecision = { accepted ->
                            isWaitingForHostDecision = false
                            if (accepted) {
                                invitationAccepted = true
                            } else {
                                isConnected = false
                                connectionErrorMessage = R.string.bluetooth_invitation_declined
                                client.stop()
                            }
                        },
                        onError = {
                            isWaitingForHostDecision = false
                            isConnected = false
                            connectionErrorMessage = R.string.bluetooth_connection_failed
                            client.stop()
                        }
                    )
                },
                onError = {
                    isConnecting = false
                    connectionErrorMessage = R.string.bluetooth_connection_failed
                }
            ) ?: BluetoothGameClientStartResult.BLUETOOTH_UNAVAILABLE

            if (result != BluetoothGameClientStartResult.STARTED) {
                isConnecting = false
                connectionErrorMessage = when (result) {
                    BluetoothGameClientStartResult.BLUETOOTH_UNAVAILABLE ->
                        R.string.bluetooth_not_supported

                    BluetoothGameClientStartResult.BLUETOOTH_DISABLED ->
                        R.string.bluetooth_is_off

                    BluetoothGameClientStartResult.PERMISSION_DENIED ->
                        R.string.bluetooth_permissions_required

                    BluetoothGameClientStartResult.ALREADY_ACTIVE ->
                        R.string.bluetooth_connection_already_active

                    BluetoothGameClientStartResult.INVALID_ADDRESS ->
                        R.string.bluetooth_invalid_device_address

                    BluetoothGameClientStartResult.STARTED -> null
                }
            }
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

        if (showSearchAgain && !isSearching && !isConnecting && !isConnected) {
            ChessPrimaryButton(onClick = {
                if (!isSearching && !isConnecting && !isConnected) {
                    permissionDenied = false
                    noDevicesFound = false
                    scanStartResult = null
                    foundDevices.clear()
                    showSearchAgain = false
                    permissionLauncher.launch(bluetoothPermissionsForSearch())
                }
            }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.search_again))
            }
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

        connectionErrorMessage?.let { messageId ->
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessBodyText(stringResource(messageId))
            }
        }

        if (isConnecting) {
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessCardTitle(stringResource(R.string.connecting_to_player))
                selectedDeviceName?.let { ChessBodyText(it) }
            }
        }

        if (isConnected) {
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessCardTitle(stringResource(R.string.connection_established))
                when {
                    isWaitingForHostDecision -> ChessBodyText(stringResource(R.string.bluetooth_waiting_for_host_decision))
                    invitationAccepted -> ChessBodyText(stringResource(R.string.bluetooth_connected_waiting_for_game))
                }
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
                foundDevices.forEach { device ->
                    TextButton(
                        onClick = { connectToDevice(device) },
                        enabled = !isConnecting && !isConnected
                    ) {
                        Text(device.name ?: device.address)
                    }
                }
            }
        }

        if (noDevicesFound) {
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
            FindGameScreen(onBackClick = {})
        }
    }
}
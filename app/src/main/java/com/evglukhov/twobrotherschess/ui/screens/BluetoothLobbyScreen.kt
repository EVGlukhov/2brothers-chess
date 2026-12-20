package com.evglukhov.twobrotherschess.ui.screens

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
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
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameBeacon
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameBeaconStartResult
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameServer
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameServerStartResult
import com.evglukhov.twobrotherschess.ui.components.ChessBodyText
import com.evglukhov.twobrotherschess.ui.components.ChessCard
import com.evglukhov.twobrotherschess.ui.components.ChessCardTitle
import com.evglukhov.twobrotherschess.ui.components.ChessPrimaryButton
import com.evglukhov.twobrotherschess.ui.components.ChessScreenTitle
import com.evglukhov.twobrotherschess.ui.components.ChessSecondaryButton
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

@Composable
fun BluetoothLobbyScreen(
    onBackClick: () -> Unit,
    onFindGameClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isHosting by remember { mutableStateOf(false) }
    var visibilityRequestFailed by remember { mutableStateOf(false) }
    var visibilityDurationSeconds by remember { mutableStateOf(0) }
    var serverErrorMessage by remember { mutableStateOf<Int?>(null) }
    var hasIncomingInvitation by remember { mutableStateOf(false) }
    var invitationAccepted by remember { mutableStateOf(false) }
    var isSendingDecision by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val gameServer = remember(context, isPreview) {
        if (isPreview) null else BluetoothGameServer(context)
    }
    val gameBeacon = remember(context, isPreview) {
        if (isPreview) null else BluetoothGameBeacon(context)
    }

    DisposableEffect(gameServer, gameBeacon) {
        onDispose {
            gameBeacon?.stop()
            gameServer?.stop()
        }
    }

    val discoverabilityLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val duration = result.resultCode

        if (duration <= 0) {
            visibilityRequestFailed = true
            isHosting = false
            visibilityDurationSeconds = 0
        } else {
            visibilityRequestFailed = false
            val beaconStartResult = gameBeacon?.start(
                onError = {
                    gameServer?.stop()
                    isHosting = false
                    visibilityDurationSeconds = 0
                    serverErrorMessage = R.string.bluetooth_advertising_failed
                }
            ) ?: BluetoothGameBeaconStartResult.BLUETOOTH_UNAVAILABLE

            if (beaconStartResult != BluetoothGameBeaconStartResult.STARTED) {
                gameBeacon?.stop()
                gameServer?.stop()
                serverErrorMessage = when (beaconStartResult) {
                    BluetoothGameBeaconStartResult.BLUETOOTH_UNAVAILABLE ->
                        R.string.bluetooth_not_supported

                    BluetoothGameBeaconStartResult.ADVERTISING_UNAVAILABLE ->
                        R.string.bluetooth_le_advertising_not_supported

                    BluetoothGameBeaconStartResult.BLUETOOTH_DISABLED ->
                        R.string.bluetooth_is_off

                    BluetoothGameBeaconStartResult.PERMISSION_DENIED ->
                        R.string.bluetooth_permissions_required

                    BluetoothGameBeaconStartResult.ALREADY_ADVERTISING,
                    BluetoothGameBeaconStartResult.START_FAILED ->
                        R.string.bluetooth_advertising_failed

                    BluetoothGameBeaconStartResult.STARTED -> null
                }
                isHosting = false
                visibilityDurationSeconds = 0
            } else {
                val serverStartResult = gameServer?.start(
                    onConnected = {
                        gameBeacon?.stop()
                        hasIncomingInvitation = true
                        visibilityDurationSeconds = 0
                    },
                    onError = {
                        gameBeacon?.stop()
                        serverErrorMessage = R.string.bluetooth_server_failed
                        isHosting = false
                        visibilityDurationSeconds = 0
                    }
                ) ?: BluetoothGameServerStartResult.BLUETOOTH_UNAVAILABLE

                serverErrorMessage = when (serverStartResult) {
                    BluetoothGameServerStartResult.STARTED -> null
                    BluetoothGameServerStartResult.BLUETOOTH_UNAVAILABLE ->
                        R.string.bluetooth_not_supported

                    BluetoothGameServerStartResult.BLUETOOTH_DISABLED ->
                        R.string.bluetooth_is_off

                    BluetoothGameServerStartResult.PERMISSION_DENIED ->
                        R.string.bluetooth_permissions_required

                    BluetoothGameServerStartResult.ALREADY_RUNNING ->
                        R.string.bluetooth_server_already_running
                }

                isHosting = serverStartResult == BluetoothGameServerStartResult.STARTED
                if (!isHosting) {
                    gameBeacon?.stop()
                }
                visibilityDurationSeconds = if (isHosting) duration else 0
            }
        }
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            permissions[Manifest.permission.BLUETOOTH_ADVERTISE] == true &&
            permissions[Manifest.permission.BLUETOOTH_CONNECT] == true
        ) {
            discoverabilityLauncher.launch(
                Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
            )
        } else {
            visibilityRequestFailed = true
            serverErrorMessage = null
        }
    }

    val requestVisibility = {
        visibilityRequestFailed = false
        serverErrorMessage = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            bluetoothPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_ADVERTISE,
                    Manifest.permission.BLUETOOTH_CONNECT
                )
            )
        } else {
            discoverabilityLauncher.launch(
                Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
            )
        }
    }

    val sendInvitationDecision: (Boolean) -> Unit = { accepted ->
        val server = gameServer

        if (server == null) {
            serverErrorMessage = R.string.bluetooth_server_failed
        } else if (!isSendingDecision) {
            isSendingDecision = true
            server.sendInvitationDecision(
                accepted = accepted,
                onSent = {
                    isSendingDecision = false
                    hasIncomingInvitation = false
                    invitationAccepted = accepted

                    if (!accepted) {
                        gameBeacon?.stop()
                        server.stop()
                        isHosting = false
                        visibilityDurationSeconds = 0
                    }
                },
                onError = {
                    isSendingDecision = false
                    serverErrorMessage = R.string.bluetooth_server_failed
                    gameBeacon?.stop()
                    server.stop()
                    hasIncomingInvitation = false
                    invitationAccepted = false
                    isHosting = false
                    visibilityDurationSeconds = 0
                }
            )
        }
    }

    LaunchedEffect(visibilityDurationSeconds) {
        if (visibilityDurationSeconds > 0) {
            delay(visibilityDurationSeconds.seconds)
            gameBeacon?.stop()
            gameServer?.stop()
            isHosting = false
            visibilityDurationSeconds = 0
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

        if (visibilityRequestFailed) {
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessBodyText(stringResource(R.string.bluetooth_visibility_not_enabled))
            }
        }

        serverErrorMessage?.let { messageId ->
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessBodyText(stringResource(messageId))
            }
        }

        when {
            hasIncomingInvitation -> ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessCardTitle(stringResource(R.string.incoming_invitation))
                ChessBodyText(stringResource(R.string.player_wants_to_play))
                ChessBodyText(stringResource(R.string.accept_to_connect_over_bluetooth))

                if (isSendingDecision) {
                    ChessBodyText(stringResource(R.string.sending_invitation_decision))
                }

                ChessPrimaryButton(
                    onClick = { sendInvitationDecision(true) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.accept))
                }

                ChessSecondaryButton(
                    onClick = { sendInvitationDecision(false) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.decline))
                }
            }

            invitationAccepted -> ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessCardTitle(stringResource(R.string.connection_established))
                ChessBodyText(stringResource(R.string.bluetooth_connected_waiting_for_game))
            }

            !isHosting -> {
                ChessSecondaryButton(
                    onClick = onFindGameClick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.find_game))
                }
                ChessPrimaryButton(
                    onClick = requestVisibility,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.create_game))
                }
            }

            else -> ChessCard(modifier = Modifier.fillMaxWidth()) {
                ChessCardTitle(stringResource(R.string.device_visible))
                ChessBodyText(stringResource(R.string.nearby_players_can_find_game))
                ChessCardTitle(stringResource(R.string.waiting_for_player))
                ChessBodyText(stringResource(R.string.keep_screen_open))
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
            BluetoothLobbyScreen(onBackClick = {}, onFindGameClick = {})
        }
    }
}
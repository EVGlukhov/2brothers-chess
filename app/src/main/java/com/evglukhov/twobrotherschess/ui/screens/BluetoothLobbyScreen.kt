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
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameServer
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

    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val gameServer = remember(context, isPreview) {
        if (isPreview) null else BluetoothGameServer(context)
    }

    DisposableEffect(gameServer) {
        onDispose {
            gameServer?.stop()
        }
    }

    val discoverabilityLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val duration = result.resultCode
        visibilityRequestFailed = duration <= 0
        isHosting = duration > 0

        if (duration > 0) {
            visibilityDurationSeconds = duration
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
        }
    }

    val requestVisibility = {
        visibilityRequestFailed = false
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

    LaunchedEffect(visibilityDurationSeconds) {
        if (visibilityDurationSeconds > 0) {
            delay(visibilityDurationSeconds.seconds)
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

        if (!isHosting) {
            ChessSecondaryButton(onClick = onFindGameClick, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.find_game))
            }
            ChessPrimaryButton(onClick = requestVisibility, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.create_game))
            }
        } else {
            ChessCard(modifier = Modifier.fillMaxWidth()) {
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
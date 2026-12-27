package com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby

import com.evglukhov.twobrotherschess.data.bluetooth.PeerTime
import com.evglukhov.twobrotherschess.ui.screens.settings.*
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evglukhov.twobrotherschess.data.bluetooth.Side
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.screens.ConnectedGameScreen
import com.evglukhov.twobrotherschess.ui.screens.board.BoardModel
import com.evglukhov.twobrotherschess.ui.kit.*
import com.evglukhov.twobrotherschess.ui.theme.ChessAccent
import com.evglukhov.twobrotherschess.ui.theme.ChessOnBackground
import com.evglukhov.twobrotherschess.ui.theme.ChessSurfaceVariant
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme

@Composable
internal fun BluetoothLobbyScreen(
    uiState: BluetoothLobbyUiState,
    onBackClick: () -> Unit,
    onFindGameClick: () -> Unit,
    onCreateGameClick: (Side) -> Unit,
    onSendInvitationDecision: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    boardModel: BoardModel? = null,
    onPublishWifi: () -> Unit = {},
    onTimeSelected: (PeerTime) -> Unit = {},
) {
    val accepted = uiState.status as? BluetoothLobbyStatus.InvitationAccepted
    if (accepted != null) {
        ConnectedGameScreen(accepted.tick, uiState.hostSide, boardModel, onBackClick, modifier)
        return
    }

    val errorMessage =
        uiState.error?.let { error ->
            when (error) {
                BluetoothLobbyError.VisibilityNotEnabled ->
                    R.string.bluetooth_visibility_not_enabled
                BluetoothLobbyError.BluetoothUnavailable -> R.string.bluetooth_not_supported
                BluetoothLobbyError.BluetoothDisabled -> R.string.bluetooth_is_off
                BluetoothLobbyError.PermissionDenied -> R.string.bluetooth_permissions_required
                BluetoothLobbyError.AdvertisingUnavailable ->
                    R.string.bluetooth_le_advertising_not_supported
                BluetoothLobbyError.AdvertisingFailed -> R.string.bluetooth_advertising_failed
                BluetoothLobbyError.ServerAlreadyRunning ->
                    R.string.bluetooth_server_already_running
                BluetoothLobbyError.ServerFailed -> R.string.bluetooth_server_failed
            }
        }

    var creating by rememberSaveable { mutableStateOf(false) }
    var history by remember { mutableStateOf(false) }
    if (creating && uiState.status == BluetoothLobbyStatus.Idle) {
        val defaults = LocalPlayerSettings.current?.prefs ?: AppPreferences()
        var draft by rememberSaveable { mutableStateOf(defaults) }
        var editTime by rememberSaveable { mutableStateOf(false) }
        val time = when (draft[Preference.Time]) {
            0 -> PeerTime(5)
            1 -> PeerTime(10)
            2 -> PeerTime(30)
            3 -> PeerTime(draft[Preference.Minutes], draft[Preference.Increment])
            else -> PeerTime()
        }
        SideDialog(
            side = Side.Random,
            onSelect = { onTimeSelected(time); onCreateGameClick(it) },
            onDismiss = { creating = false },
            extra = {
                TextButton(onClick = { editTime = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(roomLabel(time), color = ChessAccent)
                }
            },
        )
        if (editTime) SettingsDialog(Setting.Time, draft, "", { editTime = false }) {
            draft = it
            editTime = false
        }
    }
    if (history) {
        AlertDialog(
            onDismissRequest = { history = false },
            containerColor = ChessSurfaceVariant,
            shape = ChessUi.shape,
            modifier = Modifier.border(1.dp, ChessAccent, ChessUi.shape),
            title = {
                HideDialogNavigationBars()
                Text(stringResource(R.string.game_history))
            },
            text = { Text(stringResource(R.string.no_games_played)) },
            confirmButton = {
                TextButton(onClick = { history = false }) { Text(stringResource(R.string.done)) }
            },
        )
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val available = maxHeight
        val compact = ChessUi.compact || available < 600.dp
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = available)
                    .padding(horizontal = ChessUi.inset, vertical = ChessUi.topInset),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth()) {
                ChessBackButton(onBackClick)
            }
            Spacer(Modifier.height(if (compact) 8.dp else 16.dp))
            if (uiState.status == BluetoothLobbyStatus.Idle) {
                Text(
                    stringResource(R.string.local_multiplayer),
                    style =
                        if (compact) MaterialTheme.typography.headlineMedium
                        else MaterialTheme.typography.displaySmall,
                    color = ChessOnBackground,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(if (compact) 6.dp else 12.dp))
                Text(
                    stringResource(R.string.local_description),
                    style = MaterialTheme.typography.bodyLarge,
                    color = ChessOnBackground,
                    fontSize = if (compact) 15.sp else 17.sp,
                    lineHeight = if (compact) 20.sp else 24.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(if (compact) 12.dp else 20.dp))
            }

            errorMessage?.let { messageId ->
                ChessCard(modifier = Modifier.fillMaxWidth()) {
                    ChessBodyText(stringResource(messageId))
                }
            }

            if (uiState.status != BluetoothLobbyStatus.Idle) {
                Text(roomLabel(uiState.control), color = ChessAccent)
                Spacer(Modifier.height(8.dp))
            }
            when (val status = uiState.status) {
                BluetoothLobbyStatus.Idle -> {
                    if (uiState.showDeclined) {
                        InvitationDeclined()
                        Spacer(Modifier.height(12.dp))
                    }
                    Column(
                        verticalArrangement =
                            Arrangement.spacedBy(if (compact) 10.dp else 14.dp)
                    ) {
                        LocalMenuButton(R.string.create_game, LobbyIcon.Create) { creating = true }
                        LocalMenuButton(R.string.find_game, LobbyIcon.Find, onFindGameClick)
                        LocalMenuButton(R.string.game_history, LobbyIcon.History) { history = true }
                    }
                    Spacer(Modifier.height(if (compact) 12.dp else 20.dp))
                }

                BluetoothLobbyStatus.Hosting -> {
                    HostingCard(uiState.hostSide)
                    uiState.wifiStatus?.let { message ->
                        Text(stringResource(message), color = ChessOnBackground, textAlign = TextAlign.Center)
                        if (message != R.string.wifi_published && message != R.string.wifi_starting &&
                            message != R.string.wifi_unsupported) {
                            TextButton(onClick = onPublishWifi) { Text(stringResource(R.string.wifi_publish)) }
                        }
                    }
                }

                is BluetoothLobbyStatus.IncomingInvitation ->
                    IncomingInvitationCard(uiState.hostSide, status, onSendInvitationDecision)

                is BluetoothLobbyStatus.InvitationAccepted -> Unit
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 320, heightDp = 460)
@Preview(showBackground = true)
@Composable
private fun BluetoothLobbyScreenPreview() {
    TwoBrothersChessTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            BluetoothLobbyScreen(
                uiState = BluetoothLobbyUiState(),
                onBackClick = {},
                onFindGameClick = {},
                onCreateGameClick = {},
                onSendInvitationDecision = {},
            )
        }
    }
}

@Composable
internal fun roomLabel(time: PeerTime): String = stringResource(R.string.pass_time) + " · " + when {
    time.minutes == 0 -> stringResource(R.string.game_no_time)
    time.increment == 0 -> stringResource(R.string.match_minutes, time.minutes)
    else -> stringResource(R.string.settings_custom_time, time.minutes, time.increment)
}

package com.evglukhov.twobrotherschess.ui.screens.findgame

import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.roomLabel
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.ui.screens.ConnectedGameScreen
import com.evglukhov.twobrotherschess.ui.screens.board.BoardModel
import com.evglukhov.twobrotherschess.data.bluetooth.Side
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.data.bluetooth.NearbyBluetoothDevice
import android.os.SystemClock
import com.evglukhov.twobrotherschess.ui.kit.*
import com.evglukhov.twobrotherschess.ui.theme.*
import kotlinx.coroutines.delay

@Composable
internal fun FindGameScreen(
    uiState: FindGameUiState,
    onBackClick: () -> Unit,
    onSearchAgain: () -> Unit,
    onDeviceClick: (NearbyBluetoothDevice, Side) -> Unit,
    onLeaveSelection: () -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(0.dp),
    invitation: NearbyBluetoothDevice? = null,
    boardModel: BoardModel? = null,
) {
    val accepted = uiState.connection as? ConnectionState.Accepted
    if (accepted != null) {
        ConnectedGameScreen(
            accepted.tick, uiState.guestSide, boardModel, onBackClick, Modifier.padding(contentPadding)
        )
        return
    }

    val scanErrorString =
        (uiState.scan as? ScanState.Failed)?.error?.let { error ->
            when (error) {
                ScanError.PermissionDenied -> R.string.bluetooth_permissions_required
                ScanError.BluetoothUnavailable -> R.string.bluetooth_not_supported
                ScanError.BluetoothDisabled -> R.string.bluetooth_is_off
                ScanError.LocationServicesDisabled -> R.string.bluetooth_location_services_required

                ScanError.AlreadyScanning -> R.string.bluetooth_scan_already_running
                ScanError.StartFailed -> R.string.bluetooth_scan_failed
            }
        }

    val connectionErrorString =
        (uiState.connection as? ConnectionState.Failed)?.error?.let { error ->
            when (error) {
                ConnectionError.BluetoothUnavailable -> R.string.bluetooth_not_supported
                ConnectionError.BluetoothDisabled -> R.string.bluetooth_is_off
                ConnectionError.PermissionDenied -> R.string.bluetooth_permissions_required
                ConnectionError.AlreadyActive -> R.string.bluetooth_connection_already_active

                ConnectionError.InvalidAddress -> R.string.bluetooth_invalid_device_address

                ConnectionError.ConnectionFailed -> R.string.bluetooth_connection_failed

                ConnectionError.InvitationDeclined -> R.string.bluetooth_invitation_declined
            }
        }

    var target by remember { mutableStateOf<java.util.UUID?>(null) }
    var address by rememberSaveable { mutableStateOf<String?>(null) }
    var expired by remember(invitation) { mutableStateOf(false) }
    LaunchedEffect(invitation) {
        invitation?.invitationDeadline?.let { deadline ->
            delay(deadline - SystemClock.elapsedRealtime())
            expired = true
        }
    }
    LaunchedEffect(target, uiState.devices) {
        val id = target ?: return@LaunchedEffect
        uiState.devices.firstOrNull { it.gameId == id }?.let {
            address = it.address
            target = null
        }
    }
    val selected = invitation ?: uiState.devices.firstOrNull { it.address == address }
    val canReturnToList = invitation == null && selected != null && uiState.canConnect
    val returnToList = {
        address = null
        onLeaveSelection()
    }
    BackHandler(enabled = canReturnToList, onBack = returnToList)

    val rooms = rememberWifiRooms(selected == null && uiState.canConnect && uiState.scan == ScanState.Scanning)
        .filterNot { id -> uiState.devices.any { it.gameId == id } }
    val showSearch = selected == null && uiState.devices.isEmpty() && rooms.isEmpty()
    CompositionLocalProvider(LocalContentColor provides ChessOnBackground) {
        key(selected?.address, showSearch) {
            Column(
                Modifier.padding(contentPadding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ChessUi.inset)
                    .padding(top = ChessUi.topInset, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth()) {
                    ChessBackButton {
                        if (canReturnToList) returnToList() else onBackClick()
                    }
                }
                Spacer(Modifier.height(if (ChessUi.compact) 8.dp else 16.dp))
                when {
                    expired && uiState.canConnect ->
                        Text(stringResource(R.string.nearby_expired))
                    selected != null ->
                        JoinGame(
                            selected,
                            uiState.connection,
                            connectionErrorString,
                            onJoin = { onDeviceClick(selected, it) },
                        )
                    showSearch -> {
                        LobbyTitle(
                            stringResource(R.string.find_game),
                            stringResource(R.string.search_description),
                        )
                        val scanning = uiState.scan == ScanState.Scanning
                        Spacer(Modifier.height(8.dp))
                        GameRadar(scanning)
                        Spacer(Modifier.height(8.dp))
                        if (scanning) {
                            Box(Modifier.heightIn(min = 56.dp), contentAlignment = Alignment.Center) {
                                Text(stringResource(R.string.scanning_nearby), color = ChessPrimary)
                            }
                        } else {
                            LobbyAction(
                                stringResource(
                                    if (uiState.scan == ScanState.Idle) R.string.search_games
                                    else R.string.scan_again
                                ),
                                LobbyIcon.Search,
                                onClick = { target = null; onSearchAgain() },
                            )
                        }
                        Spacer(Modifier.height(20.dp))
                        LobbyPanel {
                            LobbySymbol(LobbyIcon.Info, ChessPrimary)
                            Text(
                                stringResource(
                                    scanErrorString
                                        ?: if (uiState.noDevicesFound)
                                            R.string.no_nearby_devices_found
                                        else R.string.search_hint
                                ),
                                color = ChessOnBackground,
                            )
                        }
                    }
                    else -> {
                        LobbyTitle(
                            stringResource(R.string.games_found),
                            stringResource(R.string.select_game),
                        )
                        Spacer(Modifier.height(if (ChessUi.compact) 16.dp else 28.dp))
                        uiState.devices.forEach { device ->
                            LobbyPanel(onClick = { address = device.address }) {
                                ChessBluetoothIcon(Modifier.size(36.dp), ChessPrimary)
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        device.name ?: device.address,
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                    Text(
                                        stringResource(R.string.waiting_for_player),
                                        color = ChessOnBackground,
                                    )
                                }
                                LobbySymbol(LobbyIcon.Next, ChessPrimary, Modifier.size(26.dp))
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                        scanErrorString?.let { Text(stringResource(it)) }
                        if (uiState.canSearchAgain) {
                            LobbyAction(
                                stringResource(R.string.scan_again),
                                LobbyIcon.Refresh,
                                primary = false,
                                onClick = { target = null; onSearchAgain() },
                            )
                        } else ScanProgress()
                    }
                }
                if (selected == null && uiState.canConnect) {
                    if (target != null && uiState.scan == ScanState.Finished) {
                        Text(stringResource(R.string.wifi_missing), textAlign = TextAlign.Center)
                    }
                    WifiSearch(rooms, uiState.canSearchAgain) { id ->
                        target = id
                        onSearchAgain()
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanProgress() {
    Row(Modifier.heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
        GameRadar(scanning = true, miniature = true)
        Text(stringResource(R.string.scanning_nearby), Modifier.padding(start = 16.dp))
    }
}

@Composable
private fun ColumnScope.JoinGame(
    device: NearbyBluetoothDevice,
    connection: ConnectionState,
    error: Int?,
    onJoin: (Side) -> Unit,
) {
    var choosing by rememberSaveable(device.address) { mutableStateOf(false) }
    val busy =
        connection is ConnectionState.Connecting ||
            connection is ConnectionState.WaitingForHostDecision
    LobbyTitle(stringResource(R.string.join_game), stringResource(R.string.join_question))
    Spacer(Modifier.height(if (ChessUi.compact) 16.dp else 28.dp))
    LobbyPanel {
        LobbySymbol(LobbyIcon.Person, ChessPrimary, Modifier.size(36.dp))
        Column {
            Text(stringResource(R.string.opponent))
            Text(device.name ?: device.address, style = MaterialTheme.typography.titleLarge)
        }
    }
    Spacer(Modifier.height(16.dp))
    val time = com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameService.timeFor(device.gameId)
    if (time != null) Text(roomLabel(time), color = ChessPrimary)
    if (device.guestCanChoose && !busy) {
        if (choosing) {
            SideDialog(
                side = Side.Random,
                onSelect = onJoin,
                onDismiss = { choosing = false },
                confirmLabel = R.string.join_game,
                extra = { if (time != null) Text(roomLabel(time), color = ChessPrimary) },
            )
        }
    } else if (!device.guestCanChoose) {
        val assigned = device.assignedSide
        Text(
            if (assigned != null) stringResource(R.string.assigned_side, stringResource(assigned.label))
            else stringResource(R.string.host_assigns_side),
            textAlign = TextAlign.Center,
        )
    }
    Spacer(Modifier.height(24.dp))
    error?.let { Text(stringResource(it), textAlign = TextAlign.Center) }
    if (busy) {
        CircularProgressIndicator(color = ChessPrimary)
        Text(
            stringResource(
                if (connection is ConnectionState.Connecting) R.string.connecting_to_player
                else R.string.bluetooth_waiting_for_host_decision
            ),
            Modifier.padding(top = 12.dp),
            textAlign = TextAlign.Center,
        )
    } else {
        LobbyAction(stringResource(R.string.join_game), onClick = {
            if (device.guestCanChoose) choosing = true else onJoin(Side.Random)
        })
    }
}

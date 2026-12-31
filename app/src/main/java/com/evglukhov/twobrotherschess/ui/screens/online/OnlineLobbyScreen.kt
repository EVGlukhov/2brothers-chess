package com.evglukhov.twobrotherschess.ui.screens.online

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import androidx.compose.material3.TextButton
import com.evglukhov.twobrotherschess.ui.screens.settings.LocalPlayerSettings
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.data.bluetooth.PeerTime
import com.evglukhov.twobrotherschess.ui.kit.HostingStatusBanner
import com.evglukhov.twobrotherschess.ui.kit.LobbyIcon
import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.HostingCard
import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.LobbyHeading
import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.MultiplayerMenu
import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.roomLabel
import com.evglukhov.twobrotherschess.ui.theme.ChessAccent
import com.evglukhov.twobrotherschess.ui.kit.ChessUi
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.delay
import com.evglukhov.twobrotherschess.data.online.OnlineStatus
import com.evglukhov.twobrotherschess.protocol.RoomInfo
import com.evglukhov.twobrotherschess.protocol.TimeControl
import com.evglukhov.twobrotherschess.ui.kit.ChessBackButton
import com.evglukhov.twobrotherschess.ui.kit.ChessPrimaryButton
import com.evglukhov.twobrotherschess.ui.theme.ChessMutedText
import com.evglukhov.twobrotherschess.ui.theme.ChessOnBackground

/** One entry point and one list for remote and automatically discovered matches. */
@Composable
internal fun OnlineLobbyRoute(
    viewModel: OnlineLobbyViewModel,
    nearby: LanViewModel,
    game: OnlineGameViewModel,
    onBackClick: () -> Unit,
    onGameStarted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsState()
    val lan by nearby.state.collectAsState()
    val match by game.uiState.collectAsState()
    val networkAction = rememberNetworkAction()
    val profile = LocalPlayerSettings.current?.prefs?.playerName.orEmpty()
    val waiting = lan.phase == LanPhase.Waiting || state.waitingRoomId != null
    val back = {
        val exit = lan.phase == LanPhase.Menu && !waiting
        nearby.cancel()
        viewModel.leaveOnline()
        if (exit) onBackClick()
    }
    BackHandler(onBack = back)
    LaunchedEffect(match.gameId) {
        if (match.gameId.isNotBlank()) {
            nearby.gameStarted()
            onGameStarted()
        }
    }
    LaunchedEffect(profile) {
        viewModel.updateName(profile)
    }
    LaunchedEffect(lan.phase, state.status) {
        if (lan.phase == LanPhase.Playing && state.status == OnlineStatus.Disconnected) nearby.cancel()
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val compact = ChessUi.compact || maxHeight < 600.dp
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (waiting && match.gameId.isBlank()) WaitingBanner(back)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = ChessUi.inset, vertical = ChessUi.topInset),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth()) { ChessBackButton(back) }
                Spacer(Modifier.height(if (compact) 8.dp else 16.dp))
                when {
                    waiting -> {
                        Text(roomLabel(PeerTime(state.minutes ?: 0, state.incrementSeconds)), color = ChessAccent)
                        Spacer(Modifier.height(8.dp))
                        HostingCard(state.side, online = true)
                    }
                    lan.phase == LanPhase.Menu -> {
                        LobbyHeading(R.string.online_multiplayer, R.string.online_multiplayer_subtitle, compact)
                        MultiplayerMenu(
                            compact = compact,
                            findIcon = LobbyIcon.Online,
                            onFindGameClick = {
                                nearby.remoteSearch()
                                viewModel.connect()
                                networkAction { nearby.search() }
                            },
                        ) { time, side ->
                            val options = viewModel.configure(time, side)
                            if (options.serverUrl.isBlank()) networkAction { nearby.host(options.playerName, options) }
                            else {
                                nearby.remoteCreate()
                                viewModel.connect(create = true)
                            }
                        }
                    }
                    lan.phase == LanPhase.Searching -> OpenGames(state, lan, viewModel, nearby, networkAction)
                    else -> Text(stringResource(R.string.online_connecting), color = ChessOnBackground)
                }
                if (state.serverUrl.isBlank() || lan.error != R.string.lan_network) {
                    lan.error?.let { Text(stringResource(it), color = ChessMutedText) }
                }
                if (state.status == OnlineStatus.Reconnecting) {
                    Text(stringResource(R.string.online_reconnecting), color = ChessMutedText)
                }
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

private const val VISIBILITY_SECONDS = 120
private const val SECONDS_PER_MINUTE = 60
private const val SECOND_MS = 1_000L

@Composable
@Suppress("FunctionNaming")
private fun WaitingBanner(cancel: () -> Unit) {
    var seconds by rememberSaveable { mutableIntStateOf(VISIBILITY_SECONDS) }
    val currentCancel by androidx.compose.runtime.rememberUpdatedState(cancel)
    LaunchedEffect(Unit) {
        while (seconds > 0) {
            delay(SECOND_MS)
            seconds--
        }
        currentCancel()
    }
    HostingStatusBanner(
        title = stringResource(R.string.hosting_waiting_for_player),
        subtitle = stringResource(
            R.string.hosting_time_remaining, seconds / SECONDS_PER_MINUTE, seconds % SECONDS_PER_MINUTE
        ),
        onOpenLobby = {},
        onCancelHosting = cancel,
    )
}

@Composable
@Suppress("FunctionNaming")
private fun OpenGames(
    state: OnlineLobbyUiState,
    lan: LanState,
    model: OnlineLobbyViewModel,
    nearby: LanViewModel,
    networkAction: (() -> Unit) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.online_open_games), color = ChessOnBackground, modifier = Modifier.weight(1f))
        TextButton(onClick = {
            model.refresh()
            networkAction { nearby.search() }
        }) { Text(stringResource(R.string.online_refresh)) }
    }
    if (state.rooms.isEmpty() && lan.rooms.isEmpty()) {
        Text(stringResource(R.string.online_no_games), color = ChessMutedText)
    }
    state.rooms.forEach { room -> RoomRow(room) { model.join(room.roomId) } }
    lan.rooms.forEach { item ->
        RoomRow(item.room) {
            networkAction {
                model.leaveOnline()
                nearby.join(state.playerName, item)
            }
        }
    }
}

@Composable
private fun RoomRow(room: RoomInfo, onJoin: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(room.host, color = ChessOnBackground, style = MaterialTheme.typography.titleMedium)
            Text(controlLabel(room.control), color = ChessMutedText, style = MaterialTheme.typography.bodySmall)
        }
        ChessPrimaryButton(onClick = onJoin) {
            Text(stringResource(R.string.online_join))
        }
    }
}

@Composable
private fun controlLabel(control: TimeControl): String {
    val minutes = control.minutes ?: return stringResource(R.string.pass_unlimited)
    return if (control.incrementSeconds > 0) "$minutes+${control.incrementSeconds}" else "$minutes min"
}

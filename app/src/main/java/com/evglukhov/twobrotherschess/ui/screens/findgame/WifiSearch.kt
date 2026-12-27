package com.evglukhov.twobrotherschess.ui.screens.findgame

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameService
import com.evglukhov.twobrotherschess.data.wifi.WifiRooms
import com.evglukhov.twobrotherschess.data.wifi.wifiPermissions
import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.roomLabel
import com.evglukhov.twobrotherschess.ui.theme.ChessPrimary
import kotlinx.coroutines.delay
import java.util.UUID

private const val MAX_ROOMS = 24
private const val SEARCH_WINDOW_MS = 20_000L
private const val ROOM_CODE_START = 19
private const val ROOM_CODE_END = 23

@Composable
internal fun WifiSearch(state: FindGameUiState, choose: (UUID) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val wifi = remember(context) { WifiRooms(context) }
    var attempt by remember { mutableIntStateOf(0) }
    var message by remember { mutableIntStateOf(R.string.wifi_hint) }
    val rooms = remember { mutableStateListOf<UUID>() }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        attempt++
    }
    LaunchedEffect(attempt, owner, wifi) {
        if (attempt == 0) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            rooms.clear()
            try {
                wifi.start(null, { message = it }) { id ->
                    if (id !in rooms && rooms.size < MAX_ROOMS) rooms.add(id)
                }
                delay(SEARCH_WINDOW_MS)
                if (message == R.string.wifi_searching || message == R.string.wifi_starting) {
                    message = if (rooms.isEmpty()) R.string.wifi_empty else R.string.wifi_join
                }
            } finally {
                wifi.stop()
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    TextButton(onClick = { permission.launch(wifiPermissions) }, enabled = state.canSearchAgain) {
        Text(stringResource(R.string.wifi_search), color = ChessPrimary)
    }
    Text(stringResource(message), textAlign = TextAlign.Center)
    rooms.filterNot { id -> state.devices.any { it.gameId == id } }.forEach { id ->
        key(id) {
            LaunchedEffect(id) {
                delay(BluetoothGameService.lifetimeOnDiscovery(id))
                rooms.remove(id)
            }
            val time = checkNotNull(BluetoothGameService.timeFor(id))
            TextButton(onClick = { choose(id) }, enabled = state.canSearchAgain) {
                val code = id.toString().substring(ROOM_CODE_START, ROOM_CODE_END)
                Text(stringResource(R.string.wifi_room, code, roomLabel(time)), color = ChessPrimary)
            }
        }
    }
}

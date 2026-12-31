package com.evglukhov.twobrotherschess.ui.screens.findgame

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameService
import com.evglukhov.twobrotherschess.data.wifi.WifiRooms
import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.roomLabel
import com.evglukhov.twobrotherschess.ui.theme.ChessPrimary
import kotlinx.coroutines.delay
import java.util.UUID

private const val MAX_ROOMS = 24
private const val SEARCH_WINDOW_MS = 20_000L
private const val ROOM_CODE_START = 19
private const val ROOM_CODE_END = 23

@Composable
internal fun rememberWifiRooms(scanning: Boolean): List<UUID> {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val wifi = remember(context) { WifiRooms(context) }
    val rooms = remember { mutableStateListOf<UUID>() }
    LaunchedEffect(scanning, owner, wifi) {
        if (!scanning) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            rooms.clear()
            try {
                wifi.start(null, status = {}) { id ->
                    if (id !in rooms && rooms.size < MAX_ROOMS) rooms.add(id)
                }
                delay(SEARCH_WINDOW_MS)
            } finally {
                wifi.stop()
            }
        }
    }
    rooms.toList().forEach { id ->
        key(id) {
            LaunchedEffect(id) {
                delay(BluetoothGameService.lifetimeOnDiscovery(id))
                rooms.remove(id)
            }
        }
    }
    return rooms
}

@Composable
internal fun WifiSearch(rooms: List<UUID>, enabled: Boolean, choose: (UUID) -> Unit) {
    rooms.forEach { id ->
        key(id) {
            val time = checkNotNull(BluetoothGameService.timeFor(id))
            TextButton(onClick = { choose(id) }, enabled = enabled) {
                val code = id.toString().substring(ROOM_CODE_START, ROOM_CODE_END)
                Text(stringResource(R.string.wifi_room, code, roomLabel(time)), color = ChessPrimary)
            }
        }
    }
}

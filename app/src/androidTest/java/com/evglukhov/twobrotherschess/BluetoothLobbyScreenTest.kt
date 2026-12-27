package com.evglukhov.twobrotherschess

import android.content.res.Configuration
import androidx.compose.runtime.mutableStateOf
import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.BluetoothLobbyStatus
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.evglukhov.twobrotherschess.data.bluetooth.Side
import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.BluetoothLobbyScreen
import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.BluetoothLobbyUiState
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class BluetoothLobbyScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun wifiPublishingStatus() {
        val message = mutableStateOf(R.string.wifi_permission)
        compose.setContent {
            TwoBrothersChessTheme {
                BluetoothLobbyScreen(
                    uiState = BluetoothLobbyUiState(status = BluetoothLobbyStatus.Hosting, wifiStatus = message.value),
                    onBackClick = {}, onFindGameClick = {}, onCreateGameClick = {},
                    onSendInvitationDecision = {}, onPublishWifi = { message.value = R.string.wifi_published },
                )
            }
        }
        compose.onNodeWithText("Enable Wi-Fi Direct discovery").performScrollTo().performClick()
        compose.onNodeWithText("Also visible via Wi-Fi Direct").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun hostingShowsOneCardWithCurrentSide() {
        val side = mutableStateOf(Side.White)
        compose.setContent {
            TwoBrothersChessTheme {
                BluetoothLobbyScreen(
                    uiState = BluetoothLobbyUiState(status = BluetoothLobbyStatus.Hosting, hostSide = side.value),
                    onBackClick = {},
                    onFindGameClick = {},
                    onCreateGameClick = {},
                    onSendInvitationDecision = {},
                    modifier = Modifier.requiredSize(320.dp, 460.dp),
                )
            }
        }
        for (choice in listOf(Side.White, Side.Black, Side.Random)) {
            compose.runOnIdle { side.value = choice }
            compose.onNodeWithText("Local Multiplayer").assertIsDisplayed()
            compose.onNodeWithText(choice.name).assertIsDisplayed()
            compose.onNodeWithText("Visible").assertIsDisplayed()
            compose.onNodeWithText("Waiting for a player…").assertIsDisplayed()
        }
    }

    @Test
    fun compactMenuFitsWithoutScrolling() {
        compose.setContent {
            val small = Configuration(LocalConfiguration.current).apply {
                screenWidthDp = 320
                screenHeightDp = 568
            }
            CompositionLocalProvider(LocalConfiguration provides small) {
                TwoBrothersChessTheme {
                    BluetoothLobbyScreen(
                        uiState = BluetoothLobbyUiState(),
                        onBackClick = {},
                        onFindGameClick = {},
                        onCreateGameClick = {},
                        onSendInvitationDecision = {},
                        modifier = Modifier.requiredSize(320.dp, 460.dp),
                    )
                }
            }
        }
        for (label in listOf("Create Game", "Find Game", "Game History")) {
            compose.onNodeWithText(label).assertIsDisplayed().assertHeightIsEqualTo(56.dp)
        }
    }

    @Test
    fun hostingRequiresSideConfirmation() {
        val requests = mutableListOf<Side>()
        compose.setContent {
            TwoBrothersChessTheme {
                BluetoothLobbyScreen(
                    uiState = BluetoothLobbyUiState(),
                    onBackClick = {},
                    onFindGameClick = {},
                    onCreateGameClick = { requests.add(it) },
                    onSendInvitationDecision = {},
                )
            }
        }
        compose.onNodeWithText("Game Settings").assertDoesNotExist()
        compose.onNodeWithText("Create Game").performScrollTo().performClick()
        compose.onNodeWithText("White").performClick()
        compose.onNodeWithContentDescription("Close").performClick()
        compose.runOnIdle { assertEquals(0, requests.size) }

        compose.onNodeWithText("Create Game").performScrollTo().performClick()
        compose.onNodeWithText("Black").performScrollTo().performClick().assertIsSelected()
        compose.runOnIdle { assertEquals(0, requests.size) }
        compose.onNode(hasText("Create Game") and hasAnyAncestor(isDialog()))
            .performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf(Side.Black), requests) }

        compose.onNodeWithText("Create Game").performScrollTo().performClick()
        compose.onNodeWithText("Surprise me").assertIsSelected()
        compose.onNode(hasText("Create Game") and hasAnyAncestor(isDialog()))
            .performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf(Side.Black, Side.Random), requests) }
    }
}

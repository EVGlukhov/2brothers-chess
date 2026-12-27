package com.evglukhov.twobrotherschess

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import com.evglukhov.twobrotherschess.data.bluetooth.GamePhase
import com.evglukhov.twobrotherschess.data.bluetooth.GameTick
import com.evglukhov.twobrotherschess.data.bluetooth.Side
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import com.evglukhov.twobrotherschess.ui.screens.findgame.ScanError
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.evglukhov.twobrotherschess.data.bluetooth.NearbyBluetoothDevice
import com.evglukhov.twobrotherschess.ui.screens.findgame.ConnectionState
import com.evglukhov.twobrotherschess.ui.screens.findgame.FindGameScreen
import com.evglukhov.twobrotherschess.ui.screens.findgame.FindGameUiState
import com.evglukhov.twobrotherschess.ui.screens.findgame.ScanState
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FindGameScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun wifiSearchWithBluetoothOff() {
        compose.setContent {
            TwoBrothersChessTheme {
                FindGameScreen(
                    uiState = FindGameUiState(scan = ScanState.Failed(ScanError.BluetoothDisabled)),
                    onBackClick = {}, onSearchAgain = { error("Unexpected Bluetooth scan") },
                    onDeviceClick = { _, _ -> error("Unexpected connection") },
                )
            }
        }
        compose.onNodeWithText("Search via Wi-Fi Direct").performScrollTo().assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun searchAndJoinRequireConfirmationAndHostAcceptance() {
        val device = NearbyBluetoothDevice("Alex", "00:11:22:33:44:55", hostSide = Side.White)
        val state = mutableStateOf(FindGameUiState())
        var searches = 0
        var joins = 0
        compose.setContent {
            TwoBrothersChessTheme {
                FindGameScreen(
                    uiState = state.value,
                    onBackClick = {},
                    onSearchAgain = {
                        searches++
                        state.value = FindGameUiState(ScanState.Finished, listOf(device))
                    },
                    onDeviceClick = { selected, _ ->
                        assertEquals(device, selected)
                        joins++
                        state.value =
                            state.value.copy(
                                connection = ConnectionState.WaitingForHostDecision("Alex")
                            )
                    },
                )
            }
        }
        compose.runOnIdle { assertEquals(0, searches) }
        compose.onNodeWithText("Search for Games").performScrollTo().performClick()
        compose.onNodeWithText("Alex").performClick()
        compose.onNodeWithText("Your side: Black").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, joins) }
        compose.onNode(hasText("Join Game") and hasClickAction()).performScrollTo().performClick()
        compose
            .onNodeWithText("Waiting for the host", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(1, joins)
            state.value = state.value.copy(connection = ConnectionState.Accepted(GameTick(GamePhase.Three)))
        }
        compose.onNodeWithText("Your side: Black").assertIsDisplayed()
        compose.onNodeWithText("3").assertIsDisplayed()
        compose.onNodeWithText("Open chessboard").assertDoesNotExist()
        compose.onNodeWithText("Chessboard").assertDoesNotExist()
        compose.runOnIdle {
            state.value = state.value.copy(connection = ConnectionState.Accepted(GameTick(GamePhase.Playing)))
        }
        compose.onNodeWithText("Chessboard").assertIsDisplayed()
    }

    @Test
    fun emptySearchOffersAnotherScan() {
        var attempts = 0
        compose.setContent {
            TwoBrothersChessTheme {
                FindGameScreen(
                    uiState = FindGameUiState(scan = ScanState.Finished),
                    onBackClick = {},
                    onSearchAgain = { attempts++ },
                    onDeviceClick = { _, _ -> },
                )
            }
        }
        compose.onNodeWithText("Scan Again").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, attempts) }
    }

    @Test
    fun randomHostOffersSideBeforeConnecting() {
        val device = NearbyBluetoothDevice("Alex", "00:11:22:33:44:55", hostSide = Side.Random)
        val choices = mutableListOf<Side>()
        compose.setContent {
            TwoBrothersChessTheme {
                FindGameScreen(
                    uiState = FindGameUiState(ScanState.Finished, listOf(device)),
                    onBackClick = {},
                    onSearchAgain = {},
                    onDeviceClick = { _, side -> choices.add(side) },
                )
            }
        }
        compose.onNodeWithText("Alex").performClick()
        for (label in listOf("White", "Black", "Surprise me")) {
            compose.onNode(hasText("Join Game") and hasClickAction()).performScrollTo().performClick()
            compose.onNodeWithText(label).performScrollTo().performClick()
            compose.onNode(hasText("Join Game") and hasAnyAncestor(isDialog()))
                .performScrollTo().performClick()
        }
        compose.runOnIdle { assertEquals(listOf(Side.White, Side.Black, Side.Random), choices) }
    }
}

package com.evglukhov.twobrotherschess

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.data.bluetooth.GamePhase
import com.evglukhov.twobrotherschess.data.bluetooth.GameTick
import com.evglukhov.twobrotherschess.data.bluetooth.Side
import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.BluetoothLobbyScreen
import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.BluetoothLobbyStatus
import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.BluetoothLobbyUiState
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class IncomingInvitationTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun leavingCountdownAllowsAnotherInvitation() {
        val state = mutableStateOf(BluetoothLobbyUiState(
            status = BluetoothLobbyStatus.InvitationAccepted(GameTick(GamePhase.Three)),
            hostSide = Side.White,
        ))
        compose.setContent {
            TwoBrothersChessTheme {
                BluetoothLobbyScreen(
                    uiState = state.value,
                    onBackClick = { state.value = BluetoothLobbyUiState() },
                    onFindGameClick = {},
                    onCreateGameClick = {},
                    onSendInvitationDecision = {},
                )
            }
        }
        compose.onNodeWithText("3").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.mainClock.advanceTimeBy(4000)
        compose.onNodeWithText("Chessboard").assertDoesNotExist()
        compose.onNodeWithText("Create Game").assertIsDisplayed()
        compose.runOnIdle {
            state.value = BluetoothLobbyUiState(
                status = BluetoothLobbyStatus.InvitationAccepted(GameTick(GamePhase.Three)),
                hostSide = Side.Black,
            )
        }
        compose.onNodeWithText("Your side: Black").assertIsDisplayed()
        compose.onNodeWithText("3").assertIsDisplayed()
    }

    @Test fun acceptAsBlack() = checkDecision(Side.Black, true)

    @Test fun declineAsWhite() = checkDecision(Side.White, false)

    private fun checkDecision(side: Side, accept: Boolean) {
        val state = mutableStateOf(BluetoothLobbyUiState(
            status = BluetoothLobbyStatus.IncomingInvitation(),
            hostSide = side,
        ))
        val decisions = mutableListOf<Boolean>()
        compose.setContent {
            TwoBrothersChessTheme {
                BluetoothLobbyScreen(
                    uiState = state.value,
                    onBackClick = {},
                    onFindGameClick = {},
                    onCreateGameClick = {},
                    onSendInvitationDecision = {
                        decisions.add(it)
                        state.value = state.value.copy(status = BluetoothLobbyStatus.IncomingInvitation(it))
                    },
                    modifier = Modifier.requiredSize(320.dp, 460.dp),
                )
            }
        }
        compose.onNodeWithText("Incoming Invitation").assertIsDisplayed()
        compose.onNodeWithText(side.name).assertIsDisplayed()
        compose.onNodeWithText("Nearby").assertIsDisplayed()
        compose.onNodeWithText("Accept").assertIsDisplayed()
        compose.onNodeWithText("Decline").assertIsDisplayed()
        compose.onNodeWithText(if (accept) "Accept" else "Decline").performClick()
        compose.onNodeWithText(if (accept) "Connecting…" else "Sending your response…").assertIsDisplayed()
        compose.onNodeWithText("Accept").assertDoesNotExist()
        compose.onNodeWithText("Decline").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(listOf(accept), decisions)
            state.value = state.value.copy(
                status = if (accept) BluetoothLobbyStatus.InvitationAccepted(GameTick(GamePhase.Three))
                    else BluetoothLobbyStatus.Idle,
                showDeclined = !accept,
            )
        }
        if (accept) {
            compose.onNodeWithText("Open chessboard").assertDoesNotExist()
            compose.onNodeWithText("Players connected").assertIsDisplayed()
            compose.onNodeWithText("3").assertIsDisplayed()
            compose.onNodeWithText("Your side: Black").assertIsDisplayed()
            for (phase in listOf(GamePhase.Two, GamePhase.One, GamePhase.Start, GamePhase.Playing)) {
                compose.runOnIdle {
                    state.value = state.value.copy(status = BluetoothLobbyStatus.InvitationAccepted(GameTick(phase)))
                }
                val expected = when (phase) {
                    GamePhase.Playing -> "Chessboard"
                    GamePhase.Start -> "Game Start!"
                    else -> phase.seconds.toString()
                }
                compose.onNodeWithText(expected).assertIsDisplayed()
            }
        } else {
            compose.onNodeWithText("Invitation Declined").assertIsDisplayed()
            compose.onNodeWithText("Create Game").assertIsDisplayed()
        }
    }
}

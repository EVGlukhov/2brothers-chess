package com.evglukhov.twobrotherschess.ui.screens.online

import androidx.lifecycle.viewModelScope
import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.game.GameConfig
import com.evglukhov.twobrotherschess.game.GameSession
import com.evglukhov.twobrotherschess.protocol.ClockState
import com.evglukhov.twobrotherschess.protocol.PlayerInfo
import com.evglukhov.twobrotherschess.protocol.ServerEvent
import com.evglukhov.twobrotherschess.protocol.TimeControl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnlineGameViewModelTest {
    private lateinit var model: OnlineGameViewModel
    private val config = GameConfig("Alice", "Bob")
    private val white = PlayerColor.WHITE
    private val black = PlayerColor.BLACK
    private val opponent = PlayerInfo("b", "Bob")
    private val clocks = ClockState(0, 0, white)
    private val start = ServerEvent.GameStarted(
        "g", 1, white, 0, GameSession(config).state.position.fen, TimeControl.NONE, opponent,
    )

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        model = OnlineGameViewModel()
    }

    @After
    fun cleanup() {
        model.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    private fun accepted(vararg moves: String) = ServerEvent.MoveAccepted(
        "g", 1, moves.size, moves.lastIndex, "c1", moves.last(),
        GameSession.restore(config, moves.toList()).state.position.fen, clocks,
    )

    @Test
    fun lateScreenSeesStartAndBothMovesWithSameCommandId() = runBlocking {
        model.onEvent(start)
        val screen = model.uiState
        assertEquals(start.fen, screen.value.state?.position?.fen)
        model.onEvent(accepted("e2e4"))
        val reply = accepted("e2e4", "e7e5")
        model.onEvent(reply)
        model.onEvent(reply)
        model.onEvent(start)
        assertEquals(2, screen.value.state?.ply)
        assertEquals(reply.fen, screen.value.state?.position?.fen)
        assertEquals(white, screen.value.state?.position?.turn)
    }

    @Test
    fun snapshotReplacesSessionAndIgnoresOldRound() = runBlocking {
        val first = accepted("e2e4")
        model.onEvent(ServerEvent.Snapshot(
            "g", 1, 1, first.fen, listOf(first.uci), clocks,
            mapOf(white to PlayerInfo("a", "Alice"), black to opponent), TimeControl.NONE,
        ))
        model.onEvent(accepted("e2e4", "e7e5"))
        assertEquals(2, model.uiState.value.state?.ply)
        model.onEvent(start.copy(round = 2))
        model.onEvent(first)
        assertEquals(0, model.uiState.value.state?.ply)
    }

    @Test
    fun offlineLeaveDoesNotClaimSuccess() = runBlocking {
        model.onEvent(start)
        assertFalse(model.leave())
        assertTrue(model.uiState.value.leaveFailed)
        model.onEvent(ServerEvent.GameLeft("g", 2))
        assertFalse(model.uiState.value.left)
        model.onEvent(ServerEvent.GameLeft("g", 1))
        assertTrue(model.uiState.value.left)
    }

    @Test
    fun onlyProtocolMinutesOrUnlimitedAreAllowed() {
        assertTrue(OnlineLobbyUiState(minutes = null).validTime)
        assertTrue(OnlineLobbyUiState(minutes = 17).validTime)
        assertFalse(OnlineLobbyUiState(minutes = 0).validTime)
        assertFalse(OnlineLobbyUiState(minutes = 181).validTime)
    }
}

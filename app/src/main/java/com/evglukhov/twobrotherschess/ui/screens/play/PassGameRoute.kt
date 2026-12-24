package com.evglukhov.twobrotherschess.ui.screens.play

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.game.*
import com.evglukhov.twobrotherschess.ui.screens.board.BoardModel
import com.evglukhov.twobrotherschess.ui.screens.board.GameBoardScreen
import com.evglukhov.twobrotherschess.ui.screens.settings.LocalPlayerSettings
import com.evglukhov.twobrotherschess.ui.screens.settings.Preference

internal class PassGameViewModel(private val saved: SavedStateHandle) : ViewModel() {
    val rotate = saved.get<String>("rotate").toBoolean()
    private val minutes = saved.get<String>("minutes")?.toIntOrNull()?.takeIf { it > 0 }
    private var session: GameSession? = null
    var state by mutableStateOf<GameState?>(null)
        private set

    fun start(white: String, black: String) {
        if (session != null) return
        val config = GameConfig(saved["white"] ?: white, saved["black"] ?: black, minutes)
        saved["white"] = config.white
        saved["black"] = config.black
        val history = saved.get<ArrayList<String>>("moves").orEmpty()
        session = GameSession.restore(config, history)
        state = session?.state
    }

    fun move(uci: String) {
        val game = session ?: return
        val before = game.state
        if (game.submit(MoveRequest(before.position.turn, before.ply, uci)) == null) publish(game)
    }

    fun undo() {
        val game = session ?: return
        if (game.undo()) publish(game)
    }

    private fun publish(game: GameSession) {
        state = game.state
        saved["moves"] = ArrayList(game.state.moves.map { it.uci })
    }
}

@Composable
internal fun PassGameRoute(
    modifier: Modifier,
    boardModel: BoardModel?,
    onBackClick: () -> Unit,
    model: PassGameViewModel = viewModel(),
) {
    val prefs = LocalPlayerSettings.current?.prefs ?: return
    val guest = stringResource(R.string.game_guest)
    LaunchedEffect(model) { model.start(prefs.playerName, guest) }
    val state = model.state ?: return
    GameBoardScreen(
        state = state,
        rotate = model.rotate,
        showMoves = prefs[Preference.Legal] == 1,
        showCoordinates = prefs[Preference.Coordinates] == 1,
        showLast = prefs[Preference.Highlight] == 1,
        confirmMoves = prefs[Preference.Confirm] == 1,
        onMove = model::move,
        onUndo = model::undo,
        boardModel = boardModel,
        onBack = onBackClick,
        modifier = modifier,
    )
}
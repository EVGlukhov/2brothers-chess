package com.evglukhov.twobrotherschess.ui.screens.play

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.game.*
import com.evglukhov.twobrotherschess.ui.screens.board.BoardModel
import com.evglukhov.twobrotherschess.ui.screens.board.GameBoardScreen
import com.evglukhov.twobrotherschess.ui.screens.board.rememberGameExit
import com.evglukhov.twobrotherschess.ui.screens.settings.LocalPlayerSettings
import com.evglukhov.twobrotherschess.ui.screens.settings.Preference
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay

private fun nowMs() = System.nanoTime() / 1_000_000L

internal class PassGameViewModel(private val saved: SavedStateHandle) : ViewModel() {
    private var store: PassSave? = null
    private var exiting = false
    private val minutes get() = saved.get<String>("minutes")?.toIntOrNull()?.takeIf { it > 0 }
    private var clock = minutes?.let { ChessClock(it, saved = saved["clock"]) }
    private var session: GameSession? = null
    private var visible = false
    val config get() = checkNotNull(session).config
    var state by mutableStateOf<GameState?>(null)
        private set
    var previous by mutableStateOf<GameState?>(null)
        private set
    var reading by mutableStateOf(clock?.read(0))
        private set
    var paused by mutableStateOf(saved.get<Boolean>("paused") ?: false)
        private set

    var swapped by mutableStateOf(saved.get<Boolean>("swapped") ?: false)
        private set

    fun decide(outcome: Decision) {
        val game = session ?: return
        if (!paused || previous != null || !game.finish(outcome)) return
        saved["decision"] = outcome.name
        paused = false
        saved["paused"] = false
        publish(game, nowMs())
    }

    fun restart(rematch: Boolean) {
        if (previous != null || (rematch && state?.isFinished != true)) return
        val old = config
        val next = if (rematch) old.copy(white = old.black, black = old.white) else old
        swapped = swapped xor rematch
        saved["swapped"] = swapped
        saved["white"] = next.white
        saved["black"] = next.black
        saved.remove<String>("decision")
        paused = false
        saved["paused"] = false
        clock = minutes?.let { ChessClock(it) }
        val game = GameSession(next)
        session = game
        publish(game, nowMs())
    }

    fun attach(storage: PassSave, autosave: Boolean) {
        if (session != null) return
        if (saved.get<String>("minutes") == "resume") {
            storage.restore(saved)
            swapped = saved["swapped"] ?: false
            clock = minutes?.let { ChessClock(it, saved = saved["clock"]) }
            reading = clock?.read(0)
        }
        if (autosave) store = storage else storage.clear()
    }

    private fun persist(now: Long) {
        val storage = store ?: return
        val current = state ?: return
        if (exiting) return
        if (current.isFinished) storage.clear()
        else storage.write(config, swapped, current.moves.map { it.uci }, clock?.save(now))
    }

    fun leave(keep: Boolean) {
        if (keep) persist(nowMs()) else store?.clear()
        exiting = true
    }

    fun start(white: String, black: String) {
        if (session != null) return
        val config = GameConfig(saved["white"] ?: white, saved["black"] ?: black, minutes)
        saved["white"] = config.white
        saved["black"] = config.black
        val history = saved.get<ArrayList<String>>("moves").orEmpty()
        val game = GameSession.restore(config, history)
        session = game
        saved.get<String>("decision")?.let { game.finish(Decision.valueOf(it)) }
        if (reading?.get(game.state.position.turn) == 0L) game.expire()
        state = game.state
    }

    fun setVisible(value: Boolean, now: Long = nowMs()) {
        visible = value
        syncClock(now)
    }

    fun togglePause() {
        paused = !paused
        saved["paused"] = paused
        syncClock(nowMs())
    }

    private fun syncClock(now: Long) {
        val game = session ?: return
        val timer = clock ?: return persist(now)
        if (visible && !paused && previous == null && !game.state.isFinished) timer.resume(game.state.position.turn, now)
        else timer.pause(now)
        tick(now)
        saved["clock"] = timer.save(now)
        persist(now)
    }

    fun tick(now: Long = nowMs()) {
        val game = session ?: return
        val timer = clock ?: return
        val time = timer.read(now)
        reading = time
        if (!game.state.isFinished && time[game.state.position.turn] == 0L) {
            timer.pause(now)
            game.expire()
            state = game.state
            saved["clock"] = timer.save(now)
            persist(now)
        }
    }

    fun finishTransition(now: Long = nowMs()) {
        if (previous == null) return
        previous = null
        syncClock(now)
    }

    fun move(uci: String, now: Long = nowMs(), animate: Boolean = false) {
        val game = session ?: return
        if (paused || previous != null) return
        tick(now)
        val before = game.state
        if (game.submit(MoveRequest(before.position.turn, before.ply, uci)) == null) {
            clock?.moved(before.position.turn, now)
            if (animate) previous = before
            publish(game, now)
        }
    }

    fun undo() {
        val game = session ?: return
        if (!paused && previous == null && game.undo()) {
            clock?.undo()
            publish(game, nowMs())
        }
    }

    private fun publish(game: GameSession, now: Long) {
        state = game.state
        saved["moves"] = ArrayList(game.state.moves.map { it.uci })
        syncClock(now)
    }
}

@Composable
internal fun PassGameRoute(
    modifier: Modifier,
    boardModel: BoardModel?,
    onBackClick: () -> Unit,
    onSaved: () -> Unit,
    model: PassGameViewModel = viewModel(),
) {
    val prefs = LocalPlayerSettings.current?.prefs ?: return
    val guest = stringResource(R.string.game_guest)
    val context = LocalContext.current
    val autosave = prefs[Preference.Autosave] == 1
    LaunchedEffect(model) {
        model.attach(PassSave(context), autosave)
        model.start(prefs.playerName, guest)
    }
    val state = model.state ?: return
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, model, model.paused, state.isFinished) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            model.setVisible(true)
            try {
                if (model.paused || state.isFinished || model.config.minutesPerPlayer == null) awaitCancellation()
                while (true) {
                    delay(200)
                    model.tick()
                }
            } finally {
                model.setVisible(false)
            }
        }
    }
    val exit = rememberGameExit(model)
    GameBoardScreen(
        exiting = exit.exiting,
        state = state,
        config = model.config,
        profile = prefs,
        clock = { model.reading },
        paused = model.paused,
        onPause = model::togglePause,
        rotate = prefs[Preference.AutoRotate] == 1,
        boardAngle = prefs[Preference.BoardAngle],
        blackAtBottom = prefs[Preference.Orientation] == 1,
        showMoves = prefs[Preference.Legal] == 1,
        showCoordinates = prefs[Preference.Coordinates] == 1,
        showLast = prefs[Preference.Highlight] == 1,
        confirmMoves = prefs[Preference.Confirm] == 1,
        previous = model.previous,
        onTransitionEnd = { model.finishTransition() },
        onMove = { model.move(it, animate = true) },
        onUndo = model::undo,
        boardModel = boardModel,
        onBack = { exit.request { model.leave(false); onBackClick() } },
        saveExit = if (autosave) ({ exit.request { model.leave(true); onSaved() } }) else null,
        onNewGame = { model.restart(false) },
        onRematch = { model.restart(true) },
        swapped = model.swapped,
        decide = model::decide,
        modifier = modifier,
    )
}

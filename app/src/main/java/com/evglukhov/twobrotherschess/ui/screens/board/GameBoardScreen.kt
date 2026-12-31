package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.chess.*
import androidx.activity.compose.BackHandler
import com.evglukhov.twobrotherschess.ui.screens.settings.Preference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.evglukhov.twobrotherschess.game.*
import com.evglukhov.twobrotherschess.ui.screens.settings.AppPreferences
import io.github.sceneview.ModelLoadState
import com.evglukhov.twobrotherschess.ui.kit.*
import com.evglukhov.twobrotherschess.ui.theme.*

@Composable
internal fun GameBoardScreen(
    state: GameState,
    config: GameConfig,
    profile: AppPreferences,
    clock: () -> ClockReading?,
    paused: Boolean,
    onPause: () -> Unit,
    rotate: Boolean,
    showMoves: Boolean,
    showCoordinates: Boolean,
    showLast: Boolean,
    confirmMoves: Boolean,
    onMove: (String) -> Unit,
    onUndo: () -> Unit,
    boardModel: BoardModel?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    boardAngle: Int = 1,
    blackAtBottom: Boolean = false,
    previous: GameState? = null,
    preview: GameState? = null,
    onTransitionEnd: () -> Unit = {},
    onNewGame: () -> Unit = onBack,
    onRematch: () -> Unit = onNewGame,
    swapped: Boolean = false,
    decide: (Decision) -> Unit = {},
    saveExit: (() -> Unit)? = null,
    localSide: PlayerColor? = null,
    opponentAvatar: Int = -1,
    awaitingPeer: Boolean = false,
    exiting: Boolean = false,
    requestPause: () -> Unit = {},
    increment: Int = 0,
    pauseEnabled: Boolean = true,
    newGameEnabled: Boolean = true,
    undoEnabled: Boolean = true,
    voice: com.evglukhov.twobrotherschess.data.voice.VoiceChat? = null,
    peerDecision: (Decision) -> Unit = {},
) {
    val audio = LocalAudio.current
    BoardAudio(state, localSide, clock, paused || awaitingPeer)
    val multiplayer = localSide != null
    var drawerOpen by remember(multiplayer, awaitingPeer, state.isFinished) { mutableStateOf(false) }
    val placement = profile[Preference.VoicePlacement]
    var tab by rememberSaveable(state.ply, state.isFinished, paused, awaitingPeer) { mutableStateOf<GameTab?>(null) }
    val invitation = voice?.let { rememberVoiceInvitation(it, tab == GameTab.Voice, profile) }
    var cursor by rememberSaveable(tab, state.ply) { mutableIntStateOf(state.ply) }
    var options by rememberSaveable(tab) { mutableStateOf(false) }
    var initial by remember { mutableStateOf<Decision?>(null) }
    var legal by rememberSaveable(showMoves) { mutableStateOf(showMoves) }
    var coords by rememberSaveable(showCoordinates) { mutableStateOf(showCoordinates) }
    var highlight by rememberSaveable(showLast) { mutableStateOf(showLast) }
    val review by produceState<GameState?>(null, cursor, tab, state.moves) {
        value = if (tab == GameTab.Moves && cursor < state.ply) withContext(Dispatchers.Default) {
            GameSession.restore(config, state.moves.take(cursor).map { it.uci }).state
        } else null
    }
    val displayed = preview ?: if (tab == GameTab.Moves && cursor < state.ply) review ?: state else state
    val position = state.position
    var selected by rememberSaveable(state.ply, preview != null) { mutableStateOf<String?>(null) }
    var pending by rememberSaveable(state.ply, preview != null) { mutableStateOf<String?>(null) }
    val prefer3D = profile[Preference.Dimensions] == 1
    var projectionFailed by remember(prefer3D, boardModel) { mutableStateOf(false) }
    val flipped = if (rotate) position.turn == PlayerColor.BLACK else blackAtBottom
    val transition = remember(previous) {
        previous?.let { TurnTransition(it, preview ?: state, rotate && !state.isFinished) }
    }
    val finish by rememberUpdatedState(onTransitionEnd)
    LaunchedEffect(transition) {
        if (transition != null) {
            transition.play()
            finish()
        }
    }
    val locked = transition != null
    val failed = prefer3D && (projectionFailed || boardModel?.state is ModelLoadState.Failed)
    val use3D = prefer3D && boardModel != null && !failed
    val finalFlip = if (rotate && state.isFinished) position.turn == PlayerColor.WHITE else flipped
    val topPlayer = if (finalFlip) PlayerColor.WHITE else PlayerColor.BLACK
    val bottomPlayer = if (finalFlip) PlayerColor.BLACK else PlayerColor.WHITE
    val targets = if (state.isFinished) emptyList() else position.legalMoves.filter { it.from == selected }
    BackHandler(enabled = (locked || !state.isFinished) && !paused) { if (!locked) { initial = null; onPause() } }
    BackHandler(enabled = tab != null) { tab = null }
    fun tap(square: String) {
        if (tab != null) return
        if (state.isFinished || paused || locked || awaitingPeer || (multiplayer && position.turn != localSide)) return
        val options = position.legalMoves.filter { it.from == selected && it.to == square }
        when {
            square == selected -> selected = null
            options.isNotEmpty() -> {
                if (options.size > 1 || confirmMoves) pending = square
                else onMove(options.single().uci)
            }
            position.legalMoves.any { it.from == square } -> selected = square
            else -> {
                if (selected != null) audio.play(Cue.Invalid)
                selected = null
            }
        }
    }

    var info by rememberSaveable(state.isFinished) { mutableStateOf(false) }
    var restart by rememberSaveable(state.isFinished) { mutableStateOf(false) }
    if (info && !exiting) {
        val close = { info = false }
        val time = config.minutesPerPlayer?.let {
            if (increment > 0) stringResource(R.string.settings_custom_time, it, increment)
            else stringResource(R.string.match_minutes, it)
        }
            ?: stringResource(R.string.game_no_time)
        GameDialog(
            stringResource(R.string.match_info), stringResource(if (multiplayer) R.string.local_multiplayer else R.string.pass_and_play), "i",
            R.string.done, close, close,
        ) {
            Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)
                .border(1.dp, ChessOutline, ChessUi.shape).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.pass_time) + " · " + time, color = ChessOnBackground)
                Text(stringResource(R.string.game_side_white) + " · " + config.white, color = ChessOnBackground)
                Text(stringResource(R.string.game_side_black) + " · " + config.black, color = ChessOnBackground)
            }
        }
    }
    if (restart && !state.isFinished && !exiting) {
        GameDialog(
            stringResource(R.string.restart_title), stringResource(R.string.restart_hint), "↻",
            R.string.new_match, { restart = false; onNewGame() }, { restart = false }, R.string.game_back,
        )
    }
    val input = if (exiting) Modifier.clearAndSetSemantics { }.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    } else Modifier
    Column(modifier.then(input).fillMaxSize().padding(top = ChessUi.topInset, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            Column(Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                ChessBackButton({ if (!locked) { if (state.isFinished) onBack() else { initial = null; onPause() } } })
                if (voice != null && placement == 2) VoiceIndicator(voice) { tab = GameTab.Voice }
                Spacer(Modifier.weight(1f))
                if (multiplayer && !awaitingPeer) {
                    ChessMenuButton { drawerOpen = true }
                } else if (multiplayer) {
                    Text(stringResource(R.string.peer_wait),
                        color = ChessPrimary, modifier = Modifier.padding(end = 12.dp))
                }
            }
            TurnContent(transition, state) { shown ->
                Text(gameStatus(shown),
                    color = ChessOnBackground, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp).semantics { liveRegion = LiveRegionMode.Polite })
            }
            TurnContent(transition, state) { shown ->
                val side = if (shown !== state && transition?.rotate == true) bottomPlayer else topPlayer
                GamePlayerCard(side, shown, config, profile, clock, swapped, opponentAvatar)
            }
            Box(Modifier.fillMaxWidth().weight(1f).graphicsLayer {
                alpha = transition?.brightness(use3D) ?: 1f
            }, contentAlignment = Alignment.Center) {
                val destinations = if (legal && tab == null) targets.map { it.to }.toSet() else emptySet()
                if (use3D) {
                    // Retry once per position before falling back to the playable 2D board.
                    var retried by remember(displayed.position) { mutableStateOf(false) }
                    key(boardModel) {
                        ChessBoard3D(boardModel, game = GameScene(
                            displayed, finalFlip, boardAngle, selected.takeIf { tab == null },
                            destinations, highlight, coords, { tap(it) },
                            onProjectionFailed = {
                                if (retried) {
                                    projectionFailed = true
                                } else {
                                    retried = true
                                    boardModel.retry()
                                }
                            },
                            transition = transition,
                        ))
                    }
                } else {
                    PlayableBoard(
                        transition, displayed, selected.takeIf { tab == null }, destinations,
                        flipped = if (transition?.beforeFlip == true) !finalFlip else finalFlip,
                        showCoordinates = coords, showLast = highlight, onSquare = { tap(it) },
                        modifier = Modifier.padding(horizontal = 12.dp).aspectRatio(1f),
                    )
                }
                if (invitation != null && !exiting) {
                    VoiceInvitationBanner(
                        invitation, config.player(topPlayer), tab == null && !awaitingPeer && !drawerOpen,
                        Modifier.align(Alignment.TopCenter),
                    ) {
                        invitation.joinRequested = true
                        tab = GameTab.Voice
                    }
                }
            }
            TurnContent(transition, state) { shown ->
                val side = if (shown !== state && transition?.rotate == true) topPlayer else bottomPlayer
                GamePlayerCard(side, shown, config, profile, clock, swapped, opponentAvatar)
            }
            if (failed) Text(stringResource(R.string.board_fallback), color = ChessMutedText)
            }
            if (voice != null && tab == null && placement == 1) {
                FloatingVoice(voice) { tab = GameTab.Voice }
            }
            tab?.let { active ->
                Box(Modifier.matchParentSize().clickable(interactionSource = null, indication = null) { tab = null },
                    contentAlignment = Alignment.BottomCenter) {
                    GamePanel(active, { tab = null }) {
                        when (active) {
                            GameTab.Voice -> if (voice != null && localSide != null) {
                                VoicePanel(voice, profile, config.player(topPlayer), opponentAvatar, invitation)
                            }
                            GameTab.Moves -> ReviewMoves(state, cursor) { cursor = it }
                            GameTab.Stats -> GameStats(state, clock())
                            GameTab.Menu -> Column(Modifier.verticalScroll(rememberScrollState())) {
                                if (options) {
                                    BoardToggle(R.string.settings_legal, legal) { legal = it }
                                    BoardToggle(R.string.settings_coordinates, coords) { coords = it }
                                    BoardToggle(R.string.settings_highlight, highlight) { highlight = it }
                                } else {
                                    fun request(action: Decision) {
                                        tab = null
                                        if (multiplayer) peerDecision(action) else {
                                            initial = action
                                            onPause()
                                        }
                                    }
                                    if (!state.isFinished) {
                                        if (pauseEnabled) MenuItem(R.string.game_pause, "Ⅱ") {
                                            tab = null
                                            initial = null
                                            if (multiplayer) requestPause() else onPause()
                                        }
                                        MenuItem(R.string.game_offer_draw, "½", !multiplayer || position.turn == localSide) {
                                            request(Decision.AGREED_DRAW)
                                        }
                                        MenuItem(R.string.game_resign, "⚑") { request(Decision.RESIGNATION) }
                                        if (newGameEnabled) MenuItem(R.string.bar_restart, "↻") {
                                            tab = null
                                            if (multiplayer) onNewGame() else restart = true
                                        }
                                    } else MenuItem(R.string.game_rematch, "↻") { tab = null; onRematch() }
                                    MenuItem(R.string.bar_settings, "⚙") { options = true }
                                    MenuItem(R.string.match_info, "ⓘ") { tab = null; info = true }
                                    if (multiplayer || state.isFinished) MenuItem(R.string.game_leave, "⇥") {
                                        tab = null
                                        if (state.isFinished) onBack() else onPause()
                                    }
                                }
                            }
                            GameTab.Undo -> Unit
                        }
                    }
                }
            }
        }
        if (voice != null && tab == null && placement == 0) {
            CompactVoice(voice) { tab = GameTab.Voice }
        }
        GameBar(
            tab, locked || awaitingPeer, undoEnabled && state.ply > 0 && !state.isFinished, voice != null,
            notifyVoice = invitation?.unread == true,
        ) {
            if (it == GameTab.Undo) {
                tab = null
                onUndo()
            } else tab = if (tab == it) null else it
        }
    }
    if (exiting) {
        BackHandler { }
        return
    }
    if (!multiplayer) PauseDialogs(state, paused, onPause, onBack, config, decide, saveExit, initial)

    val choices = targets.filter { it.to == pending }
    var resultClosed by rememberSaveable(state.isFinished) { mutableStateOf(false) }
    if (state.isFinished && !locked && !resultClosed && !awaitingPeer) {
        val close = { resultClosed = true }
        val title = when (state.winner) {
            PlayerColor.WHITE -> R.string.white_win
            PlayerColor.BLACK -> R.string.black_win
            null -> R.string.draw_match
        }
        if (multiplayer) GameDialog(
            stringResource(title), gameStatus(state), if (state.winner == null) "½" else "♛",
            R.string.game_rematch, { close(); onRematch() }, close, R.string.review_match, stacked = true,
        ) {
            TextButton(onBack) { Text(stringResource(R.string.game_close)) }
        } else GameDialog(
            stringResource(title), gameStatus(state), if (state.winner == null) "½" else "♛",
            R.string.game_rematch, onRematch, close, R.string.review_match, stacked = true,
        ) {
            TextButton(onNewGame) { Text(stringResource(R.string.new_match)) }
        }
    } else if (choices.isNotEmpty() && !paused && !locked && !awaitingPeer) {
        val promotion = choices.first().promotion != null
        val cancel = { pending = null }
        var index by rememberSaveable(pending) { mutableIntStateOf(0) }
        GameDialog(
            stringResource(if (promotion) R.string.game_promote else R.string.game_confirm_title),
            stringResource(R.string.game_confirm, choices[index].uci), if (promotion) "♛" else "?",
            R.string.game_move, { pending = null; onMove(choices[index].uci) }, cancel, R.string.game_back,
        ) {
            if (promotion) {
                choices.forEachIndexed { i, move ->
                    val piece = requireNotNull(move.promotion)
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 6.dp)
                            .background(if (i == index) ChessSurfaceVariant else ChessSurface, ChessUi.shape)
                            .border(1.dp, if (i == index) ChessPrimary else ChessOutline, ChessUi.shape)
                            .clickable { index = i }.padding(horizontal = 12.dp).heightIn(min = 52.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(34.dp)) {
                            PieceArt(if (position.turn == PlayerColor.WHITE) piece.uppercaseChar() else piece.lowercaseChar())
                        }
                        Text(stringResource(pieceLabel(piece)), Modifier.weight(1f).padding(start = 12.dp),
                            color = ChessOnBackground)
                        RadioButton(selected = i == index, onClick = null)
                    }
                }
            }
        }
    }
    if (drawerOpen) {
        val dismiss = { drawerOpen = false }
        Popup(onDismissRequest = dismiss, properties = PopupProperties(focusable = true)) {
            ChessSideDrawer(onDismiss = dismiss)
        }
    }
}

@Composable
internal fun gameStatus(state: GameState): String {
    val position = state.position
    val white = position.turn == PlayerColor.WHITE
    when (state.decision) {
        Decision.RESIGNATION -> return stringResource(if (white) R.string.game_resigned_white else R.string.game_resigned_black)
        Decision.AGREED_DRAW -> return stringResource(R.string.game_agreed_draw)
        null -> Unit
    }
    if (state.timedOut != null) return stringResource(when (state.winner) {
        PlayerColor.WHITE -> R.string.game_time_white
        PlayerColor.BLACK -> R.string.game_time_black
        null -> R.string.game_time_draw
    })
    return when (state.ending) {
        Ending.CHECKMATE -> stringResource(if (white) R.string.game_mate_black else R.string.game_mate_white)
        Ending.STALEMATE -> stringResource(R.string.game_stalemate)
        Ending.INSUFFICIENT_MATERIAL -> stringResource(R.string.game_material)
        Ending.REPETITION -> stringResource(R.string.game_repeat)
        Ending.FIFTY_MOVES -> stringResource(R.string.game_fifty)
        Ending.SEVENTY_FIVE_MOVES -> stringResource(R.string.game_seventy)
        null -> {
            val turn = stringResource(if (white) R.string.pass_white else R.string.pass_black)
            if (position.inCheck) stringResource(R.string.game_turn, turn, stringResource(R.string.game_check)) else turn
        }
    }
}

internal fun squareAt(row: Int, column: Int, flipped: Boolean): String {
    val file = if (flipped) 'h' - column else 'a' + column
    val rank = if (flipped) 1 + row else 8 - row
    return "$file$rank"
}

private fun pieceLabel(symbol: Char) = when (symbol.lowercaseChar()) {
    'p' -> R.string.game_pawn
    'n' -> R.string.game_knight
    'b' -> R.string.game_bishop
    'r' -> R.string.game_rook
    'q' -> R.string.game_queen
    else -> R.string.game_king
}

@Composable
private fun TurnContent(transition: TurnTransition?, state: GameState, content: @Composable (GameState) -> Unit) {
    Box(contentAlignment = Alignment.Center) {
        if (transition != null) {
            Box(Modifier.graphicsLayer { alpha = 1f - transition.swap }) { content(transition.before) }
        }
        Box(Modifier.graphicsLayer { alpha = transition?.swap ?: 1f }) { content(state) }
    }
}

@Composable
private fun PlayableBoard(
    transition: TurnTransition?,
    state: GameState,
    selected: String?,
    targets: Set<String>,
    flipped: Boolean,
    showCoordinates: Boolean,
    showLast: Boolean,
    onSquare: (String) -> Unit,
    modifier: Modifier,
) {
    val moving = transition?.takeIf { it.moving }
    val position = moving?.before?.position ?: state.position
    val last = if (moving == null) state.moves.lastOrNull() else null
    val king = if (position.turn == PlayerColor.WHITE) 'K' else 'k'
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        WoodenBoard(modifier, flipped, showCoordinates) {
            repeat(8) { row ->
                val movingRow = moving?.last?.from?.get(1) == squareAt(row, 0, flipped)[1]
                Row(Modifier.weight(1f).zIndex(if (movingRow) 1f else 0f)) {
                    repeat(8) { column ->
                        val square = squareAt(row, column, flipped)
                        val piece = position.pieces[square]
                        val light = (row + column) % 2 == 0
                        val description = if (piece == null) square else {
                            val color = stringResource(if (piece.isUpperCase()) R.string.side_white else R.string.side_black)
                            "$square $color " + stringResource(pieceLabel(piece))
                        }
                        val highlighted = showLast && (square == last?.from || square == last?.to)
                        val color = when {
                            position.inCheck && piece == king -> Color(0xFFDC6140)
                            selected == square -> ChessPrimary
                            highlighted -> if (light) Color(0xFFFFDC76) else Color(0xFFC78924)
                            else -> Color.Transparent
                        }
                        val destination = moving?.destinations?.get(square)
                        Box(Modifier.weight(1f).fillMaxHeight().background(color)
                            .zIndex(if (destination != null) 1f else 0f)
                            .clickable(enabled = !state.isFinished) { onSquare(square) }
                            .semantics {
                                contentDescription = description
                                this.selected = selected == square
                            }, contentAlignment = Alignment.Center) {
                            if (piece != null) {
                                if (moving == null || destination == null) PieceArt(piece)
                                else Box(Modifier.fillMaxSize().graphicsLayer {
                                    val direction = if (flipped) -1 else 1
                                    translationX = (destination[0] - square[0]) * size.width * moving.move * direction
                                    translationY = (square[1] - destination[1]) * size.height * moving.move * direction
                                }, contentAlignment = Alignment.Center) { PieceArt(piece) }
                            }
                            if (square in targets) {
                                Canvas(Modifier.fillMaxSize()) {
                                    val radius = size.minDimension
                                    if (piece == null) drawCircle(
                                        if (light || highlighted) Color(0x99341907) else Color(0xC0FFD18B),
                                        radius * .14f
                                    )
                                    else drawCircle(ChessPrimary, radius * .45f,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(radius * .08f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
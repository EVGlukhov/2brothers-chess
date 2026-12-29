package com.evglukhov.twobrotherschess.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalContext
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothVoiceTransport
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.evglukhov.twobrotherschess.data.bluetooth.PeerAction
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.data.bluetooth.GameTick
import com.evglukhov.twobrotherschess.data.bluetooth.GamePhase
import com.evglukhov.twobrotherschess.data.bluetooth.Side
import com.evglukhov.twobrotherschess.ui.kit.*
import com.evglukhov.twobrotherschess.ui.screens.board.BoardModel
import com.evglukhov.twobrotherschess.ui.screens.board.GameBoardScreen
import com.evglukhov.twobrotherschess.ui.screens.board.rememberGameExit
import com.evglukhov.twobrotherschess.ui.screens.board.GameDialog
import com.evglukhov.twobrotherschess.ui.screens.settings.LocalPlayerSettings
import com.evglukhov.twobrotherschess.ui.screens.settings.Preference
import com.evglukhov.twobrotherschess.chess.PlayerColor
import androidx.compose.material3.CircularProgressIndicator
import com.evglukhov.twobrotherschess.ui.theme.*

@Composable
internal fun ConnectedGameScreen(
    tick: GameTick,
    side: Side,
    boardModel: BoardModel?,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val phase = tick.phase
    BackHandler(onBack = onExit)
    if (phase == GamePhase.Playing) {
        val match = tick.match ?: return
        val prefs = LocalPlayerSettings.current?.prefs ?: return
        val snapshot by match.board.collectAsState()
        val board = snapshot
        if (board == null) {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ChessPrimary)
            }
            return
        }
        val clock = produceState(match.reading(), match, board.state, board.disconnected) {
            do {
                value = match.reading()
                if (value == null || board.state.isFinished || board.disconnected) break
                kotlinx.coroutines.delay(100)
            } while (true)
        }
        val audio = LocalAudio.current
        val offline = board.disconnected || board.closed
        LaunchedEffect(match, offline) {
            audio.play(if (offline) Cue.Disconnected else Cue.Connected)
        }
        val black = match.side == PlayerColor.BLACK
        var menu by remember(match, board.state.isFinished, board.disconnected, board.offer) { mutableStateOf(false) }
        var confirm by remember(match, board.state.isFinished, board.disconnected, board.offer) { mutableStateOf<PeerAction?>(null) }
        val exit = rememberGameExit(match)
        val leave = {
            exit.request {
                if (!offline && !board.pending) {
                    match.act(PeerAction.LEAVE)
                    withTimeoutOrNull(1500L) {
                        match.board.first { it == null || it.closed || it.disconnected }
                    }
                }
                onExit()
            }
        }
        BackHandler(onBack = leave)
        val context = LocalContext.current
        val transport = remember(match) { BluetoothVoiceTransport(context, match) }
        val voice = com.evglukhov.twobrotherschess.ui.screens.board.rememberVoice(
            transport, !board.disconnected && !board.closed && !exit.exiting && !board.state.isFinished
        )
        val blocked = board.disconnected || board.closed || board.offer != null || board.paused || board.pending
        key(board.round) {
            GameBoardScreen(
                exiting = exit.exiting,
                state = board.state, config = board.config, profile = prefs, clock = { clock.value },
                opponentAvatar = board.opponentAvatar, voice = voice,
                paused = false, onPause = { confirm = PeerAction.LEAVE; menu = true }, rotate = false,
                showMoves = prefs[Preference.Legal] == 1,
                showCoordinates = prefs[Preference.Coordinates] == 1,
                showLast = prefs[Preference.Highlight] == 1,
                confirmMoves = prefs[Preference.Confirm] == 1,
                requestPause = { match.act(PeerAction.PAUSE) },
                increment = board.increment,
                onNewGame = { match.act(PeerAction.RESTART) },
                onMove = match::move, onUndo = { match.act(PeerAction.UNDO) }, boardModel = boardModel, onBack = leave, onRematch = { match.act(PeerAction.REMATCH) },
                modifier = modifier,
                boardAngle = prefs[Preference.BoardAngle], blackAtBottom = black, swapped = black,
                preview = board.preview, previous = board.previous, onTransitionEnd = match::animated,
                peerDecision = {
                    if (it == com.evglukhov.twobrotherschess.game.Decision.AGREED_DRAW) match.act(PeerAction.DRAW)
                    else { confirm = PeerAction.RESIGN; menu = true }
                },
                localSide = match.side, awaitingPeer = blocked,
            )
        }
        if (exit.exiting) return
        when {
            board.closed -> GameDialog(stringResource(R.string.peer_left), stringResource(R.string.peer_ended), "i",
                R.string.game_close, leave, leave)
            board.disconnected -> GameDialog(
                stringResource(R.string.peer_lost),
                stringResource(if (board.reconnecting) R.string.peer_retry else R.string.peer_ended), "!",
                R.string.game_close, leave, leave,
            )
            board.offer != null -> {
                val mine = board.offer == match.side
                val (label, prompt) = when (board.request) {
                    PeerAction.PAUSE -> R.string.game_pause to R.string.peer_pause
                    PeerAction.RESUME -> R.string.game_resume to R.string.peer_resume
                    PeerAction.UNDO -> R.string.game_undo to R.string.peer_undo
                    PeerAction.RESTART -> R.string.restart_title to R.string.peer_restart
                    PeerAction.REMATCH -> R.string.game_rematch to R.string.peer_swap
                    else -> R.string.game_draw_offer to R.string.peer_draw
                }
                if (mine) {
                    val cancel = { match.act(PeerAction.CANCEL) }
                    GameDialog(stringResource(label), stringResource(R.string.peer_wait), "…",
                        R.string.game_back, cancel, cancel)
                } else {
                    val decline = { match.act(PeerAction.DECLINE) }
                    GameDialog(stringResource(label), stringResource(prompt), "?",
                        R.string.game_draw_accept, { match.act(PeerAction.ACCEPT) },
                        decline, R.string.game_draw_decline)
                }
            }
            board.paused && !menu -> GameDialog(
                stringResource(R.string.game_paused), stringResource(R.string.peer_paused), "Ⅱ",
                R.string.game_resume, { match.act(PeerAction.RESUME) }, {},
                R.string.game_leave, { confirm = PeerAction.LEAVE; menu = true },
            )
            menu -> {
                val cancel = { menu = false }
                if (confirm == PeerAction.RESIGN) {
                    GameDialog(stringResource(R.string.game_resign_title),
                        stringResource(R.string.game_resign_note, board.config.player(match.side)), "?",
                        R.string.game_resign, { menu = false; match.act(PeerAction.RESIGN) },
                        cancel, R.string.game_back)
                } else {
                    GameDialog(stringResource(R.string.leave_title), stringResource(R.string.game_leave_note), "?",
                        R.string.leave_now, leave, cancel, R.string.game_back)
                }
            }
        }
        return
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val compact = maxHeight < 580.dp || maxWidth < 350.dp
        val titleSize = when {
            maxWidth < 350.dp -> 28.sp
            maxWidth < 396.dp -> 32.sp
            else -> 36.sp
        }
        val started = phase == GamePhase.Start
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = ChessUi.inset, vertical = ChessUi.topInset),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val shape = RoundedCornerShape(16.dp)
            Row(
                Modifier.widthIn(max = 440.dp).fillMaxWidth()
                    .background(Color(0xB33A1E0F), shape)
                    .border(1.dp, ChessAccent, shape)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.size(9.dp).background(ChessStatusActive, CircleShape))
                Text(
                    stringResource(R.string.players_connected), Modifier.weight(1f),
                    color = ChessOnBackground, style = MaterialTheme.typography.titleMedium,
                )
                LobbySymbol(LobbyIcon.Check, ChessOnBackground, Modifier.size(22.dp))
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.widthIn(max = 440.dp).fillMaxWidth()) { ChessBackButton(onExit) }
            Spacer(Modifier.height(if (compact) 0.dp else 12.dp))
            ConnectionBadge(started, compact)
            Text(
                stringResource(
                    when (phase) {
                        GamePhase.Connected -> R.string.players_connected
                        GamePhase.Start -> R.string.game_start
                        else -> R.string.game_starting
                    }
                ),
                color = ChessOnBackground,
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.ExtraBold,
                fontSize = titleSize,
                lineHeight = if (compact) 36.sp else 44.sp,
                textAlign = TextAlign.Center,
            )
            if (!started) {
                Spacer(Modifier.height(if (compact) 4.dp else 10.dp))
                Text(
                    stringResource(if (phase == GamePhase.Connected) R.string.starting_soon else R.string.get_ready),
                    color = ChessOnBackground,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(if (compact) 12.dp else 30.dp))
                phase.seconds?.let { CountdownRing(tick, it, compact) }
            }
            Text(
                stringResource(R.string.assigned_side, stringResource(side.label)),
                Modifier.padding(top = if (compact) 12.dp else 22.dp),
                color = ChessMutedText,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Composable
private fun ConnectionBadge(started: Boolean, compact: Boolean) {
    Box(Modifier.size(if (compact) 96.dp else 148.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2
            drawCircle(Brush.radialGradient(listOf(Color(0x664A2405), Color.Transparent)))
            drawCircle(ChessAccent.copy(alpha = 0.1f), radius * 0.98f, style = Stroke(3.dp.toPx()))
            drawCircle(ChessAccent.copy(alpha = 0.22f), radius * 0.78f, style = Stroke(3.dp.toPx()))
            drawCircle(ChessAccent, radius * 0.57f, style = Stroke(3.dp.toPx()))
        }
        val icon = Modifier.size(if (compact) 34.dp else 54.dp)
        if (started) LobbySymbol(LobbyIcon.Check, ChessPrimary, icon)
        else ChessBluetoothIcon(icon, ChessPrimary)
    }
}

@Composable
private fun CountdownRing(tick: GameTick, seconds: Int, compact: Boolean) {
    val progress = remember(tick) { mutableFloatStateOf(tick.progress()) }
    LaunchedEffect(tick) {
        while (progress.floatValue < 1f) {
            withFrameNanos { progress.floatValue = tick.progress() }
        }
    }
    Box(
        Modifier.size(if (compact) 96.dp else 128.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val width = 8.dp.toPx()
            val radius = (size.minDimension - width) / 2
            val stroke = Stroke(width, cap = StrokeCap.Round)
            drawCircle(Color(0xFF874504), radius, style = stroke)
            val sweep = 360f * progress.floatValue
            val arcSize = size.copy(width = radius * 2, height = radius * 2)
            val inset = Offset(width / 2, width / 2)
            drawArc(ChessPrimary, -90f, sweep, false, inset, arcSize, style = stroke)
            rotate(sweep) {
                val tip = Offset(center.x, width / 2)
                val halo = 24.dp.toPx()
                drawCircle(
                    Brush.radialGradient(listOf(Color(0xCCFFAF13), Color.Transparent), tip, halo),
                    halo, tip,
                )
                drawCircle(Color(0xFFFFF1AC), width / 2, tip)
            }
        }
        Text(
            seconds.toString(),
            color = ChessOnBackground,
            style = MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.ExtraBold,
            fontSize = if (compact) 44.sp else 56.sp,
            lineHeight = if (compact) 52.sp else 64.sp,
        )
    }
}

package com.evglukhov.twobrotherschess.ui.screens

import androidx.activity.compose.BackHandler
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
import com.evglukhov.twobrotherschess.ui.screens.board.ChessBoardScreen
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
        ChessBoardScreen(onBackClick = onExit, modifier = modifier, boardModel = boardModel)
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

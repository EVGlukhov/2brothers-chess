package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.chess.*
import com.evglukhov.twobrotherschess.game.*
import com.evglukhov.twobrotherschess.ui.theme.*
import kotlinx.coroutines.*

internal enum class GameTab(val label: Int) {
    Undo(R.string.bar_undo), Moves(R.string.game_move_history), Voice(R.string.voice_tab), Stats(R.string.nav_stats), Menu(R.string.bar_menu)
}

private val panelShape = RoundedCornerShape(18.dp)
private val panelFill = Brush.verticalGradient(listOf(Color(0xFF361705), Color(0xFF140802)))

@Composable
internal fun TabIcon(tab: GameTab, tint: Color, muted: Boolean = false) {
    Canvas(Modifier.size(22.dp)) {
        val u = size.width / 24
        val stroke = Stroke(2*u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun line(x: Int, y: Int, a: Int, b: Int) =
            drawLine(tint, Offset(x*u, y*u), Offset(a*u, b*u), 2*u, StrokeCap.Round)
        when (tab) {
            GameTab.Voice -> {
                fun microphone() {
                    drawRoundRect(tint, Offset(8*u, 2*u), Size(8*u, 13*u), CornerRadius(4*u), style = stroke)
                    drawArc(tint, 0f, 180f, false, Offset(5*u, 5*u), Size(14*u, 14*u), style = stroke)
                    line(12,19,12,22)
                    line(9,22,15,22)
                }
                if (muted) {
                    val gap = Path().apply {
                        moveTo(0f, 4*u)
                        lineTo(4*u, 0f)
                        lineTo(size.width, size.height - 4*u)
                        lineTo(size.width - 4*u, size.height)
                        close()
                    }
                    clipPath(gap, ClipOp.Difference) { microphone() }
                    line(3, 3, 21, 21)
                } else microphone()
            }
            GameTab.Undo -> {
                line(3, 7, 8, 2)
                line(3, 7, 8, 12)
                line(3, 7, 14, 7)
                drawArc(tint, -90f, 180f, false, Offset(8*u,7*u), Size(12*u,12*u), style = stroke)
                line(14,19,7,19)
            }
            GameTab.Moves -> for (i in 0..2) {
                val y = 5 + i*7
                drawCircle(tint, 1.6f*u, Offset(3*u,y*u))
                line(8,y,21,y)
            }
            GameTab.Stats -> listOf(9,18,13).forEachIndexed { i, h ->
                drawRoundRect(tint,Offset((2+7*i)*u,(21-h)*u),Size(4*u,h*u),CornerRadius(u),style=stroke)
            }
            GameTab.Menu -> for (y in listOf(5,12,19)) line(3,y,21,y)
        }
    }
}

@Composable
internal fun GameBar(
    active: GameTab?,
    locked: Boolean,
    undoEnabled: Boolean,
    showVoice: Boolean,
    notifyVoice: Boolean = false,
    select: (GameTab) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp).clip(panelShape).background(panelFill)
        .border(1.dp, ChessOutline, panelShape).padding(5.dp)) {
        GameTab.entries.forEach { tab ->
            if (tab == GameTab.Voice && !showVoice) return@forEach
            val enabled = !locked && (tab != GameTab.Undo || undoEnabled)
            val chosen = tab == active
            val invited = tab == GameTab.Voice && notifyVoice && !chosen
            val tint = when {
                invited -> ChessPrimary
                !enabled -> ChessMutedText.copy(alpha = .45f)
                chosen -> ChessOnPrimary
                else -> ChessOnBackground
            }
            Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                .background(if (chosen) ChessPrimary else Color.Transparent)
                .voicePulse(invited)
                .semantics { selected = chosen }.clickable(enabled, role = Role.Button) { select(tab) }
                .heightIn(min = 54.dp).padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                TabIcon(tab, tint)
                Text(stringResource(tab.label), color = tint, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
internal fun GamePanel(tab: GameTab, close: () -> Unit, body: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp).clip(panelShape).background(panelFill)
        .border(1.dp, Brush.verticalGradient(listOf(ChessPrimary, ChessOutline)), panelShape)
        .clickable(interactionSource = null, indication = null) {}.padding(horizontal = 14.dp).padding(bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TabIcon(tab, ChessPrimary)
            Text(stringResource(when (tab) { GameTab.Menu -> R.string.peer_menu; GameTab.Voice -> R.string.voice_title; else -> tab.label }),
                Modifier.weight(1f).padding(start = 12.dp), color = ChessOnBackground,
                style = MaterialTheme.typography.titleMedium)
            val label = stringResource(R.string.game_close)
            IconButton(close) { Text("×", Modifier.clearAndSetSemantics { contentDescription = label },
                color = ChessOnBackground, fontSize = 25.sp) }
        }
        body()
    }
}

@Composable
internal fun ReviewMoves(state: GameState, ply: Int, seek: (Int) -> Unit) {
    if (state.ply == 0) {
        Text(stringResource(R.string.bar_empty), color = ChessMutedText)
        return
    }
    val notation by produceState<List<String>>(emptyList(), state.moves) {
        value = withContext(Dispatchers.Default) {
            val engine = ChesslibEngine()
            for (move in state.moves) {
                ensureActive()
                if (!engine.play(move.uci)) return@withContext emptyList()
            }
            engine.notation()
        }
    }
    val list = rememberLazyListState()
    LaunchedEffect(ply) { list.scrollToItem(((ply - 1) / 2 - 2).coerceAtLeast(0)) }
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 164.dp).border(1.dp, ChessOutline, panelShape),
        state = list, contentPadding = PaddingValues(6.dp)) {
        items((state.ply + 1) / 2) { row ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${row+1}.", Modifier.width(46.dp).padding(start = 8.dp), color = ChessMutedText)
                repeat(2) { col ->
                    val index = row * 2 + col
                    val move = state.moves.getOrNull(index)
                    if (move != null) Text(notation.getOrNull(index) ?: move.uci,
                        Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                            .background(if (index + 1 == ply) ChessPrimary.copy(alpha = .26f) else Color.Transparent)
                            .clickable { seek(index + 1) }.padding(10.dp),
                        color = if (index + 1 == ply) ChessPrimary else ChessOnBackground)
                    else Spacer(Modifier.weight(1f))
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        for (delta in listOf(-1, 1)) {
            val label = stringResource(if (delta < 0) R.string.bar_prev else R.string.bar_next)
            TextButton({ seek(ply + delta) }, enabled = ply + delta in 0..state.ply) {
                Text(if (delta < 0) "←" else "→", Modifier.clearAndSetSemantics { contentDescription = label }, fontSize = 22.sp)
            }
            if (delta < 0) Text("$ply / ${state.ply}", color = ChessMutedText)
        }
    }
}

@Composable
internal fun GameStats(state: GameState, clock: ClockReading?) {
    fun time(ms: Long): String {
        val seconds = (ms + 999) / 1000
        return "${seconds / 60}:" + (seconds % 60).toString().padStart(2, '0')
    }
    @Composable fun stat(label: Int, value: String) {
        Row(Modifier.fillMaxWidth().padding(10.dp)) {
            Text(stringResource(label), Modifier.weight(1f), color = ChessOnBackground)
            Text(value, color = ChessPrimary)
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).border(1.dp, ChessOutline, panelShape)) {
        val lead = state.materialBalance
        stat(R.string.bar_material, if (lead > 0) "+$lead" else lead.toString())
        Row(Modifier.padding(10.dp)) {
            Text(stringResource(R.string.bar_captures), Modifier.weight(1f), color = ChessOnBackground)
            Column(Modifier.weight(1.3f)) {
                for (white in listOf(true,false)) {
                    val pieces = state.capturesByPly.filterNotNull().filter { it.isUpperCase() == white }
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        if (pieces.isEmpty()) Text("—", color = ChessMutedText)
                        pieces.forEach { piece -> Box(Modifier.size(22.dp)) { PieceArt(piece) } }
                    }
                }
            }
        }
        stat(R.string.game_move_history, ((state.ply + 1) / 2).toString())
        stat(R.string.bar_time, if (clock == null) "∞" else time(clock.whiteMs) + " / " + time(clock.blackMs))
    }
}

@Composable
internal fun MenuItem(label: Int, symbol: String, enabled: Boolean = true, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(12.dp))
        .border(1.dp, ChessOutline, RoundedCornerShape(12.dp))
        .clickable(enabled = enabled, onClick = click).heightIn(min = 48.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(symbol, Modifier.width(36.dp), color = if (enabled) ChessPrimary else ChessMutedText, fontSize = 21.sp)
        Text(stringResource(label), color = if (enabled) ChessOnBackground else ChessMutedText)
    }
}

@Composable
internal fun BoardToggle(label: Int, value: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { change(!value) }.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f), color = ChessOnBackground)
        Switch(checked = value, onCheckedChange = change)
    }
}

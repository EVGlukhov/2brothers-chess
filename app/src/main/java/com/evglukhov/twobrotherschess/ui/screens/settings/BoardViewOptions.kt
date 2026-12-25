package com.evglukhov.twobrotherschess.ui.screens.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.kit.ChessUi
import com.evglukhov.twobrotherschess.ui.screens.board.PieceArt
import com.evglukhov.twobrotherschess.ui.theme.*

@Composable
internal fun BoardViewOptions(prefs: AppPreferences, set: (Preference, Int) -> Unit) {
    val mode = prefs[Preference.Dimensions]
    val angle = prefs[Preference.BoardAngle]
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(2) { index ->
            val selected = mode == index
            Column(Modifier.weight(1f).fillMaxHeight().choice(selected) { set(Preference.Dimensions, index) }
                .padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Miniature(if (index == 0) null else angle, true)
                RadioButton(selected, onClick = null, colors = RadioButtonDefaults.colors(unselectedColor = ChessMutedText))
                Text(stringResource(if (index == 0) R.string.board_flat else R.string.board_depth),
                    color = ChessOnBackground, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                Text(stringResource(if (index == 0) R.string.board_flat_note else R.string.board_depth_note),
                    color = ChessMutedText, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
        }
    }
    if (mode == 1) {
        Spacer(Modifier.height(14.dp))
        Column(Modifier.fillMaxWidth().border(1.dp, ChessOutline, ChessUi.shape).padding(10.dp)) {
            Text(stringResource(R.string.board_angle), color = ChessOnBackground, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(R.string.board_high, R.string.board_normal, R.string.board_low).forEachIndexed { i, label ->
                    val name = stringResource(label)
                    Box(Modifier.weight(1f).height(58.dp).semantics { contentDescription = name }
                        .choice(angle == i) { set(Preference.BoardAngle, i) }, contentAlignment = Alignment.Center) {
                        Miniature(i, false)
                    }
                }
            }
        }
    }
}

@Composable
private fun Miniature(angle: Int?, pieces: Boolean) {
    Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxSize(if (angle == null) .96f else .81f).graphicsLayer {
            rotationX = when (angle) { 0 -> 24f; 1 -> 45f; 2 -> 60f; else -> 0f }
            cameraDistance = size.width * 2.8f
            shadowElevation = if (angle == null) 0f else 6.dp.toPx()
        }.background(ChessOutline).padding(if (pieces) 4.dp else 2.dp)) {
            repeat(8) { row ->
                Row(Modifier.weight(1f)) {
                    repeat(8) { file ->
                        val color = if ((row + file) % 2 == 0) Color(0xFFF6D6A0) else Color(0xFF995726)
                        Box(Modifier.weight(1f).fillMaxHeight().background(color), contentAlignment = Alignment.Center) {
                            if (pieces && row !in 2..5) {
                                val type = if (row == 1 || row == 6) 'p' else "rnbqkbnr"[file]
                                PieceArt(if (row > 4) type.uppercaseChar() else type)
                            }
                        }
                    }
                }
            }
        }
    }
}

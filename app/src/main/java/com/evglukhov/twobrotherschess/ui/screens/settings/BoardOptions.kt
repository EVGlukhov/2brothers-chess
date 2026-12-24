package com.evglukhov.twobrotherschess.ui.screens.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.theme.*

private val palettes = listOf(
    Color(0xFFFAD798) to Color(0xFF77401F),
    Color(0xFFFFE6B9) to Color(0xFFBF8552),
    Color(0xFFE2DAD0) to Color(0xFF786E69),
    Color(0xFF967862) to Color(0xFF38271E),
    Color(0xFFFFDB99) to Color(0xFFAE672D),
    Color(0xFFDEE9BA) to Color(0xFF46864F),
)

@Composable
internal fun BoardOptions(prefs: AppPreferences, set: (Preference, Int) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Segments(arrayOf(stringResource(R.string.settings_boards), stringResource(R.string.settings_pieces)), tab) { tab = it }
    Spacer(Modifier.height(12.dp))
    val boards = tab == 0
    val key = if (boards) Preference.BoardStyle else Preference.PieceSet
    val names = stringArrayResource(if (boards) R.array.settings_styles else R.array.settings_sets)
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        names.indices.chunked(3).forEach { group ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                group.forEach { index ->
                    Column(Modifier.weight(1f).choice(index == prefs[key]) { set(key, index) }
                        .padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (boards) {
                            BoardSample(index, prefs[Preference.Dimensions] == 1)
                        } else {
                            Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                                Text(if (index == 1) "♘" else "♞",
                                    Modifier.graphicsLayer {
                                        scaleX = if (index == 2) -.82f else 1f
                                        rotationZ = if (index == 2) -8f else 0f
                                    },
                                    fontSize = 42.sp, lineHeight = 48.sp,
                                    color = if (prefs[Preference.PieceColor] == 0) ChessOnBackground else Color(0xFFDF9749))
                            }
                        }
                        Text(names[index], Modifier.padding(top = 5.dp), color = ChessOnBackground,
                            style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    val option = if (boards) Preference.Dimensions else Preference.PieceColor
    Segments(stringArrayResource(if (boards) R.array.settings_dimensions else R.array.settings_materials),
        prefs[option]) { set(option, it) }
}

@Composable
private fun Segments(labels: Array<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { index, name ->
            Box(Modifier.weight(1f).heightIn(min = 48.dp).choice(index == selected) { onSelect(index) }
                .padding(6.dp), contentAlignment = Alignment.Center) {
                Text(name, color = if (selected == index) ChessPrimary else ChessOnBackground,
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
internal fun OrientationOptions(prefs: AppPreferences, set: (Preference, Int) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        stringArrayResource(R.array.settings_views).forEachIndexed { index, label ->
            Column(Modifier.weight(1f).choice(index == prefs[Preference.Orientation]) {
                set(Preference.Orientation, index)
            }.padding(9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                BoardSample(prefs[Preference.BoardStyle], false, index)
                Text(label, Modifier.padding(top = 8.dp), color = ChessOnBackground,
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun BoardSample(style: Int, perspective: Boolean, orientation: Int? = null) {
    val (light, dark) = palettes[style]
    Box(Modifier.fillMaxWidth().aspectRatio(1f).graphicsLayer {
        if (perspective) {
            rotationX = 44f
            cameraDistance = 180f * density
        }
    }.clip(RoundedCornerShape(8.dp))) {
        Canvas(Modifier.matchParentSize()) {
            val cell = size.width / 8
            drawRect(light)
            for (file in 0..7) for (rank in 0..7) {
                if ((file + rank) % 2 == 1) drawRect(dark, Offset(file * cell, rank * cell), Size(cell, cell))
            }
        }
        if (orientation != null) {
            for (bottom in listOf(false, true)) {
                val white = bottom == (orientation == 0)
                Row(Modifier.fillMaxWidth().align(if (bottom) Alignment.BottomCenter else Alignment.TopCenter)) {
                    val pieces = "♜♞♝♛♚♝♞♜"
                    for (piece in if (orientation == 0) pieces else pieces.reversed()) {
                        Text(piece.toString(), Modifier.weight(1f), color = if (white) Color.White else Color.Black,
                            fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
package com.evglukhov.twobrotherschess.ui.kit

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.evglukhov.twobrotherschess.data.bluetooth.Side
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.theme.*

@Composable
internal fun SideDialog(
    side: Side,
    onSelect: (Side) -> Unit,
    onDismiss: () -> Unit,
    confirmLabel: Int = R.string.create_game,
    extra: @Composable () -> Unit = {},
) {
    val compact = ChessUi.compact
    var pending by rememberSaveable(side) { mutableStateOf(side) }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        HideDialogNavigationBars()
        Column(
            Modifier.padding(12.dp).widthIn(max = 400.dp).fillMaxWidth()
                .clip(ChessUi.shape).background(ChessSurface)
                .border(1.dp, ChessAccent, ChessUi.shape)
                .verticalScroll(rememberScrollState()).padding(bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Row(Modifier.padding(horizontal = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    HorizontalDivider(Modifier.weight(1f), color = ChessOutline)
                    Text(stringResource(R.string.match_setup), Modifier.padding(horizontal = 10.dp),
                        color = ChessPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    HorizontalDivider(Modifier.weight(1f), color = ChessOutline)
                }
                val close = stringResource(R.string.side_close)
                IconButton(onDismiss, Modifier.align(Alignment.CenterEnd).padding(end = 4.dp)
                    .semantics { contentDescription = close }) {
                    Canvas(Modifier.size(14.dp)) {
                        drawLine(Color.White, Offset.Zero, Offset(size.width, size.height), 3.dp.toPx(), StrokeCap.Round)
                        drawLine(Color.White, Offset(size.width, 0f), Offset(0f, size.height), 3.dp.toPx(), StrokeCap.Round)
                    }
                }
            }
            Text(stringResource(R.string.choose_side), color = ChessOnBackground,
                fontSize = if (compact) 22.sp else 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Text(stringResource(R.string.side_prompt), Modifier.padding(top = 6.dp),
                color = ChessDisabledText, fontSize = 15.sp, textAlign = TextAlign.Center)
            Column(Modifier.padding(horizontal = 20.dp).padding(top = if (compact) 14.dp else 22.dp).selectableGroup()) {
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    for (option in listOf(Side.White, Side.Black)) {
                        val selected = pending == option
                        Box(Modifier.weight(1f).fillMaxHeight().sideOption(selected) { pending = option }) {
                            Column(Modifier.fillMaxWidth().padding(vertical = if (compact) 10.dp else 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                King(option == Side.White)
                                Text(stringResource(option.label), Modifier.padding(top = 10.dp),
                                    color = ChessOnBackground, fontSize = if (compact) 17.sp else 19.sp, fontWeight = FontWeight.Bold)
                            }
                            if (selected) {
                                LobbySymbol(LobbyIcon.Check, ChessOnPrimary,
                                    Modifier.align(Alignment.TopEnd).padding(10.dp).size(20.dp)
                                        .background(ChessPrimary, CircleShape).padding(2.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(if (compact) 12.dp else 18.dp))
                val random = pending == Side.Random
                Row(Modifier.fillMaxWidth().sideOption(random) { pending = Side.Random }
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    ShuffleSymbol()
                    VerticalDivider(Modifier.padding(horizontal = 16.dp).height(26.dp), color = ChessOutline)
                    Text(stringResource(R.string.side_surprise), Modifier.weight(1f),
                        color = ChessOnBackground, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    RadioButton(random, onClick = null, colors = RadioButtonDefaults.colors(
                        selectedColor = ChessPrimary, unselectedColor = ChessDisabledText))
                }
            }
            extra()
            Row(Modifier.padding(horizontal = 20.dp).padding(top = if (compact) 14.dp else 22.dp).fillMaxWidth()
                .clip(CircleShape).background(ChessUi.gold)
                .clickable(role = Role.Button) {
                    onSelect(pending)
                    onDismiss()
                }.heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Text(stringResource(confirmLabel), color = ChessOnPrimary,
                    fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                LobbySymbol(LobbyIcon.Next, ChessOnPrimary, Modifier.padding(start = 6.dp).size(22.dp))
            }
        }
    }
}

private fun Modifier.sideOption(selected: Boolean, onClick: () -> Unit): Modifier {
    val shape = ChessUi.selectionShape
    return clip(shape)
        .background(if (selected) Color(0xFF422B0D) else ChessSurfaceVariant)
        .border(if (selected) 2.dp else 1.dp, if (selected) ChessPrimary else ChessOutline, shape)
        .selectable(selected, role = Role.RadioButton, onClick = onClick)
}

@Composable
internal fun ShuffleSymbol() {
    Canvas(Modifier.size(26.dp)) {
        val u = size.width / 24
        fun line(x: Int, y: Int, a: Int, b: Int) =
            drawLine(ChessPrimary, Offset(x*u, y*u), Offset(a*u, b*u), 2.5f*u, StrokeCap.Round)
        for (y in listOf(7, 17)) {
            line(2, y, 7, y)
            line(16, y, 22, y)
            line(19, y-3, 22, y)
            line(19, y+3, 22, y)
        }
        line(7, 17, 16, 7)
        line(7, 7, 9, 9)
        line(14, 15, 16, 17)
    }
}

@Composable
internal fun King(white: Boolean, height: androidx.compose.ui.unit.Dp = if (ChessUi.compact) 72.dp else 92.dp) {
    Canvas(Modifier.size(height * 0.56f, height)) {
        val fill = if (white) ChessOnBackground else ChessBackground
        val scale = size.height / 100f
        withTransform({ scale(scale, scale, Offset.Zero) }) {
            val silhouette = Path().apply {
                moveTo(25f, 19f)
                lineTo(25f, 13f)
                lineTo(19f, 13f)
                lineTo(19f, 7f)
                lineTo(25f, 7f)
                lineTo(25f, 1f)
                lineTo(31f, 1f)
                lineTo(31f, 7f)
                lineTo(37f, 7f)
                lineTo(37f, 13f)
                lineTo(31f, 13f)
                lineTo(31f, 19f)
                quadraticTo(40f, 19f, 44f, 23f)
                lineTo(37f, 41f)
                cubicTo(36f, 59f, 38f, 73f, 48f, 81f)
                lineTo(52f, 90f)
                lineTo(52f, 98f)
                lineTo(4f, 98f)
                lineTo(4f, 90f)
                lineTo(8f, 81f)
                cubicTo(18f, 73f, 20f, 59f, 19f, 41f)
                lineTo(12f, 23f)
                quadraticTo(16f, 19f, 25f, 19f)
                close()
            }
            drawPath(silhouette, fill)
            if (!white) {
                drawPath(silhouette, ChessMutedText, style = Stroke(1.6f, join = StrokeJoin.Round))
            }
            val detail = if (white) ChessSurfaceVariant else ChessMutedText
            drawLine(detail, Offset(15f, 42f), Offset(41f, 42f), 3f, StrokeCap.Round)
            drawLine(detail, Offset(9f, 81f), Offset(47f, 81f), 2f)
            drawLine(detail, Offset(5f, 90f), Offset(51f, 90f), 2f)
        }
    }
}

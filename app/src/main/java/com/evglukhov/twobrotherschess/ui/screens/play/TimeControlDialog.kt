package com.evglukhov.twobrotherschess.ui.screens.play

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.kit.*
import com.evglukhov.twobrotherschess.ui.theme.*

@Composable
internal fun TimeControlPanel(selected: TimeControl, onSelect: (TimeControl) -> Unit, onDone: () -> Unit) {
    PassSettingsPanel(
        title = stringResource(R.string.pass_time),
        prompt = stringResource(R.string.pass_time_prompt),
        icon = { ClockIcon() },
        onDone = onDone,
    ) {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            for (choice in TimeControl.entries) {
                val checked = choice == selected
                val tint = if (checked) ChessPrimary else ChessMutedText
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .clip(ChessUi.selectionShape)
                        .background(if (checked) Color(0xFF502403) else ChessSurface)
                        .border(if (checked) 2.dp else 1.dp, if (checked) ChessPrimary else ChessOutline, ChessUi.selectionShape)
                        .selectable(checked, role = Role.RadioButton) { onSelect(choice) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    RadioButton(checked, onClick = null, colors = RadioButtonDefaults.colors(unselectedColor = ChessMutedText))
                    Text(stringResource(choice.label), Modifier.weight(1f), color = ChessOnBackground,
                        style = MaterialTheme.typography.titleMedium)
                    TimeSymbol(choice, tint)
                }
            }
        }
    }
}

@Composable
private fun TimeSymbol(choice: TimeControl, tint: Color) {
    Canvas(Modifier.size(26.dp)) {
        scale(size.width / 26f, pivot = Offset.Zero) {
            val stroke = Stroke(2.4f, cap = StrokeCap.Round)
            when (choice) {
                TimeControl.Blitz -> drawPath(Path().apply {
                    moveTo(12f, 1f)
                    lineTo(21f, 1f)
                    lineTo(14f, 11f)
                    lineTo(22f, 11f)
                    lineTo(6f, 26f)
                    lineTo(11f, 15f)
                    lineTo(4f, 15f)
                    close()
                }, tint)
                TimeControl.Rapid -> {
                    drawCircle(tint, 9.5f, Offset(13f, 15f), style = stroke)
                    fun line(x: Float, y: Float, a: Float, b: Float) =
                        drawLine(tint, Offset(x, y), Offset(a, b), stroke.width, StrokeCap.Round)
                    line(10f, 1.5f, 16f, 1.5f)
                    line(13f, 2f, 13f, 5f)
                    line(20f, 8f, 22f, 6f)
                    line(13f, 15f, 13f, 9f)
                    line(13f, 15f, 17f, 13f)
                }
                TimeControl.Unlimited -> drawPath(Path().apply {
                    moveTo(13f, 13f)
                    cubicTo(-2f, -5f, -2f, 31f, 13f, 13f)
                    cubicTo(28f, -5f, 28f, 31f, 13f, 13f)
                }, tint, style = stroke)
            }
        }
    }
}

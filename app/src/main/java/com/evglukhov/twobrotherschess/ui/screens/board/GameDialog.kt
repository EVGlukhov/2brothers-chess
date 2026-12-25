package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.screens.play.*
import com.evglukhov.twobrotherschess.ui.theme.*

@Composable
internal fun GameDialog(
    title: String,
    prompt: String,
    symbol: String,
    primary: Int,
    accept: () -> Unit,
    dismiss: () -> Unit,
    secondary: Int? = null,
    alternate: () -> Unit = dismiss,
    stacked: Boolean = false,
    content: @Composable () -> Unit = {},
) {
    PassSettingsDialog(onDismiss = dismiss) {
        Column(
            Modifier.widthIn(max = 360.dp).fillMaxWidth().settingsFrame(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.padding(top = 11.dp).size(42.dp).border(2.dp, ChessPrimary, CircleShape),
                contentAlignment = Alignment.Center) {
                Text(symbol, color = ChessPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, Modifier.padding(top = 14.dp), color = ChessOnBackground,
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center)
                Text(prompt, Modifier.padding(top = 6.dp, bottom = 16.dp), color = ChessOnBackground,
                    style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                content()
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (secondary == null) {
                        DialogAction(primary, accept, Modifier.fillMaxWidth())
                    } else if (stacked || maxWidth < 286.dp || LocalDensity.current.fontScale > 1.1f) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            DialogAction(secondary, alternate, Modifier.fillMaxWidth(), false)
                            DialogAction(primary, accept, Modifier.fillMaxWidth())
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DialogAction(secondary, alternate, Modifier.weight(1f), false)
                            DialogAction(primary, accept, Modifier.weight(1f))
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
                BoardPattern(42.dp)
                Canvas(Modifier.align(Alignment.TopCenter).padding(top = 5.dp).size(24.dp, 18.dp)) {
                    val w = size.width
                    val h = size.height
                    val crown = Path().apply {
                        moveTo(.06f * w, .22f * h)
                        lineTo(.32f * w, .48f * h)
                        lineTo(.5f * w, .1f * h)
                        lineTo(.68f * w, .48f * h)
                        lineTo(.94f * w, .22f * h)
                        lineTo(.82f * w, .8f * h)
                        lineTo(.18f * w, .8f * h)
                        close()
                    }
                    drawPath(crown, ChessPrimary)
                    drawLine(ChessPrimary, Offset(.18f * w, .94f * h), Offset(.82f * w, .94f * h), 1.5.dp.toPx())
                }
            }
        }
    }
}

@Composable
private fun DialogAction(label: Int, click: () -> Unit, modifier: Modifier, primary: Boolean = true) {
    val shape = RoundedCornerShape(14.dp)
    val prefix = when (label) {
        R.string.game_resume, R.string.new_match -> "▶  "
        else -> ""
    }
    Button(
        onClick = click,
        modifier = modifier.heightIn(min = 48.dp),
        shape = shape,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
        border = if (primary) null else BorderStroke(1.dp, Color(0xFFFFCF85)),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) ChessPrimary else Color.Transparent,
            contentColor = if (primary) ChessOnPrimary else ChessOnBackground,
        ),
    ) {
        if (label == R.string.game_leave || label == R.string.leave_now) {
            val tint = LocalContentColor.current
            Canvas(Modifier.padding(end = 6.dp).size(18.dp)) {
                val w = size.width
                fun line(x: Float, y: Float, u: Float, v: Float) =
                    drawLine(tint, Offset(x * w, y * w), Offset(u * w, v * w), 2.dp.toPx())
                line(.45f, .05f, .92f, .05f)
                line(.92f, 0f, .92f, 1f)
                line(.45f, .95f, .92f, .95f)
                line(0f, .5f, .64f, .5f)
                line(.4f, .25f, .65f, .5f)
                line(.4f, .75f, .65f, .5f)
            }
        }
        Text(prefix + stringResource(label), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

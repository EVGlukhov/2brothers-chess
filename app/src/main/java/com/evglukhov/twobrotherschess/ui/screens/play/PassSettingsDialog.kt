package com.evglukhov.twobrotherschess.ui.screens.play

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.kit.*
import com.evglukhov.twobrotherschess.ui.theme.*

@Composable
internal fun PassSettingsDialog(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        HideDialogNavigationBars()
        Box(Modifier.padding(16.dp).widthIn(max = 400.dp).verticalScroll(rememberScrollState())) {
            content()
        }
    }
}

@Composable
internal fun PassSettingsPanel(
    title: String,
    prompt: String,
    icon: @Composable () -> Unit,
    onDone: () -> Unit,
    patternHeight: Dp = 44.dp,
    actionLabel: String = stringResource(R.string.done),
    content: @Composable () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().settingsFrame().padding(horizontal = 22.dp).padding(top = 14.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon()
        Spacer(Modifier.height(14.dp))
        ChessScreenTitle(title)
        Text(
            prompt,
            Modifier.padding(top = 6.dp, bottom = 18.dp),
            color = ChessOnBackground,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        content()
        BoardPattern(patternHeight)
        ChessPrimaryButton(onDone, Modifier.fillMaxWidth()) { Text(actionLabel) }
    }
}

internal fun Modifier.settingsFrame() = drawWithCache {
    val inset = 1.dp.toPx()
    val top = 22.dp.toPx()
    val width = size.width
    val height = size.height
    val frame = Path.combine(
        PathOperation.Union,
        Path().apply {
            addRoundRect(RoundRect(Rect(inset, top, width - inset, height - inset), CornerRadius(22.dp.toPx())))
        },
        Path().apply { addOval(Rect(Offset(width / 2, 32.dp.toPx()), 31.dp.toPx())) },
    )
    val background = Brush.verticalGradient(listOf(Color(0xFF170801), Color(0xFF301304), Color(0xFF1B0901)))
    val gold = Brush.linearGradient(listOf(Color(0xFFFFCB60), Color(0xFF8F460B), Color(0xFFD89023)))
    val fold = Path().apply {
        moveTo(0f, top)
        lineTo(width * .29f, top)
        quadraticTo(width * .05f, top + 32.dp.toPx(), 0f, top + 60.dp.toPx())
        close()
        moveTo(width, height)
        lineTo(width * .77f, height)
        lineTo(width, height - 42.dp.toPx())
        close()
    }
    val shine = Brush.linearGradient(listOf(Color(0xFF502000), Color(0xFFDD820B), Color(0xFF612200)),
        start = Offset.Zero, end = Offset(60.dp.toPx(), 95.dp.toPx()), tileMode = TileMode.Mirror)
    onDrawBehind {
        drawPath(frame, background)
        clipPath(frame) { drawPath(fold, shine) }
        drawPath(frame, gold, style = Stroke(1.5.dp.toPx()))
    }
}

@Composable
internal fun BoardPattern(height: Dp) {
    Canvas(Modifier.fillMaxWidth().height(height)) {
        val light = Brush.radialGradient(listOf(Color(0xFFA45308), Color.Transparent), center, size.width * .46f)
        fun point(file: Int, rank: Int): Offset {
            val depth = rank / 3f
            return Offset(center.x + (file - 4) * size.width * (.069f + .056f * depth),
                size.height * (.18f + .82f * depth * depth))
        }
        for (rank in 0..2) for (file in 0..7) {
            if ((rank + file) % 2 == 0) continue
            val tile = Path().apply {
                moveTo(point(file, rank).x, point(file, rank).y)
                for (p in listOf(point(file + 1, rank), point(file + 1, rank + 1), point(file, rank + 1))) {
                    lineTo(p.x, p.y)
                }
                close()
            }
            drawPath(tile, light)
        }
    }
}


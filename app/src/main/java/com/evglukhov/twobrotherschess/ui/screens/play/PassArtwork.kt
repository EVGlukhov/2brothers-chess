package com.evglukhov.twobrotherschess.ui.screens.play

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.ui.theme.*

@Composable
internal fun PassArtwork(handoff: Boolean) {
    Canvas(Modifier.widthIn(max = 280.dp).fillMaxWidth().aspectRatio(2.5f)) {
        scale(size.width / 280f, pivot = Offset.Zero) {
            if (handoff) drawHandoff() else drawPlayers()
        }
    }
}

private fun DrawScope.drawPlayers() {
    for (x in listOf(34f, 246f)) {
        drawCircle(ChessPrimary, 16f, Offset(x, 35f))
        drawPath(Path().apply {
            moveTo(x - 29, 90f)
            lineTo(x - 29, 83f)
            cubicTo(x - 29, 46f, x + 29, 46f, x + 29, 83f)
            lineTo(x + 29, 90f)
            close()
        }, ChessPrimary)
    }
    val board = Path().apply {
        moveTo(95f, 30f)
        lineTo(185f, 30f)
        quadraticTo(192f, 30f, 195f, 39f)
        lineTo(210f, 85f)
        quadraticTo(214f, 99f, 200f, 99f)
        lineTo(80f, 99f)
        quadraticTo(66f, 99f, 70f, 85f)
        lineTo(85f, 39f)
        quadraticTo(88f, 30f, 95f, 30f)
    }
    drawPath(board, ChessOnBackground, style = Stroke(5f))
    drawPath(Path().apply {
        moveTo(119f, 54f)
        lineTo(131f, 62f)
        lineTo(140f, 48f)
        lineTo(149f, 62f)
        lineTo(161f, 54f)
        lineTo(156f, 71f)
        lineTo(124f, 71f)
        close()
    }, ChessPrimary)
    drawLine(ChessPrimary, Offset(125f, 77f), Offset(155f, 77f), 4f, StrokeCap.Round)
    for (point in listOf(Offset(119f, 54f), Offset(140f, 48f), Offset(161f, 54f))) {
        drawCircle(ChessPrimary, 3f, point)
    }
}

private fun DrawScope.drawHandoff() {
    drawRoundRect(ChessOnBackground, Offset(80f, 10f), Size(120f, 66f), CornerRadius(8f), style = Stroke(6f))
    val hand = Path().apply {
        moveTo(30f, 86f)
        lineTo(61f, 52f)
        lineTo(73f, 46f)
        lineTo(73f, 72f)
        lineTo(89f, 58f)
        cubicTo(98f, 50f, 106f, 61f, 99f, 69f)
        lineTo(82f, 89f)
        quadraticTo(79f, 101f, 50f, 108f)
        close()
    }
    for (direction in listOf(1f, -1f)) {
        scale(direction, 1f, Offset(140f, 56f)) {
            drawPath(hand, ChessBackground, style = Stroke(8f, join = StrokeJoin.Round))
            drawPath(hand, ChessOnBackground)
        }
    }
}

@Composable
internal fun ClockIcon() {
    Canvas(Modifier.size(32.dp)) {
        val u = size.width / 32
        drawCircle(ChessPrimary, 14 * u, style = Stroke(3 * u))
        drawLine(ChessPrimary, center, Offset(16 * u, 8 * u), 3 * u, StrokeCap.Round)
        drawLine(ChessPrimary, center, Offset(22 * u, 20 * u), 3 * u, StrokeCap.Round)
    }
}

@Composable
internal fun SlidersIcon() {
    Canvas(Modifier.size(32.dp)) {
        val u = size.width / 32
        listOf(19, 9, 23).forEachIndexed { index, x ->
            val y = (6 + index * 10) * u
            drawLine(ChessPrimary, Offset(u, y), Offset(31 * u, y), 2.5f * u, StrokeCap.Round)
            drawCircle(ChessPrimary, 4 * u, Offset(x * u, y))
            drawCircle(ChessBackground, 1.6f * u, Offset(x * u, y))
        }
    }
}

@Composable
internal fun PlayTriangle() {
    Canvas(Modifier.size(20.dp)) {
        drawPath(Path().apply {
            moveTo(3.dp.toPx(), 0f)
            lineTo(size.width, center.y)
            lineTo(3.dp.toPx(), size.height)
            close()
        }, ChessOnPrimary)
    }
}

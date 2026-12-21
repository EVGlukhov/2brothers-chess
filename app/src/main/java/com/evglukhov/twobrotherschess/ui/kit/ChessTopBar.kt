package com.evglukhov.twobrotherschess.ui.kit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.theme.ChessOutline
import com.evglukhov.twobrotherschess.ui.theme.ChessPrimary

@Composable
internal fun ChessTopBar(
    title: String?,
    onMenuClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 16.dp,
    showMenuIcon: Boolean = true
) {
    val iconColor = ChessPrimary
    val profileDescription = stringResource(R.string.profile)
    val menuDescription = stringResource(R.string.open_navigation_menu)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(40.dp),
            contentAlignment = Alignment.Center
        ) {
            if (showMenuIcon) {
                onMenuClick?.let { onClick ->
                    IconButton(
                        onClick = onClick,
                        modifier = Modifier
                            .size(40.dp)
                            .semantics { contentDescription = menuDescription }
                    ) {
                        Canvas(modifier = Modifier.size(22.dp)) {
                            val stroke = Stroke(
                                width = size.minDimension * 0.11f,
                                cap = StrokeCap.Round
                            )
                            listOf(0.25f, 0.5f, 0.75f).forEach { y ->
                                drawLine(
                                    color = iconColor,
                                    start = Offset(size.width * 0.12f, size.height * y),
                                    end = Offset(size.width * 0.88f, size.height * y),
                                    strokeWidth = stroke.width,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            title?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    textAlign = TextAlign.Center
                )
            }
        }

        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .border(1.dp, ChessOutline, CircleShape)
                .semantics { contentDescription = profileDescription },
            contentAlignment = Alignment.Center
        ) {
            ProfileMark(
                modifier = Modifier.size(22.dp),
                color = iconColor
            )
        }
    }
}

@Composable
internal fun ChessBoardIcon(modifier: Modifier = Modifier) {
    val tint = MaterialTheme.colorScheme.onSurface

    Canvas(modifier = modifier) {
        val cell = size.minDimension / 4f
        repeat(4) { row ->
            repeat(4) { column ->
                if ((row + column) % 2 == 0) {
                    drawRect(
                        color = tint,
                        topLeft = Offset(column * cell, row * cell),
                        size = Size(cell, cell)
                    )
                }
            }
        }
        drawRect(
            color = tint,
            size = size,
            style = Stroke(width = size.minDimension * 0.06f)
        )
    }
}

@Composable
private fun ProfileMark(
    modifier: Modifier,
    color: androidx.compose.ui.graphics.Color
) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(
            width = size.minDimension * 0.08f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        drawCircle(
            color = color,
            radius = size.minDimension * 0.18f,
            center = Offset(size.width * 0.5f, size.height * 0.32f),
            style = stroke
        )
        val shoulders = Path().apply {
            moveTo(size.width * 0.16f, size.height * 0.88f)
            cubicTo(
                size.width * 0.18f,
                size.height * 0.64f,
                size.width * 0.82f,
                size.height * 0.64f,
                size.width * 0.84f,
                size.height * 0.88f
            )
        }
        drawPath(shoulders, color, style = stroke)
    }
}

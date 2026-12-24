package com.evglukhov.twobrotherschess.ui.kit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun ChessMenuActionButton(
    title: String,
    subtitle: String?,
    onClick: (() -> Unit)?,
    leadingIcon: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
) {
    ChessActionRow(onClick, modifier.fillMaxWidth(), primary, Arrangement.spacedBy(if (ChessUi.compact) 10.dp else 14.dp)) {
        Box(Modifier.size(if (ChessUi.compact) 36.dp else 46.dp), contentAlignment = Alignment.Center, content = leadingIcon)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
        if (onClick != null) {
            LobbySymbol(
                LobbyIcon.Next,
                if (primary) LocalContentColor.current else MaterialTheme.colorScheme.primary,
                Modifier.size(22.dp),
            )
        }
    }
}

@Composable
internal fun ChessBluetoothIcon(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onPrimary,
) {

    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.1f
        val centerX = size.width * 0.5f
        val centerY = size.height * 0.5f
        val path =
            Path().apply {
                moveTo(centerX, size.height * 0.08f)
                lineTo(size.width * 0.78f, size.height * 0.28f)
                lineTo(centerX, centerY)
                lineTo(size.width * 0.78f, size.height * 0.72f)
                lineTo(centerX, size.height * 0.92f)
                lineTo(centerX, size.height * 0.08f)
                moveTo(size.width * 0.22f, size.height * 0.28f)
                lineTo(size.width * 0.78f, size.height * 0.72f)
                moveTo(size.width * 0.22f, size.height * 0.72f)
                lineTo(size.width * 0.78f, size.height * 0.28f)
            }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

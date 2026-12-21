package com.evglukhov.twobrotherschess.ui.kit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun ChessMenuActionButton(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    leadingIcon: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.size(28.dp), content = leadingIcon)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    )
                )
                subtitle?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            ChessChevronIcon(
                modifier = Modifier
                    .size(20.dp)
                    .padding(2.dp)
            )
        }
    }
}

@Composable
internal fun ChessBluetoothIcon(modifier: Modifier = Modifier) {
    val tint = MaterialTheme.colorScheme.onPrimary

    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.1f
        val centerX = size.width * 0.5f
        val centerY = size.height * 0.5f
        val path = Path().apply {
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
            style = Stroke(
                width = strokeWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

@Composable
private fun ChessChevronIcon(modifier: Modifier = Modifier) {
    val tint = MaterialTheme.colorScheme.onPrimary

    Canvas(modifier = modifier) {
        val path = Path().apply {
            moveTo(size.width * 0.35f, size.height * 0.15f)
            lineTo(size.width * 0.72f, size.height * 0.5f)
            lineTo(size.width * 0.35f, size.height * 0.85f)
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(
                width = size.minDimension * 0.12f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

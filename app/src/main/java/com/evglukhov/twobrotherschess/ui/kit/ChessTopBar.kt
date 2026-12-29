package com.evglukhov.twobrotherschess.ui.kit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.theme.ChessPrimary

@Composable
internal fun ChessTopBar(
    title: String?,
    onMenuClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    showMenuIcon: Boolean = true
) {
    val hasMenu = showMenuIcon && onMenuClick != null
    Box(
        modifier = modifier.fillMaxWidth().height(ChessUi.backSize),
        contentAlignment = Alignment.Center
    ) {
        if (hasMenu) {
            Box(Modifier.align(Alignment.CenterStart)) {
                onMenuClick?.let { ChessMenuButton(it) }
            }
        }
        title?.let {
            Text(
                text = it,
                modifier = if (hasMenu) Modifier.padding(horizontal = 40.dp) else Modifier,
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Suppress("FunctionNaming")
@Composable
internal fun ChessMenuButton(onClick: () -> Unit) {
    val iconColor = ChessPrimary
    val menuDescription = stringResource(R.string.open_navigation_menu)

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

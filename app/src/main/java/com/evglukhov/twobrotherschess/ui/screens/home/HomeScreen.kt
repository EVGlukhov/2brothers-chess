package com.evglukhov.twobrotherschess.ui.screens.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.components.ChessPrimaryButton
import com.evglukhov.twobrotherschess.ui.components.ChessSecondaryButton
import com.evglukhov.twobrotherschess.ui.theme.ChessBackground
import com.evglukhov.twobrotherschess.ui.theme.ChessMutedText
import com.evglukhov.twobrotherschess.ui.theme.ChessOnBackground
import com.evglukhov.twobrotherschess.ui.theme.ChessOnPrimary
import com.evglukhov.twobrotherschess.ui.theme.ChessOutline
import com.evglukhov.twobrotherschess.ui.theme.ChessPrimary
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme

@Composable
fun HomeScreen(
    onPlayClick: () -> Unit,
    onBoardPreviewClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(0.75f))

        Box(
            modifier = Modifier
                .size(104.dp)
                .clip(CircleShape)
                .background(Color(0xFF1E160F))
                .border(1.dp, ChessOutline, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            CrownMark(modifier = Modifier.size(42.dp))
        }

        Spacer(Modifier.height(28.dp))

        Text(
            text = stringResource(R.string.home_title),
            style = MaterialTheme.typography.headlineMedium.copy(
                color = ChessOnBackground,
                fontSize = 28.sp,
                fontWeight = FontWeight.SemiBold
            )
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = stringResource(R.string.home_subtitle),
            style = MaterialTheme.typography.bodyMedium.copy(
                color = ChessMutedText,
                fontSize = 14.sp
            )
        )

        Spacer(Modifier.height(12.dp))

        KingIllustration(
            modifier = Modifier.size(width = 190.dp, height = 160.dp)
        )

        Spacer(Modifier.weight(1f))

        ChessPrimaryButton(
            onClick = onPlayClick,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.play_button),
                color = ChessOnPrimary,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(12.dp))

        ChessSecondaryButton(
            onClick = onBoardPreviewClick,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.board_preview))
        }

        Spacer(Modifier.height(28.dp))

        Text(
            text = stringResource(R.string.home_tagline),
            color = ChessMutedText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.4.sp
        )

        Spacer(Modifier.height(34.dp))
    }
}

@Composable
private fun CrownMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val points = listOf(
            Offset(size.width * 0.14f, size.height * 0.28f),
            Offset(size.width * 0.34f, size.height * 0.57f),
            Offset(size.width * 0.49f, size.height * 0.2f),
            Offset(size.width * 0.65f, size.height * 0.57f),
            Offset(size.width * 0.86f, size.height * 0.28f),
            Offset(size.width * 0.78f, size.height * 0.78f),
            Offset(size.width * 0.22f, size.height * 0.78f)
        )
        val crown = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
            close()
        }

        drawPath(
            path = crown,
            color = ChessPrimary,
            style = Stroke(width = size.width * 0.055f)
        )
        drawLine(
            color = ChessPrimary,
            start = Offset(size.width * 0.25f, size.height * 0.65f),
            end = Offset(size.width * 0.75f, size.height * 0.65f),
            strokeWidth = size.width * 0.055f
        )
        listOf(points[0], points[2], points[4]).forEach {
            drawCircle(
                color = ChessPrimary,
                radius = size.width * 0.07f,
                center = it
            )
        }
    }
}

@Composable
private fun KingIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val gold = Color(0xFFC28D42)
        val lightGold = Color(0xFFE0B95B)

        drawOval(
            color = Color(0xFF090807),
            topLeft = Offset(w * 0.04f, h * 0.86f),
            size = Size(w * 0.92f, h * 0.12f)
        )
        drawRoundRect(
            color = Color(0xFF815A2D),
            topLeft = Offset(w * 0.1f, h * 0.72f),
            size = Size(w * 0.8f, h * 0.14f),
            cornerRadius = CornerRadius(w * 0.05f)
        )
        drawRoundRect(
            color = lightGold,
            topLeft = Offset(w * 0.1f, h * 0.72f),
            size = Size(w * 0.8f, h * 0.14f),
            cornerRadius = CornerRadius(w * 0.05f),
            style = Stroke(width = w * 0.009f)
        )
        drawRoundRect(
            color = gold,
            topLeft = Offset(w * 0.39f, h * 0.4f),
            size = Size(w * 0.22f, h * 0.34f),
            cornerRadius = CornerRadius(w * 0.045f)
        )
        drawRoundRect(
            color = lightGold,
            topLeft = Offset(w * 0.39f, h * 0.4f),
            size = Size(w * 0.22f, h * 0.34f),
            cornerRadius = CornerRadius(w * 0.045f),
            style = Stroke(width = w * 0.008f)
        )
        drawOval(
            color = lightGold,
            topLeft = Offset(w * 0.27f, h * 0.35f),
            size = Size(w * 0.46f, h * 0.13f)
        )
        drawRoundRect(
            color = gold,
            topLeft = Offset(w * 0.42f, h * 0.3f),
            size = Size(w * 0.16f, h * 0.09f),
            cornerRadius = CornerRadius(w * 0.025f)
        )

        val crown = Path().apply {
            moveTo(w * 0.35f, h * 0.2f)
            lineTo(w * 0.41f, h * 0.3f)
            lineTo(w * 0.5f, h * 0.21f)
            lineTo(w * 0.59f, h * 0.3f)
            lineTo(w * 0.65f, h * 0.2f)
            lineTo(w * 0.62f, h * 0.34f)
            lineTo(w * 0.38f, h * 0.34f)
            close()
        }
        drawPath(crown, color = gold)
        drawPath(
            path = crown,
            color = lightGold,
            style = Stroke(width = w * 0.009f)
        )
        drawLine(
            color = lightGold,
            start = Offset(w * 0.5f, h * 0.03f),
            end = Offset(w * 0.5f, h * 0.22f),
            strokeWidth = w * 0.018f
        )
        drawLine(
            color = lightGold,
            start = Offset(w * 0.43f, h * 0.09f),
            end = Offset(w * 0.57f, h * 0.09f),
            strokeWidth = w * 0.018f
        )
        drawCircle(
            color = lightGold,
            radius = w * 0.025f,
            center = Offset(w * 0.5f, h * 0.03f)
        )
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun HomeScreenPreview() {
    TwoBrothersChessTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = ChessBackground) {
        HomeScreen(onPlayClick = {}, onBoardPreviewClick = {})
        }
    }
}

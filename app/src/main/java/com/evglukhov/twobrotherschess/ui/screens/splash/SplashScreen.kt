package com.evglukhov.twobrotherschess.ui.screens.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evglukhov.twobrotherschess.R
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val SPLASH_DURATION_MS = 1_800
private const val COMPLETED_PROGRESS_VISIBLE_MS = 250L
private val Gold = Color(0xFFFFC45C)

@Composable
fun SplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }
    val topAdjustmentPx = with(LocalDensity.current) {
        (0.125f * 160f / 25.4f).dp.toPx()
    }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = SPLASH_DURATION_MS,
                easing = LinearEasing
            )
        )
        delay(COMPLETED_PROGRESS_VISIBLE_MS)
        onFinished()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF100800))
    ) {
        Image(
            painter = painterResource(R.drawable.tbc_splash_art),
            contentDescription = "Two Brothers Chess",
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize()
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val barLeft = size.width * 0.13f
            val barTop = size.height * 0.878f - topAdjustmentPx
            val barWidth = size.width * 0.74f * progress.value
            val barHeight = size.height * 0.0145f + topAdjustmentPx

            if (barWidth > 0f) {
                drawRoundRect(
                    color = Gold,
                    topLeft = androidx.compose.ui.geometry.Offset(barLeft, barTop),
                    size = androidx.compose.ui.geometry.Size(barWidth, barHeight),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(barHeight / 2f)
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = maxHeight * 0.897f)
                .width(56.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xD9100802)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${(progress.value * 100).roundToInt()}%",
                color = Gold,
                fontFamily = FontFamily.Serif,
                fontSize = 20.sp
            )
        }
    }
}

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
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.evglukhov.twobrotherschess.R
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

private const val SPLASH_DURATION_MS = 1_800
private const val COMPLETED_PROGRESS_VISIBLE_MS = 250L
private val SplashBackground = Color(0xFF2A1208)
private val ProgressMaskBackground = Color(0xFF2A1208)
private val Gold = Color(0xFFF1BE50)

@Composable
fun SplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = SPLASH_DURATION_MS,
                easing = LinearEasing
            )
        )
        delay(COMPLETED_PROGRESS_VISIBLE_MS.milliseconds)
        onFinished()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(SplashBackground)
    ) {
        Image(
            painter = painterResource(R.drawable.tbc_splash_art),
            contentDescription = "Two Brothers Chess",
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize()
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                color = ProgressMaskBackground,
                topLeft = androidx.compose.ui.geometry.Offset(
                    size.width * 0.375f,
                    size.height * 0.708f
                ),
                size = androidx.compose.ui.geometry.Size(
                    size.width * 0.25f,
                    size.height * 0.039f
                )
            )

            val barLeft = size.width * 0.20f
            val barTop = size.height * 0.691f
            val barWidth = size.width * 0.60f * progress.value
            val barHeight = size.height * 0.013f

            if (barWidth > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Gold, Color(0xFFF0BD4E), Color(0xFFECB94C)),
                        startX = barLeft,
                        endX = barLeft + barWidth
                    ),
                    topLeft = androidx.compose.ui.geometry.Offset(barLeft, barTop),
                    size = androidx.compose.ui.geometry.Size(barWidth, barHeight),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(barHeight / 2f)
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = maxHeight * 0.711f),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${(progress.value * 100).roundToInt()}%",
                color = Color(0xFFF5E6C7),
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

package com.evglukhov.twobrotherschess.ui.screens.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.evglukhov.twobrotherschess.ui.kit.ChessUi
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.theme.ChessOnBackground
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

private const val SPLASH_DURATION_MS = 1_800
private const val COMPLETED_PROGRESS_VISIBLE_MS = 250L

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

    Column(
        modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = stringResource(R.string.app_name),
            color = ChessOnBackground,
            style = MaterialTheme.typography.displaySmall,
            textAlign = TextAlign.Center,
        )
        LinearProgressIndicator(
            progress = { progress.value },
            modifier = Modifier.fillMaxWidth(0.65f).height(6.dp),
            color = ChessUi.gold,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            drawStopIndicator = {},
        )
        Text(
            text = "${(progress.value * 100).roundToInt()}%",
            color = ChessOnBackground,
            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
        )
    }
}

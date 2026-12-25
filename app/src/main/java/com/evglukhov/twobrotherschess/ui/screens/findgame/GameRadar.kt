package com.evglukhov.twobrotherschess.ui.screens.findgame

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.ui.kit.ChessBluetoothIcon
import com.evglukhov.twobrotherschess.ui.theme.ChessPrimary
import kotlin.math.cos
import kotlin.math.sin

private val contacts = listOf(44f to .79f, 104f to .54f, 172f to .86f, 237f to .79f)

@Composable
internal fun GameRadar(scanning: Boolean, miniature: Boolean = false) {
    val window = LocalWindowInfo.current.containerDpSize
    val diameter = if (miniature) 44.dp else
        minOf(window.width.value * .63f, window.height.value * .30f).coerceIn(120f, 272f).dp
    val angle by if (scanning) {
        rememberInfiniteTransition(label = "Game search").animateFloat(
            initialValue = -42f,
            targetValue = 318f,
            animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing)),
            label = "Radar sweep",
        )
    } else rememberUpdatedState(-42f)

    Box(
        Modifier.size(diameter).drawWithCache {
            val r = size.minDimension * .44f
            val line = (r * .011f).coerceAtLeast(.75.dp.toPx())
            val center = Offset(size.width / 2, size.height / 2)
            val amber = Color(0xFFFF8800)
            val light = Color(0xFFFFF6BD)
            val face = Brush.radialGradient(
                0f to Color(0xFF1E0902), .29f to Color(0xFF351400),
                .33f to Color(0xFF984300), .42f to Color(0xFF371200),
                .85f to Color(0xFF200B02), 1f to Color(0xFF401600),
                center = center, radius = r,
            )
            val sweep = Brush.sweepGradient(
                0f to Color.Transparent, .68f to Color.Transparent,
                .85f to amber.copy(alpha = .22f), .95f to amber.copy(alpha = .74f),
                .988f to ChessPrimary, 1f to light, center = center,
            )
            val points = contacts.map { (degrees, distance) ->
                val radians = Math.toRadians(degrees.toDouble())
                val position = center + Offset(cos(radians).toFloat(), sin(radians).toFloat()) * (distance * r)
                Triple(degrees, position, Brush.radialGradient(
                    listOf(ChessPrimary, amber.copy(alpha = .38f), Color.Transparent),
                    center = position, radius = r * .13f,
                ))
            }
            val rings = floatArrayOf(.54f, .79f, 1f)
            onDrawBehind {
                val heading = angle
                drawCircle(face, r)
                for (ring in rings) {
                    drawCircle(amber.copy(alpha = .6f), r * ring, style = Stroke(line))
                }
                rotate(heading) {
                    drawCircle(sweep, r)
                    drawLine(light, center, center + Offset(r, 0f), line, StrokeCap.Round)
                }
                drawCircle(Color(0xFF260D02), .335f * r)
                drawCircle(ChessPrimary, .335f * r, style = Stroke(line * 1.25f))
                if (!miniature) {
                    for ((degrees, position, glow) in points) {
                        val age = (heading - degrees + 360f) % 360f
                        val flash = if (scanning) (1f - age / 80f).coerceAtLeast(0f) else 0f
                        drawCircle(glow, r * .13f, position, alpha = .6f + .4f * flash)
                        drawCircle(light, r * (.03f + .014f * flash), position)
                    }
                }
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        ChessBluetoothIcon(Modifier.fillMaxSize(.18f), ChessPrimary)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF1A0D07)
@Composable
private fun GameRadarPreview() {
    GameRadar(scanning = true)
}

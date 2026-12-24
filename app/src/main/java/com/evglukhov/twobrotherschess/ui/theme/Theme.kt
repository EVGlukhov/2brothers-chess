package com.evglukhov.twobrotherschess.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ChessColorScheme = darkColorScheme(
    primary = ChessPrimary,
    onPrimary = ChessOnPrimary,
    secondary = ChessMutedText,
    onSecondary = ChessBackground,
    background = ChessBackground,
    onBackground = ChessOnBackground,
    surface = ChessSurface,
    surfaceVariant = ChessSurfaceVariant,
    onSurface = ChessOnBackground,
    onSurfaceVariant = ChessMutedText,
    tertiary = ChessPrimary,
    onTertiary = ChessOnPrimary,
    outline = ChessOutline
)

@Composable
fun TwoBrothersChessTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ChessColorScheme,
        typography = Typography,
    ) {
        ProvideTextStyle(Typography.bodyLarge, content)
    }
}
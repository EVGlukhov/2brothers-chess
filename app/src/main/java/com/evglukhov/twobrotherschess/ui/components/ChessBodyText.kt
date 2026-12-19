package com.evglukhov.twobrotherschess.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable

@Composable
fun ChessBodyText(content: @Composable () -> Unit) {
    ProvideTextStyle(
        MaterialTheme.typography.bodyLarge.copy(
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        content()
    }
}
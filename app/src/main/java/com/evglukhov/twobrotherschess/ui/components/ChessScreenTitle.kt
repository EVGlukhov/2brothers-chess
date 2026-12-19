package com.evglukhov.twobrotherschess.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable

@Composable
fun ChessScreenTitle(content: @Composable () -> Unit) {
    ProvideTextStyle(
        MaterialTheme.typography.headlineMedium.copy(
            color = MaterialTheme.colorScheme.onBackground
        )
    ) {
        content()
    }
}
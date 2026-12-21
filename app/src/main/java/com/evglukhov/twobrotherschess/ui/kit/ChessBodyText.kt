package com.evglukhov.twobrotherschess.ui.kit

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun ChessBodyText(text: String) {
    ProvideTextStyle(
        MaterialTheme.typography.bodyLarge.copy(
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        Text(text)
    }
}
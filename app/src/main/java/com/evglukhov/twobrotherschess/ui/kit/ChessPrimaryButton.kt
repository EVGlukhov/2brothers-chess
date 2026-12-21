package com.evglukhov.twobrotherschess.ui.kit

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun ChessPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = ChessButtonDefaults.minHeight),
        shape = ChessButtonDefaults.shape,
        contentPadding = ChessButtonDefaults.contentPadding,
        content = {
            ProvideTextStyle(MaterialTheme.typography.titleMedium) {
                content()
            }
        }
    )
}
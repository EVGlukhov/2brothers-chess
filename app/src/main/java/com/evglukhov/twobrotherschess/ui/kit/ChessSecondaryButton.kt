package com.evglukhov.twobrotherschess.ui.kit

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun ChessSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    ChessActionRow(onClick, modifier, primary = false, content = content)
}

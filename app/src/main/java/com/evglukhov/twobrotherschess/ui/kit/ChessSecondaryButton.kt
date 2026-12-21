package com.evglukhov.twobrotherschess.ui.kit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun ChessSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    borderWidth: Dp = 1.dp,
    shape: Shape = ChessButtonDefaults.shape,
    content: @Composable RowScope.() -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = ChessButtonDefaults.minHeight),
        shape = shape,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground
        ),
        border = BorderStroke(borderWidth, MaterialTheme.colorScheme.primary),
        contentPadding = ChessButtonDefaults.contentPadding,
        content = {
            ProvideTextStyle(MaterialTheme.typography.titleMedium) {
                content()
            }
        }
    )
}
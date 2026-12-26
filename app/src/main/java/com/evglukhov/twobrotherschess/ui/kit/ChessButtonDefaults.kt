package com.evglukhov.twobrotherschess.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evglukhov.twobrotherschess.ui.theme.*

internal object ChessUi {
    val compact: Boolean
        @Composable get() {
            val window = LocalWindowInfo.current.containerDpSize
            return window.width.value < 412 || window.height.value < 780
        }

    val inset = 16.dp
    val topInset = 10.dp
    val backSize = 48.dp
    val shape = RoundedCornerShape(18.dp)
    val selectionShape = RoundedCornerShape(16.dp)
    val gold = ChessPrimary
    val brown = ChessSurface
    val goldPressed = Color(0xFFE59B08)
    val brownPressed = ChessSurfaceVariant
}

internal fun Modifier.chessSelection(selected: Boolean): Modifier =
    clip(ChessUi.selectionShape)
        .then(
            if (selected)
                Modifier.background(ChessUi.gold)
            else Modifier
        )

@Composable
internal fun ChessActionRow(
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    arrangement: Arrangement.Horizontal = Arrangement.Center,
    content: @Composable RowScope.() -> Unit,
) {
    val compact = ChessUi.compact
    val shape = ChessUi.shape
    val audio = LocalAudio.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val fill =
        when {
            primary && pressed -> ChessUi.goldPressed
            primary -> ChessUi.gold
            pressed -> ChessUi.brownPressed
            else -> ChessUi.brown
        }
    val outline = if (primary) Modifier else Modifier.border(1.dp, ChessOutline, shape)
    val click =
        if (onClick == null) Modifier
        else
            Modifier.clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = {
                    audio.play(Cue.Click)
                    onClick()
                },
            )
    CompositionLocalProvider(
        LocalContentColor provides if (primary) ChessOnPrimary else ChessOnBackground
    ) {
        ProvideTextStyle(MaterialTheme.typography.titleLarge.copy(
            fontSize = if (compact) 17.sp else 19.sp,
            lineHeight = if (compact) 22.sp else 26.sp,
        )) {
            Row(
                modifier
                    .clip(shape)
                    .background(fill)
                    .then(outline)
                    .then(click)
                    .heightIn(min = if (compact) 56.dp else 68.dp)
                    .padding(horizontal = if (compact) 14.dp else 18.dp, vertical = 10.dp),
                horizontalArrangement = arrangement,
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

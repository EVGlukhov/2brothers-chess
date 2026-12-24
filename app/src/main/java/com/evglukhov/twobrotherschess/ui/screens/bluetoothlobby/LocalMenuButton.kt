package com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.ui.kit.*
import com.evglukhov.twobrotherschess.ui.theme.*

@Composable
internal fun LocalMenuButton(@StringRes label: Int, icon: LobbyIcon, onClick: () -> Unit) {
    ChessMenuActionButton(
        title = stringResource(label),
        subtitle = null,
        primary = icon == LobbyIcon.Create,
        onClick = onClick,
        leadingIcon = {
            val badge = icon == LobbyIcon.History
            val shape = RoundedCornerShape(10.dp)
            Box(
                if (badge)
                    Modifier.fillMaxSize()
                        .background(ChessSurface, shape)
                        .border(1.dp, ChessAccent, shape)
                else Modifier,
                contentAlignment = Alignment.Center,
            ) {
                LobbySymbol(icon, ChessPrimary, Modifier.fillMaxSize(if (badge) 0.7f else 1f))
            }
        },
    )
}

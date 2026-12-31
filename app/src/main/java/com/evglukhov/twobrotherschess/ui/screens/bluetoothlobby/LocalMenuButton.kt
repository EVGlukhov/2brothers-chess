package com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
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
            LobbySymbol(icon, ChessPrimary, Modifier.fillMaxSize())
        },
    )
}

package com.evglukhov.twobrotherschess.ui.screens.play

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.kit.ChessBluetoothIcon
import com.evglukhov.twobrotherschess.ui.kit.ChessLandingScreen
import com.evglukhov.twobrotherschess.ui.kit.ChessMenuActionButton
import com.evglukhov.twobrotherschess.ui.kit.LobbyIcon
import com.evglukhov.twobrotherschess.ui.kit.LobbySymbol
import com.evglukhov.twobrotherschess.ui.theme.ChessBackground
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme

@Composable
fun PlayScreen(
    onLocalMultiplayerClick: () -> Unit,
    onOnlineMultiplayerClick: () -> Unit,
    onPassAndPlayClick: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ChessLandingScreen(modifier, stringResource(R.string.play_screen_title), onMenuClick) {
        ChessMenuActionButton(
            title = stringResource(R.string.local_multiplayer),
            subtitle = stringResource(R.string.local_multiplayer_subtitle),
            onClick = onLocalMultiplayerClick,
            leadingIcon = { ChessBluetoothIcon(modifier = Modifier.size(40.dp)) },
        )
        ChessMenuActionButton(
            title = stringResource(R.string.online_multiplayer),
            subtitle = stringResource(R.string.online_multiplayer_subtitle),
            onClick = onOnlineMultiplayerClick,
            leadingIcon = {
                LobbySymbol(LobbyIcon.Online, MaterialTheme.colorScheme.primary, Modifier.size(40.dp))
            },
            primary = false,
        )
        ChessMenuActionButton(
            title = stringResource(R.string.pass_and_play),
            subtitle = stringResource(R.string.pass_and_play_subtitle),
            onClick = onPassAndPlayClick,
            leadingIcon = {
                LobbySymbol(LobbyIcon.Board, MaterialTheme.colorScheme.primary, Modifier.size(40.dp))
            },
            primary = false,
        )
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun PlayScreenPreview() {
    TwoBrothersChessTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = ChessBackground) {
            PlayScreen(
                onLocalMultiplayerClick = {},
                onOnlineMultiplayerClick = {},
                onPassAndPlayClick = {},
                onMenuClick = {},
            )
        }
    }
}

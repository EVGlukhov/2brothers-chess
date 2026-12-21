package com.evglukhov.twobrotherschess.ui.screens.play

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.kit.ChessBluetoothIcon
import com.evglukhov.twobrotherschess.ui.kit.ChessHeroArtwork
import com.evglukhov.twobrotherschess.ui.kit.ChessMenuActionButton
import com.evglukhov.twobrotherschess.ui.kit.ChessTopBar
import com.evglukhov.twobrotherschess.ui.theme.ChessBackground
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme

@Composable
fun PlayScreen(
    onLocalMultiplayerClick: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ChessTopBar(
            title = stringResource(R.string.play_screen_title),
            onMenuClick = onMenuClick,
            showMenuIcon = false
        )
        Spacer(Modifier.weight(0.1f))
        ChessHeroArtwork(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
        )
        Spacer(Modifier.weight(0.16f))

        ChessMenuActionButton(
            title = stringResource(R.string.local_multiplayer),
            subtitle = stringResource(R.string.local_multiplayer_subtitle),
            onClick = onLocalMultiplayerClick,
            leadingIcon = {
                ChessBluetoothIcon(modifier = Modifier.fillMaxSize())
            }
        )

        Spacer(Modifier.weight(1f))
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun PlayScreenPreview() {
    TwoBrothersChessTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = ChessBackground) {
        PlayScreen(onLocalMultiplayerClick = {}, onMenuClick = {})
        }
    }
}

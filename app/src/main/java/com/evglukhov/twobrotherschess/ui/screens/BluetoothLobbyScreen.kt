  package com.evglukhov.twobrotherschess.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.components.ChessBodyText
import com.evglukhov.twobrotherschess.ui.components.ChessCard
import com.evglukhov.twobrotherschess.ui.components.ChessPrimaryButton
import com.evglukhov.twobrotherschess.ui.components.ChessScreenTitle
import com.evglukhov.twobrotherschess.ui.components.ChessStatusChip
import com.evglukhov.twobrotherschess.ui.theme.ChessStatusActive
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme

@Composable
fun BluetoothLobbyScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.Start
    ) {
        ChessStatusChip(indicatorColor = ChessStatusActive) {
            Text(stringResource(R.string.bluetooth_on))
        }
        ChessScreenTitle {
            Text(stringResource(R.string.play_together_nearby))
        }
        ChessBodyText {
            Text(stringResource(R.string.bluetooth_nearby_explanation))
        }
        ChessCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.device_visible),
                style = MaterialTheme.typography.titleMedium
            )
            ChessBodyText {
                Text(stringResource(R.string.nearby_players_can_find_game))
            }
        }
        ChessPrimaryButton(onClick = {}, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.create_game))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun BluetoothLobbyScreenPreview() {
    TwoBrothersChessTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            BluetoothLobbyScreen()
        }
    }
}
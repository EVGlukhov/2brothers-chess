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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.evglukhov.twobrotherschess.ui.components.ChessSecondaryButton
import com.evglukhov.twobrotherschess.ui.components.ChessStatusChip
import com.evglukhov.twobrotherschess.ui.theme.ChessStatusActive
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme

@Composable
fun BluetoothLobbyScreen(onBackClick: () -> Unit, modifier: Modifier = Modifier) {
    var isHosting by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.Start
    ) {
        TextButton(onClick = onBackClick) {
            Text(stringResource(R.string.back))
        }
        ChessStatusChip(indicatorColor = ChessStatusActive) {
            Text(stringResource(R.string.bluetooth_on))
        }
        ChessScreenTitle {
            Text(stringResource(R.string.play_together_nearby))
        }
        ChessBodyText {
            Text(stringResource(R.string.bluetooth_nearby_explanation))
        }

        if (!isHosting) {
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.device_visible),
                    style = MaterialTheme.typography.titleMedium
                )
                ChessBodyText {
                    Text(stringResource(R.string.nearby_players_can_find_game))
                }
            }
            ChessPrimaryButton(onClick = {
                isHosting = true
            }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.create_game))
            }
        } else {
            ChessCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.waiting_for_player),
                    style = MaterialTheme.typography.titleMedium
                )
                ChessBodyText {
                    Text(stringResource(R.string.keep_screen_open))
                }
            }
            ChessSecondaryButton(onClick = {
                isHosting = false
            }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.cancel))
            }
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
            BluetoothLobbyScreen(onBackClick = {})
        }
    }
}
package com.evglukhov.twobrotherschess.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.kit.ChessUi
import com.evglukhov.twobrotherschess.ui.kit.ChessLandingScreen
import com.evglukhov.twobrotherschess.ui.theme.ChessBackground
import com.evglukhov.twobrotherschess.ui.theme.ChessMutedText
import com.evglukhov.twobrotherschess.ui.theme.ChessOnBackground
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme

@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    ChessLandingScreen(
        modifier,
        description = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.home_title),
                    style = if (ChessUi.compact) MaterialTheme.typography.displaySmall else MaterialTheme.typography.displayMedium,
                    color = ChessOnBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.home_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = ChessMutedText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    )
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun HomeScreenPreview() {
    TwoBrothersChessTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = ChessBackground) {
            HomeScreen()
        }
    }
}

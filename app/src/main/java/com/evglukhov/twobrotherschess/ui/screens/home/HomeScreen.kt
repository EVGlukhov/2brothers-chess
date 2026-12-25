package com.evglukhov.twobrotherschess.ui.screens.home

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.fillMaxWidth
import com.evglukhov.twobrotherschess.ui.screens.play.PassSave
import com.evglukhov.twobrotherschess.ui.kit.ChessPrimaryButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.kit.ChessLandingScreen
import com.evglukhov.twobrotherschess.ui.theme.ChessBackground
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme

@Composable
fun HomeScreen(modifier: Modifier = Modifier, resume: (() -> Unit)? = null) {
    ChessLandingScreen(modifier = modifier, title = stringResource(R.string.nav_home)) {
        if (resume != null && PassSave(LocalContext.current).available) {
            ChessPrimaryButton(resume, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.game_continue_game))
            }
        }
    }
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

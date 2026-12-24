package com.evglukhov.twobrotherschess.ui.screens.play

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme

@Preview(widthDp = 393, heightDp = 852)
@Composable
private fun PassSetupPreview() {
    PassPreviewBackground { PassAndPlayScreen({}, { _, _ -> }) }
}

@Preview(widthDp = 393, heightDp = 852)
@Composable
private fun PassDevicePreview() {
    PassPreviewBackground { PassDeviceScreen(false, {}, {}) }
}

@Preview(widthDp = 360, showBackground = true, backgroundColor = 0xFF120600)
@Composable
private fun TimeControlPreview() {
    TwoBrothersChessTheme { TimeControlPanel(TimeControl.Blitz, {}, {}) }
}

@Preview(widthDp = 360, showBackground = true, backgroundColor = 0xFF120600)
@Composable
private fun GameOptionsPreview() {
    TwoBrothersChessTheme { GameOptionsPanel(true, {}, {}) }
}

@Composable
private fun PassPreviewBackground(content: @Composable () -> Unit) {
    TwoBrothersChessTheme {
        Box(Modifier.fillMaxSize()) {
            Image(
                painterResource(R.drawable.tbc_app_background),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.FillBounds,
            )
            content()
        }
    }
}

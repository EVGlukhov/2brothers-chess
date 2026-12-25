package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.evglukhov.twobrotherschess.game.GameConfig
import com.evglukhov.twobrotherschess.game.GameSession
import com.evglukhov.twobrotherschess.ui.theme.ChessBackground
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme

@Preview(device = "spec:width=390dp,height=790dp,dpi=160")
@Composable
private fun BoardGamePreview() {
    TwoBrothersChessTheme {
        val game = GameSession.restore(GameConfig("Alex", "Guest"), listOf("e2e4", "e7e5"))
        GameBoardScreen(
            config = game.config, clock = { null }, paused = false, onPause = {},
            profile = com.evglukhov.twobrotherschess.ui.screens.settings.AppPreferences(playerName = "Alex"),
            state = game.state, rotate = true, showMoves = true, showCoordinates = true,
            showLast = true, confirmMoves = false, onMove = {}, onUndo = {}, boardModel = null,
            onBack = {}, modifier = Modifier.background(ChessBackground),
        )
    }
}
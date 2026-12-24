package com.evglukhov.twobrotherschess

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.evglukhov.twobrotherschess.ui.screens.board.ChessBoardScreen
import com.evglukhov.twobrotherschess.ui.screens.board.rememberBoardModel
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme
import io.github.sceneview.ModelLoadState
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BoardSceneTest {
    @get:Rule val compose = createComposeRule()

    @Test fun loadBoardAndSwitchModes() {
        val state = AtomicReference<ModelLoadState>()
        compose.setContent {
            TwoBrothersChessTheme {
                val model = rememberBoardModel()
                SideEffect { state.set(model.state) }
                ChessBoardScreen(
                    onBackClick = {},
                    boardModel = model
                )
            }
        }
        compose.onNodeWithText("2D").assertIsSelected()
        compose.onNodeWithText("3D").performClick()
        compose.waitUntil(30_000) {
            state.get() is ModelLoadState.Ready || state.get() is ModelLoadState.Failed
        }
        assertTrue(state.get() is ModelLoadState.Ready)
        compose.onNodeWithText("3D").assertIsSelected()
        compose.onNodeWithText("2D").performClick().assertIsSelected()
    }
}

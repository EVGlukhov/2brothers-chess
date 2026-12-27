package com.evglukhov.twobrotherschess

import android.graphics.Color
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import com.evglukhov.twobrotherschess.game.GameState
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.evglukhov.twobrotherschess.ui.screens.board.GameBoardScreen
import com.evglukhov.twobrotherschess.game.GameConfig
import com.evglukhov.twobrotherschess.game.GameSession
import com.evglukhov.twobrotherschess.ui.screens.settings.AppPreferences
import com.evglukhov.twobrotherschess.ui.screens.board.rememberBoardModel
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme
import io.github.sceneview.ModelLoadState
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BoardSceneTest {
    @get:Rule val compose = createComposeRule()

    @Test fun animateMovesWithAndWithoutRotation() {
        val config = GameConfig("Alex", "Guest")
        val current = mutableStateOf(GameSession(config).state)
        val previous = mutableStateOf<GameState?>(null)
        val rotate = mutableStateOf(false)
        val loaded = AtomicReference<ModelLoadState>()
        compose.setContent {
            TwoBrothersChessTheme {
                val model = rememberBoardModel()
                SideEffect { loaded.set(model.state) }
                GameBoardScreen(
                    config = config, state = current.value, profile = AppPreferences(),
                    previous = previous.value, onTransitionEnd = { previous.value = null },
                    clock = { null }, paused = false, onPause = {}, rotate = rotate.value,
                    showMoves = true, showCoordinates = true, showLast = true,
                    confirmMoves = false, onMove = {}, onUndo = {}, onBack = {},
                    boardModel = model, startIn3D = true
                )
            }
        }
        compose.waitUntil(30_000) { loaded.get() is ModelLoadState.Ready }
        compose.waitForIdle()
        val moves = listOf("e2e4", "d7d5", "e4d5", "g8f6", "g1f3", "b8c6", "f1c4", "e7e6", "e1g1")
        for (index in moves.indices) {
            val next = GameSession.restore(config, moves.take(index + 1)).state
            compose.mainClock.autoAdvance = false
            compose.runOnUiThread {
                rotate.value = index >= 4
                previous.value = current.value
                current.value = next
            }
            val budget = if (rotate.value) 580L else 260L
            compose.mainClock.advanceTimeUntil(budget) { previous.value == null }
            compose.mainClock.autoAdvance = true
            compose.onNodeWithText("3D").assertIsSelected()
        }
        waitForBoardSurface()
        repeat(2) {
            val previousModel = (loaded.get() as ModelLoadState.Ready).instance
            compose.onNodeWithText("2D").performClick().assertIsSelected()
            compose.waitForIdle()
            compose.onNodeWithText("3D").performClick().assertIsSelected()
            compose.waitUntil(30_000) {
                val ready = loaded.get() as? ModelLoadState.Ready
                ready != null && ready.instance !== previousModel
            }
            waitForBoardSurface()
            compose.onNodeWithText("3D").assertIsSelected()
        }
    }

    private fun waitForBoardSurface() {
        // The overlay can survive without the GLB. Look for sunlit maple across
        // the centre of the board, excluding the controls and the white test background.
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        compose.waitUntil(30_000) {
            val image = automation.takeScreenshot() ?: return@waitUntil false
            try {
                var maple = 0
                for (y in 40 until 60) for (x in 15 until 85) {
                    val pixel = image.getPixel(image.width * x / 100, image.height * y / 100)
                    if (Color.red(pixel) > 160 && Color.green(pixel) > 95 &&
                        Color.red(pixel) - Color.blue(pixel) > 55) maple++
                }
                maple > 100
            } finally {
                image.recycle()
            }
        }
    }

    @Test fun loadBoardAndSwitchModes() {
        val state = AtomicReference<ModelLoadState>()
        val game = GameSession(GameConfig("Alex", "Guest"))
        compose.setContent {
            TwoBrothersChessTheme {
                val model = rememberBoardModel()
                SideEffect { state.set(model.state) }
                GameBoardScreen(
                    config = game.config, state = game.state, profile = AppPreferences(),
                    clock = { null }, paused = false, onPause = {}, rotate = true,
                    showMoves = true, showCoordinates = true, showLast = true,
                    confirmMoves = false, onMove = {}, onUndo = {}, onBack = {},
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

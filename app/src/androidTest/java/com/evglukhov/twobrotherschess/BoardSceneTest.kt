package com.evglukhov.twobrotherschess

import android.graphics.Color
import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.ui.screens.board.SQUARE
import com.google.android.filament.EntityManager
import com.google.android.filament.gltfio.FilamentAsset
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import com.evglukhov.twobrotherschess.game.GameState
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.evglukhov.twobrotherschess.ui.screens.board.GameBoardScreen
import com.evglukhov.twobrotherschess.game.GameConfig
import com.evglukhov.twobrotherschess.game.GameSession
import com.evglukhov.twobrotherschess.ui.screens.settings.AppPreferences
import com.evglukhov.twobrotherschess.ui.screens.settings.Preference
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
        val mode = mutableStateOf(1)
        val loaded = AtomicReference<ModelLoadState>()
        compose.setContent {
            TwoBrothersChessTheme {
                val model = rememberBoardModel()
                SideEffect { loaded.set(model.state) }
                GameBoardScreen(
                    config = config, state = current.value,
                    profile = AppPreferences().updated(Preference.Dimensions, mode.value),
                    previous = previous.value, onTransitionEnd = { previous.value = null },
                    clock = { null }, paused = false, onPause = {}, rotate = rotate.value,
                    showMoves = true, showCoordinates = true, showLast = true,
                    confirmMoves = false, onMove = {}, onUndo = {}, onBack = {},
                    boardModel = model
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
            compose.onNodeWithContentDescription("a3").assertDoesNotExist()
        }
        waitForBoardSurface()
        repeat(2) {
            val previousModel = (loaded.get() as ModelLoadState.Ready).instance
            compose.runOnIdle { mode.value = 0 }
            compose.onNodeWithContentDescription("e3").assertExists()
            compose.waitForIdle()
            compose.runOnIdle { mode.value = 1 }
            compose.waitUntil(30_000) {
                val ready = loaded.get() as? ModelLoadState.Ready
                ready != null && ready.instance !== previousModel
            }
            waitForBoardSurface()
            compose.onNodeWithContentDescription("a3").assertDoesNotExist()
        }
    }

    @Test fun fixedCameraCaptureAfterTransformReordering() {
        val config = GameConfig("Alex", "Guest")
        val moves = listOf("e2e4", "d7d5")
        val current = mutableStateOf(GameSession.restore(config, moves).state)
        val previous = mutableStateOf<GameState?>(null)
        val loaded = AtomicReference<ModelLoadState>()
        compose.setContent {
            TwoBrothersChessTheme {
                val model = rememberBoardModel()
                SideEffect { loaded.set(model.state) }
                GameBoardScreen(
                    config = config, state = current.value,
                    profile = AppPreferences().updated(Preference.Dimensions, 1),
                    previous = previous.value, onTransitionEnd = { previous.value = null },
                    clock = { null }, paused = false, onPause = {}, rotate = false,
                    showMoves = true, showCoordinates = true, showLast = true,
                    confirmMoves = false, onMove = {}, onUndo = {}, onBack = {},
                    boardModel = model, localSide = PlayerColor.WHITE
                )
            }
        }
        compose.waitUntil(30_000) { loaded.get() is ModelLoadState.Ready }
        waitForBoardSurface()
        val asset = compose.runOnIdle { (loaded.get() as ModelLoadState.Ready).instance.asset }
        withReorderedTransforms(asset) { pivot, movingPawn ->
            val tm = compose.runOnIdle { asset.engine.transformManager }
            val identity = FloatArray(16).also { android.opengl.Matrix.setIdentityM(it, 0) }
            fun local(entity: Int) = tm.getTransform(tm.getInstance(entity), FloatArray(16))
            compose.runOnIdle {
                previous.value = current.value
                current.value = GameSession.restore(config, moves + "e4d5").state
            }
            compose.waitUntil(10_000) { previous.value == null }
            compose.runOnIdle {
                assertArrayEquals(identity, local(pivot), .00001f)
                val destination = local(movingPawn)
                assertEquals(-SQUARE / 2, destination[12], .00001f)
                assertEquals(-SQUARE / 2, destination[14], .00001f)
            }
            waitForBoardSurface()
        }
    }

    private fun withReorderedTransforms(asset: FilamentAsset, checkMove: (Int, Int) -> Unit) {
        val entities = EntityManager.get()
        val pivot = entities.create()
        val tm = compose.runOnIdle { asset.engine.transformManager }
        fun local(entity: Int) = tm.getTransform(tm.getInstance(entity), FloatArray(16))
        val (parent, movingPawn) = compose.runOnIdle {
            val pawn = asset.entities.single {
                if (asset.getName(it)?.startsWith("pawn white", ignoreCase = true) != true) return@single false
                val matrix = local(it)
                kotlin.math.abs(matrix[12] - SQUARE / 2) < .001f &&
                    kotlin.math.abs(matrix[14] - SQUARE / 2) < .001f
            }
            val slot = tm.getInstance(pawn)
            val transform = local(pawn)
            val group = tm.getParent(slot)
            // Force compaction without changing the visible pose. The last component
            // (the new board pivot) takes the former slot of the pawn.
            tm.create(pivot, tm.getInstance(tm.getParent(tm.getInstance(group))))
            tm.destroy(pawn)
            tm.create(pawn, tm.getInstance(group), transform)
            tm.setParent(tm.getInstance(group), tm.getInstance(pivot))
            assertEquals(slot, tm.getInstance(pivot))
            group to pawn
        }
        try {
            checkMove(pivot, movingPawn)
        } finally {
            compose.runOnIdle {
                tm.setParent(tm.getInstance(parent), tm.getInstance(tm.getParent(tm.getInstance(pivot))))
                tm.destroy(pivot)
                entities.destroy(pivot)
            }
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

    @Test fun passAndPlayFollowsBoardPreferenceWithoutSelector() {
        val mode = mutableStateOf(0)
        val state = AtomicReference<ModelLoadState>()
        val game = GameSession(GameConfig("Alex", "Guest"))
        compose.setContent {
            TwoBrothersChessTheme {
                val model = rememberBoardModel()
                SideEffect { state.set(model.state) }
                GameBoardScreen(
                    config = game.config, state = game.state,
                    profile = AppPreferences().updated(Preference.Dimensions, mode.value),
                    clock = { null }, paused = false, onPause = {}, rotate = true,
                    showMoves = true, showCoordinates = true, showLast = true,
                    confirmMoves = false, onMove = {}, onUndo = {}, onBack = {},
                    boardModel = model
                )
            }
        }
        compose.onNodeWithText("2D").assertDoesNotExist()
        compose.onNodeWithText("3D").assertDoesNotExist()
        compose.onNodeWithContentDescription("a3").assertExists()
        compose.runOnIdle { mode.value = 1 }
        compose.waitUntil(30_000) { state.get() is ModelLoadState.Ready }
        compose.onNodeWithContentDescription("a3").assertDoesNotExist()
        waitForBoardSurface()
        compose.runOnIdle { mode.value = 0 }
        compose.onNodeWithContentDescription("a3").assertExists()
    }
}

package com.evglukhov.twobrotherschess

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.evglukhov.twobrotherschess.ui.screens.findgame.GameRadar
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class GameRadarTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun sweepMovesOnlyDuringScan() {
        val scanning = mutableStateOf(true)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            Box(Modifier.testTag("radar")) { GameRadar(scanning.value) }
        }
        fun frame() = compose.onNodeWithTag("radar").captureToImage().asAndroidBitmap()
        compose.mainClock.advanceTimeBy(100)
        val start = frame()
        compose.mainClock.advanceTimeBy(700)
        assertFalse(start.sameAs(frame()))

        compose.runOnIdle { scanning.value = false }
        compose.mainClock.advanceTimeBy(100)
        val stopped = frame()
        compose.mainClock.advanceTimeBy(700)
        assertTrue(stopped.sameAs(frame()))
    }
}

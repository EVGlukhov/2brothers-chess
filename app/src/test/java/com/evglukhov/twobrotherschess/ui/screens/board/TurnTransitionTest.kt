package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.runtime.MonotonicFrameClock
import com.evglukhov.twobrotherschess.game.GameConfig
import com.evglukhov.twobrotherschess.game.GameSession
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class TurnTransitionTest {
    @Test fun sceneUsesCurrentSampleEvenWhenFramesAreSkipped() {
        val config = GameConfig("Alex", "Guest")
        val turn = TurnTransition(
            GameSession(config).state,
            GameSession.restore(config, listOf("e2e4")).state,
            rotate = true
        )
        val times = listOf(0L, 80L, 325L, 520L).iterator()
        val clock = object : MonotonicFrameClock {
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R =
                onFrame(times.next() * 1_000_000L)
        }
        val samples = mutableListOf<Pair<Boolean, Float>>()
        turn.onSceneFrame = { samples.add(turn.moving to turn.cameraProgress) }
        runBlocking(clock) { turn.play() }

        assertEquals(listOf(true to 0f, true to 0f, false to .5f, false to 1f), samples)
    }
}

package com.evglukhov.twobrotherschess

import com.evglukhov.twobrotherschess.data.bluetooth.GamePhase
import com.evglukhov.twobrotherschess.data.bluetooth.runGameStart
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.PipedInputStream
import java.io.PipedOutputStream
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource
import com.evglukhov.twobrotherschess.data.bluetooth.GameTick
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameStartTest {
    @Test(timeout = 10_000)
    fun bothPeersCountDownAndStartTogether() = runBlocking {
        val hostInput = PipedInputStream()
        val guestInput = PipedInputStream()
        val hostOutput = PipedOutputStream(guestInput)
        val guestOutput = PipedOutputStream(hostInput)
        val host = mutableListOf<GamePhase>()
        val guest = mutableListOf<GamePhase>()
        val hostTimes = mutableListOf<Long>()
        val guestTimes = mutableListOf<Long>()
        val hostJob = launch(Dispatchers.Default) {
            runGameStart(hostInput, hostOutput) {
                host.add(it.phase)
                hostTimes.add(System.nanoTime())
                // Simulate a slow first render on just one phone.
                if (it.phase == GamePhase.Three) Thread.sleep(350)
            }
        }
        val guestJob = launch(Dispatchers.Default) {
            runGameStart(guestInput, guestOutput) {
                guest.add(it.phase)
                guestTimes.add(System.nanoTime())
            }
        }
        hostJob.join()
        guestJob.join()
        val expected = listOf(GamePhase.Three, GamePhase.Two, GamePhase.One, GamePhase.Start, GamePhase.Playing)
        assertEquals(expected, host)
        assertEquals(expected, guest)
        for (i in expected.indices) {
            val skewMs = kotlin.math.abs(hostTimes[i] - guestTimes[i]) / 1_000_000
            assertTrue("${expected[i]} differed by $skewMs ms", skewMs < 250)
        }
    }

    @Test
    fun resumedRingReflectsElapsedTime() {
        val clock = TestTimeSource()
        val tick = GameTick(GamePhase.Two, clock.markNow())
        clock += 600.milliseconds
        assertEquals(0.6f, tick.progress(), 0.001f)
        clock += 800.milliseconds
        assertEquals(1f, tick.progress(), 0.001f)
    }

    @Test
    fun disconnectDuringStartBannerNeverOpensBoard() = runBlocking {
        val phases = mutableListOf<GamePhase>()
        val output = ByteArrayOutputStream()
        val failure = runCatching {
            runGameStart(ByteArrayInputStream(byteArrayOf(1, 2)), output) { phases.add(it.phase) }
        }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertEquals(listOf(GamePhase.Three, GamePhase.Two, GamePhase.One, GamePhase.Start), phases)
        assertEquals(listOf<Byte>(1, 2, 3), output.toByteArray().toList())
    }

    @Test
    fun disconnectBeforeReadyOrBeforeStartNeverOpensBoard() = runBlocking {
        for (incoming in listOf(byteArrayOf(), byteArrayOf(1))) {
            val phases = mutableListOf<GamePhase>()
            val failure = runCatching {
                runGameStart(ByteArrayInputStream(incoming), ByteArrayOutputStream()) { phases.add(it.phase) }
            }.exceptionOrNull()
            assertTrue(failure is IOException)
            assertEquals(
                if (incoming.isEmpty()) emptyList() else listOf(GamePhase.Three, GamePhase.Two, GamePhase.One),
                phases,
            )
        }
    }
}

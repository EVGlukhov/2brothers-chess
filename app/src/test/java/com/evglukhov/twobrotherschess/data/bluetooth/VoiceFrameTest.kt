package com.evglukhov.twobrotherschess.data.bluetooth

import org.junit.Assert.*
import org.junit.Test
import java.io.*
import java.util.UUID
import kotlin.math.abs

class VoiceFrameTest {
    private val packet = ByteArray(VoiceFrame.SIZE)
    private val result = ShortArray(VoiceFrame.SAMPLES)
    private val samples = ShortArray(VoiceFrame.SAMPLES) { (it * 209 - 32768).toShort() }

    @Test fun codecPreservesSpeechRangeAndFrameBoundaries() {
        VoiceFrame.encode(samples, packet, false, true)
        val input = DataInputStream((packet + packet).inputStream())
        repeat(2) {
            assertEquals(2, VoiceFrame.read(input, packet, result))
            for (i in samples.indices) assertTrue(abs(samples[i] - result[i]) <= 650)
        }
        assertEquals(0, input.available())
    }

    @Test fun muteOverwritesEverySampleAndReceiverEnforcesIt() {
        VoiceFrame.encode(samples, packet, true, true)
        assertTrue(packet.drop(1).all { it == (-1).toByte() })
        packet[2] = 0
        assertEquals(3, VoiceFrame.read(DataInputStream(packet.inputStream()), packet, result))
        assertArrayEquals(ShortArray(VoiceFrame.SAMPLES), result)
    }

    @Test fun malformedFramesAreRejected() {
        for (frame in listOf(packet.copyOf(15), packet.clone().apply { this[0] = 4 })) {
            assertThrows(IOException::class.java) {
                VoiceFrame.read(DataInputStream(frame.inputStream()), packet, result)
            }
        }
    }

    @Test fun voiceServiceIsUniquePerGameAndSeparateFromRecovery() {
        val game = UUID.randomUUID()
        assertNotEquals(game, VoiceFrame.service(game))
        assertEquals(VoiceFrame.service(game), VoiceFrame.service(game))
        assertNotEquals(VoiceFrame.service(UUID.randomUUID()), VoiceFrame.service(game))
    }
}

package com.evglukhov.twobrotherschess.data.bluetooth

import org.junit.Assert.*
import org.junit.Test
import java.io.*
import com.evglukhov.twobrotherschess.data.voice.VoiceFrame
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
            input.readFully(packet)
            assertEquals(2, VoiceFrame.decode(packet, result))
            for (i in samples.indices) assertTrue(abs(samples[i] - result[i]) <= 650)
        }
        assertEquals(0, input.available())
    }

    @Test fun muteOverwritesEverySampleAndReceiverEnforcesIt() {
        VoiceFrame.encode(samples, packet, true, true)
        assertTrue(packet.drop(1).all { it == (-1).toByte() })
        packet[2] = 0
        assertEquals(3, VoiceFrame.decode(packet, result))
        assertArrayEquals(ShortArray(VoiceFrame.SAMPLES), result)
    }

    @Test fun legacyPacketLayoutIsPreserved() {
        val pcm = ShortArray(VoiceFrame.SAMPLES)
        pcm[0] = Short.MIN_VALUE
        pcm[1] = Short.MAX_VALUE
        VoiceFrame.encode(pcm, packet, muted = false, deafened = true)
        val expected = ByteArray(321) { -1 }
        expected[0] = 2
        expected[1] = 0
        expected[2] = Byte.MIN_VALUE
        assertArrayEquals(expected, packet)
    }

    @Test fun malformedFramesAreRejected() {
        for (frame in listOf(packet.copyOf(15), packet.copyOf(packet.size + 1), packet.clone().apply { this[0] = 4 })) {
            assertThrows(IOException::class.java) {
                VoiceFrame.decode(frame, result)
            }
        }
    }

    @Test fun voiceServiceIsUniquePerGameAndSeparateFromRecovery() {
        val game = UUID.randomUUID()
        assertNotEquals(game, voiceService(game))
        assertEquals(voiceService(game), voiceService(game))
        assertNotEquals(voiceService(UUID.randomUUID()), voiceService(game))
    }
}

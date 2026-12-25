package com.evglukhov.twobrotherschess.data.bluetooth

import java.io.DataInputStream
import java.io.IOException
import java.util.UUID
import kotlin.math.abs

// One flag byte followed by 20 ms of mono G.711 μ-law samples at 16 kHz.
internal object VoiceFrame {
    const val RATE = 16000
    const val SAMPLES = RATE / 50
    const val SIZE = SAMPLES + 1
    fun service(game: UUID) = UUID.nameUUIDFromBytes("tbc-voice-v1/$game".toByteArray())

    fun encode(pcm: ShortArray, packet: ByteArray, muted: Boolean, deafened: Boolean) {
        packet[0] = ((if (muted) 1 else 0) or (if (deafened) 2 else 0)).toByte()
        for (i in 0 until SAMPLES) {
            val sample = if (muted) 0 else pcm[i].toInt()
            val magnitude = abs(sample).coerceAtMost(32635) + 132
            val exponent = 24 - magnitude.countLeadingZeroBits()
            val mantissa = (magnitude shr (exponent + 3)) and 15
            val sign = if (sample < 0) 128 else 0
            packet[i + 1] = (sign or (exponent shl 4) or mantissa).inv().toByte()
        }
    }

    fun read(input: DataInputStream, packet: ByteArray, pcm: ShortArray): Int {
        input.readFully(packet)
        val flags = packet[0].toInt()
        if (flags !in 0..3) throw IOException("Invalid voice frame")
        for (i in 0 until SAMPLES) {
            val code = packet[i + 1].toInt().inv()
            val magnitude = (((code and 15) * 8 + 132) shl ((code shr 4) and 7)) - 132
            pcm[i] = when {
                flags and 1 != 0 -> 0
                code and 128 != 0 -> -magnitude
                else -> magnitude
            }.toShort()
        }
        return flags
    }
}

package com.evglukhov.twobrotherschess.data.bluetooth

import kotlin.math.abs
import kotlin.math.roundToInt

internal data class VoiceOptions(
    val push: Boolean = false,
    val noise: Boolean = true,
    val echo: Boolean = true,
    val gain: Int = 80,
    val volume: Int = 90,
    val sensitivity: Int = 60,
    val inputType: Int = 0,
    val rememberOutput: Boolean = true,
)

/** Keep the gate open across short gaps between syllables (12 x 20 ms). */
internal class SpeechGate {
    private var hold = 0

    fun process(samples: ShortArray, options: VoiceOptions) {
        val scale = options.gain / 80f
        var peak = 0
        for (i in samples.indices) {
            val value = (samples[i] * scale).roundToInt().coerceIn(-32768, 32767)
            peak = maxOf(peak, abs(value))
            samples[i] = value.toShort()
        }
        val threshold = 100 - options.sensitivity
        if (options.push || peak >= threshold * threshold / 5) hold = 12
        else if (hold > 0) hold--
        else samples.fill(0)
    }
}

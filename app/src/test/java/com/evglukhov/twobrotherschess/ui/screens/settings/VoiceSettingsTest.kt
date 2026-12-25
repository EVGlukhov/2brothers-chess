package com.evglukhov.twobrotherschess.ui.screens.settings

import com.evglukhov.twobrotherschess.data.bluetooth.SpeechGate
import org.junit.Assert.*
import org.junit.Test

class VoiceSettingsTest {
    @Test fun defaultsRequireOptInAndInvalidValuesFallBack() {
        val prefs = AppPreferences.read(mapOf("VoiceAutoJoin" to 3, "VoiceLevel" to 101))
        assertEquals(0, prefs[Preference.VoiceAutoJoin])
        assertEquals(90, prefs.voiceOptions().volume)
        assertFalse(prefs.voiceOptions().push)
    }

    @Test fun gateAndGainRespondToStoredSettings() {
        val settings = AppPreferences.read(mapOf("Sensitivity" to 0, "MicLevel" to 40))
        val pcm = shortArrayOf(100, -100)
        SpeechGate().process(pcm, settings.voiceOptions())
        assertArrayEquals(shortArrayOf(0, 0), pcm)
        val held = shortArrayOf(100, -100)
        SpeechGate().process(held, settings.updated(Preference.PushToTalk, 1).voiceOptions())
        assertArrayEquals(shortArrayOf(50, -50), held)
    }
}

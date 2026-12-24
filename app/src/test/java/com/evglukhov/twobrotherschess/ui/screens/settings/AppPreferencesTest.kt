package com.evglukhov.twobrotherschess.ui.screens.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class AppPreferencesTest {
    @Test fun invalidValuesFallBackIndividually() {
        val prefs = AppPreferences.read(mapOf("Language" to 12, "Volume" to -1,
            "Animation" to "slow", "Sound" to 0, "Unused" to 1))
        assertEquals(0, prefs[Preference.Language])
        assertEquals(80, prefs[Preference.Volume])
        assertEquals(2, prefs[Preference.Animation])
        assertEquals(0, prefs[Preference.Sound])
    }

    @Test fun systemThemeRestoresManualChoiceAfterReload() {
        val light = AppPreferences().updated(Preference.Theme, 1)
        val system = light.toggleSystemTheme()
        assertEquals(2, system[Preference.Theme])
        val restored = AppPreferences.read(Preference.entries.associate { it.name to system[it] })
        assertEquals(1, restored.toggleSystemTheme()[Preference.Theme])
    }

    @Test fun draftDoesNotChangeOriginalSelection() {
        val saved = AppPreferences()
        val draft = saved.updated(Preference.PieceSet, 2).updated(Preference.Minutes, 30)
        assertEquals(0, saved[Preference.PieceSet])
        assertEquals(2, draft[Preference.PieceSet])
        assertEquals(30, draft[Preference.Minutes])
    }
}
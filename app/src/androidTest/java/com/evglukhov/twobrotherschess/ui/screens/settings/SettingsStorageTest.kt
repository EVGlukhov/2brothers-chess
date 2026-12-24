package com.evglukhov.twobrotherschess.ui.screens.settings

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsStorageTest {
    @Test fun savedChoicesCanBeReadAgain() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = "test_settings"
        val storage = context.getSharedPreferences(file, Context.MODE_PRIVATE)
        try {
            var prefs = AppPreferences(playerName = "Игрок")
            for (key in Preference.entries) prefs = prefs.updated(key, key.allowed.last)
            prefs.save(storage)
            val read = AppPreferences.read(storage.all)
            assertEquals("Игрок", read.playerName)
            for (key in Preference.entries) assertEquals(key.name, prefs[key], read[key])
        } finally {
            context.deleteSharedPreferences(file)
        }
    }
}
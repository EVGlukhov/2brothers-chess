package com.evglukhov.twobrotherschess.ui.screens.settings

import org.junit.Assert.*
import org.junit.Test

class AvatarTest {
    @Test fun missingOrBlankNameDefaultsToChessPlayer() {
        assertEquals("Chess Player", AppPreferences().playerName)
        assertEquals("CP", initials(AppPreferences.read(emptyMap<String, Any>()).playerName))
        assertEquals("Chess Player", AppPreferences.read(mapOf("player_name" to "  ")).playerName)
        assertEquals("Alex", AppPreferences.read(mapOf("player_name" to "Alex")).playerName)
    }

    @Test fun initialsUseFirstAndLastWordsOnly() {
        assertEquals("A", initials("Alex"))
        assertEquals("AG", initials("Alex Glukhov"))
        assertEquals("AG", initials("  alex  middle  other\tglukhov "))
        assertEquals("ЕГ", initials("евгений\u00a0глухов"))
        assertEquals("", initials(" \t "))
        assertEquals("SS", initials("sam sam"))
        assertEquals("ßG", initials("ßeta Glukhov"))
    }

    @Test fun defaultAvatarIsLettersAndNameLimitDoesNotSplitSurrogates() {
        assertEquals(INITIALS, AppPreferences.read(emptyMap<String, Any>())[Preference.Avatar])
        val name = "a".repeat(19) + "😀"
        assertEquals(name, (name + "x").takePlayerName())
        assertEquals(INITIALS, AppPreferences.read(mapOf("Avatar" to 300))[Preference.Avatar])
    }

    @Test fun oldImplicitKingBecomesInitialsButNewExplicitKingIsKept() {
        assertEquals(INITIALS, AppPreferences.read(mapOf("Avatar" to 0))[Preference.Avatar])
        val selected = AppPreferences.read(mapOf("Avatar" to 0, "profile_avatar_set" to true))
        assertEquals(0, selected[Preference.Avatar])
    }

    @Test fun photoSelectionAndCropSurviveReload() {
        val photo = ProfilePhoto("2db92f9e-6642-4c3a-877f-4dc110e999a2", "my|avatar.png", 1800, 2f, .25f, .75f)
        val prefs = AppPreferences.read(mapOf("Avatar" to CUSTOM_PHOTO, "profile_photo" to photo.encode()))
        assertEquals(photo, prefs.photo)
        assertEquals(CUSTOM_PHOTO, prefs[Preference.Avatar])
        assertNull(ProfilePhoto.decode("../outside|10|1|0|0|invalid.jpg"))
        assertNull(ProfilePhoto.decode(photo.copy(zoom = Float.NaN).encode()))
    }

    @Test fun cropStaysInsidePhotoAtExtremeZoomAndPan() {
        val photo = ProfilePhoto("", "", 10)
        assertEquals(Triple(100, 0, 200), photo.crop(400, 200))
        val zoomed = photo.transform(400, 200, 0f, 0f, 10f)
        assertEquals(Triple(180, 80, 40), zoomed.crop(400, 200))
        assertEquals(Triple(0, 160, 40), zoomed.transform(400, 200, 8f, -8f, 1f).crop(400, 200))
        assertEquals(Triple(0, 100, 200), photo.crop(200, 400))
    }
}
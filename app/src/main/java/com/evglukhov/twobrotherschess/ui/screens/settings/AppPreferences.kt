package com.evglukhov.twobrotherschess.ui.screens.settings

import android.content.SharedPreferences
import androidx.core.content.edit

// Stored keys and choice order are stable across translations.
internal enum class Preference(val initial: Int = 0, val allowed: IntRange = 0..1) {
    Language(0, 0..4), Theme(0, 0..2), ManualTheme,
    Invitations(1), Turn(1), Results(1), Achievements, News,
    AutoRotate(1), BoardStyle(0, 0..5), Dimensions, BoardAngle(1, 0..2), PieceSet(0, 0..2), PieceColor,
    Orientation, Confirm, Legal(1), Coordinates(1), Highlight(1), Animation(2, 0..3),
    VoiceEnabled(1), PushToTalk, NoiseFilter(1), EchoFilter(1), VoiceAutoJoin,
    MicLevel(80, 0..100), VoiceLevel(90, 0..100), Sensitivity(60, 0..100),
    VoicePlacement(0, 0..3), RememberOutput(1), InputType(0, 0..255),
    Sound(1), Vibration(1), Volume(80, 0..100),
    Time(0, 0..4), Minutes(15, 1..180), Increment(0, 0..60), GameType(0, 0..2),
    Avatar(INITIALS, INITIALS..CUSTOM_PHOTO), ShowRating(1), Online(1), Sync, Autosave(1), Usage,
}

internal data class AppPreferences(
    private val values: Map<Preference, Int> = emptyMap(),
    val playerName: String = DEFAULT_PLAYER_NAME,
    val photo: ProfilePhoto? = null,
) : java.io.Serializable {
    operator fun get(key: Preference): Int = values[key] ?: key.initial

    fun updated(key: Preference, value: Int): AppPreferences {
        require(value in key.allowed)
        val changes = if (key == Preference.Theme && value != 2) {
            mapOf(Preference.ManualTheme to value, key to value)
        } else mapOf(key to value)
        return copy(values = values + changes)
    }

    fun save(storage: SharedPreferences) {
        storage.edit {
            values.forEach { (key, value) -> putInt(key.name, value) }
            putBoolean(AVATAR_SET, true)
            putString(NAME, playerName)
            putString(PHOTO, photo?.encode())
        }
    }

    companion object {
        const val FILE = "app_settings"
        const val DEFAULT_PLAYER_NAME = "Chess Player"
        private const val NAME = "player_name"
        private const val PHOTO = "profile_photo"
        private const val AVATAR_SET = "profile_avatar_set"

        fun read(entries: Map<String, *>): AppPreferences {
            val values = Preference.entries.associateWith { key ->
                val stored = entries[key.name] as? Int
                // The original picker wrote a default king even without a selection.
                if (key == Preference.Avatar && stored == 0 && entries[AVATAR_SET] != true) INITIALS
                else stored?.takeIf { it in key.allowed } ?: key.initial
            }
            val name = (entries[NAME] as? String).orEmpty().takePlayerName().ifBlank { DEFAULT_PLAYER_NAME }
            val photo = ProfilePhoto.decode(entries[PHOTO] as? String)
            return AppPreferences(values, name, photo)
        }
    }
}
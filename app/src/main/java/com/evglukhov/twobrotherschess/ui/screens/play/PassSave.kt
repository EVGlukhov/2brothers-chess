package com.evglukhov.twobrotherschess.ui.screens.play

import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.SavedStateHandle
import com.evglukhov.twobrotherschess.game.GameConfig

internal class PassSave(context: Context) {
    private val storage = context.applicationContext.getSharedPreferences("pass_game_v1", Context.MODE_PRIVATE)
    val available get() = storage.contains("moves")

    fun clear() = storage.edit { clear() }

    fun write(config: GameConfig, rotate: Boolean, swapped: Boolean, moves: List<String>, clock: LongArray?) {
        storage.edit {
            putString("white", config.white)
            putString("black", config.black)
            putInt("minutes", config.minutesPerPlayer ?: 0)
            putBoolean("rotate", rotate)
            putBoolean("swapped", swapped)
            putString("moves", moves.joinToString(" "))
            putString("clock", clock?.joinToString(","))
        }
    }

    fun restore(saved: SavedStateHandle) {
        if (!available) return
        saved["white"] = storage.getString("white", null)
        saved["black"] = storage.getString("black", null)
        saved["minutes"] = storage.getInt("minutes", 0).toString()
        saved["rotate"] = storage.getBoolean("rotate", false).toString()
        saved["swapped"] = storage.getBoolean("swapped", false)
        val moves = storage.getString("moves", null).orEmpty().split(' ').filter { it.isNotEmpty() }
        saved["moves"] = ArrayList(moves)
        storage.getString("clock", null)?.let { data ->
            saved["clock"] = data.split(',').map(String::toLong).toLongArray()
        }
    }
}

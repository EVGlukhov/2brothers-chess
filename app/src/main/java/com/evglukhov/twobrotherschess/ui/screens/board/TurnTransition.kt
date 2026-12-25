package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import com.evglukhov.twobrotherschess.game.GameState
import kotlin.math.abs

/** A single timeline for the pieces, camera, cards and input gate. */
internal class TurnTransition(val before: GameState, after: GameState, val rotate: Boolean) {
    private val elapsed = Animatable(0f)
    val milliseconds get() = elapsed.value
    val move get() = phase(0, 200)
    val swap get() = phase(350, 400)
    val moving get() = milliseconds < 200
    val last = after.moves.last()
    val destinations = buildMap {
        put(last.from, last.to)
        val rank = last.from[1]
        if (before.position.pieces[last.from]?.lowercaseChar() == 'k' &&
            abs(last.from[0] - last.to[0]) == 2) {
            if (last.to[0] == 'g') put("h$rank", "f$rank") else put("a$rank", "d$rank")
        }
    }

    private fun phase(start: Int, duration: Int) =
        FastOutSlowInEasing.transform(((milliseconds - start) / duration).coerceIn(0f, 1f))

    fun brightness(threeD: Boolean): Float {
        val dim = phase(200, 150) - phase(750, 150)
        val fade = if (rotate && !threeD) phase(350, 200) - phase(550, 200) else 0f
        return (1f - .24f * dim) * (1f - fade)
    }

    suspend fun play() {
        elapsed.animateTo(900f, tween(900, easing = LinearEasing))
    }
}

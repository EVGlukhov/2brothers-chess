package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import com.evglukhov.twobrotherschess.game.GameState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import com.evglukhov.twobrotherschess.game.MOVE_WINDOW_MS
import kotlin.math.abs

/** A single timeline for the pieces, camera, cards and input gate. */
internal class TurnTransition(val before: GameState, after: GameState, val rotate: Boolean) {
    private val elapsed = Animatable(0f)
    private val milliseconds get() = elapsed.value
    val move get() = phase(0, 150)
    val swap get() = if (rotate) phase(150, 300) else phase(60, 120)
    val moving by derivedStateOf { milliseconds < 150 }
    val beforeFlip by derivedStateOf { rotate && milliseconds < 300 }
    val duration = if (rotate) 500 else MOVE_WINDOW_MS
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

    // Symmetric easing limits peak camera speed during the half turn.
    val cameraProgress: Float
        get() {
            val t = ((milliseconds - 150f) / 350f).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }

    fun brightness(threeD: Boolean): Float {
        if (!rotate || threeD) return 1f
        val dim = phase(100, 50) - phase(450, 50)
        val fade = phase(150, 150) - phase(300, 150)
        return (1f - .24f * dim) * (1f - fade)
    }

    // Updated on the Compose UI thread, immediately after each animation sample.
    var onSceneFrame: (() -> Unit)? = null

    suspend fun play() {
        elapsed.animateTo(duration.toFloat(), tween(duration, easing = LinearEasing)) {
            onSceneFrame?.invoke()
        }
    }
}

package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

internal class GameExit {
    var action by mutableStateOf<(suspend () -> Unit)?>(null)
        private set

    val exiting get() = action != null

    fun request(block: suspend () -> Unit) {
        if (!exiting) action = block
    }
}

@Composable
internal fun rememberGameExit(game: Any): GameExit {
    val exit = remember(game) { GameExit() }
    // Apply the composition that removes dialog windows before leaving the route.
    exit.action?.let { action ->
        LaunchedEffect(exit) { action() }
    }
    return exit
}

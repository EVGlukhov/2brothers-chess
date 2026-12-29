package com.evglukhov.twobrotherschess.ui.screens.board

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameExitTest {
    @Test
    fun firstExitWinsUntilScreenIsDisposed() = runBlocking {
        val exit = GameExit()
        val events = mutableListOf<String>()
        exit.request { events.add("save") }
        val first = exit.action
        assertTrue(exit.exiting)
        assertTrue(events.isEmpty())
        exit.request { events.add("discard") }
        checkNotNull(exit.action).invoke()
        exit.request { events.add("back") }
        assertEquals(first, exit.action)
        assertEquals(listOf("save"), events)
    }
}

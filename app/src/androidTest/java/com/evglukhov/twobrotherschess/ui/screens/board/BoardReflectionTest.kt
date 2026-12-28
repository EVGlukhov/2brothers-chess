package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.core.graphics.createBitmap
import io.github.sceneview.math.Position
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardReflectionTest {
    @Test
    fun cachedReflectionsMatchFreshDrawAfterCaptureAndPromotion() {
        val renderer = ReflectionRenderer()
        val actual = createBitmap(256, 256)
        val expected = createBitmap(256, 256)
        val pieces = linkedMapOf("a7" to 'P', "b8" to 'r', "c8" to 'b', "c7" to 'K')
        val eyes = listOf(Position(0f, .8f, 1f), Position(1f, .6f, 0f))
        for (eye in eyes) renderer.draw(pieces, eye, actual)
        pieces.remove("a7")
        pieces["b8"] = 'Q'
        for (eye in eyes) {
            renderer.draw(pieces, eye, actual)
            ReflectionRenderer().draw(pieces, eye, expected)
            assertTrue(expected.sameAs(actual))
        }
    }
}

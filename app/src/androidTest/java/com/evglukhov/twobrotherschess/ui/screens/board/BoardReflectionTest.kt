package com.evglukhov.twobrotherschess.ui.screens.board

import android.graphics.Canvas
import androidx.core.graphics.createBitmap
import io.github.sceneview.math.Position
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardReflectionTest {
    @Test
    fun castlingMovesBothShadowsTogether() {
        val pieces = mapOf("e1" to 'K', "h1" to 'R', "e8" to 'k')
        val move = mapOf("e1" to "g1", "h1" to "f1")
        val shadows = BoardShadows()
        val actual = createBitmap(256, 256)
        val expected = createBitmap(256, 256)
        val frames = listOf(Triple(0f, "e1", "h1"), Triple(.5f, "f1", "g1"), Triple(1f, "g1", "f1"))
        for ((progress, king, rook) in frames) {
            actual.eraseColor(0)
            expected.eraseColor(0)
            shadows.draw(Canvas(actual), pieces, SurfaceMotion(move, progress))
            BoardShadows().draw(Canvas(expected), mapOf("e8" to 'k', king to 'K', rook to 'R'), null)
            assertTrue(expected.sameAs(actual))
        }
    }

    @Test
    fun capturedShadowIsRemovedWhenTheMoveLands() {
        val shadows = BoardShadows()
        val actual = createBitmap(256, 256)
        val before = mapOf("a1" to 'R', "a7" to 'p')
        shadows.draw(Canvas(actual), before, SurfaceMotion(mapOf("a1" to "a7"), .5f))
        val expected = createBitmap(256, 256)
        BoardShadows().draw(Canvas(expected), mapOf("a7" to 'p', "a4" to 'R'), null)
        assertTrue(expected.sameAs(actual))
        actual.eraseColor(0)
        expected.eraseColor(0)
        val after = mapOf("a7" to 'R')
        shadows.draw(Canvas(actual), after, null)
        BoardShadows().draw(Canvas(expected), after, null)
        assertTrue(expected.sameAs(actual))
    }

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

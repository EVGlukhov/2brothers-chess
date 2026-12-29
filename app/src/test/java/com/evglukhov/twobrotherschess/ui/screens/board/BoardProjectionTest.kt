package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.evglukhov.twobrotherschess.ui.screens.settings.AppPreferences
import com.evglukhov.twobrotherschess.ui.screens.settings.Preference
import org.junit.Assert.*
import org.junit.Test

class BoardProjectionTest {
    @Test fun trimmingTransparentRowsPreservesBoardScaleAndCenter() {
        for (size in listOf(IntSize(720, 1011), IntSize(721, 1200), IntSize(720, 800), IntSize(900, 600))) {
            val height = boardViewportHeight(size)
            assertTrue(height in 1..size.height)
            assertEquals(0, (size.height - height) % 2)
            for (angle in 0..2) for (labels in listOf(false, true)) {
                val camera = BoardCamera(angle)
                val before = camera.lens(size, labels) * size.height
                val after = camera.lens(IntSize(size.width, height), labels) * height
                assertEquals(before, after, 1e-8)
            }
        }
        assertEquals(801, boardViewportHeight(IntSize(720, 1011)))
        assertEquals(600, boardViewportHeight(IntSize(900, 600)))
    }

    @Test fun projectedCellCentersFollowBothOrientations() {
        for (perspective in listOf(1f, 4f, 8f)) {
            val edges = (0..8).map { RankEdge(90 - it * perspective, 350 + it * perspective,
                40 + it * 15f + it * it * perspective / 3) }
            for (flipped in listOf(false, true)) {
                val board = BoardProjection(edges, flipped)
                for (row in 0..7) for (column in 0..7) {
                    val point = (edges[row].point(column) + edges[row + 1].point(column + 1)) / 2f
                    assertEquals(squareAt(row, column, flipped), board.square(point))
                }
                assertNull(board.square(Offset.Zero))
                assertNull(board.square(Offset(30f, 41f)))
                assertNull(board.square(Offset(220f, edges.last().y)))
            }
        }
    }

    @Test fun savedViewIsCompatibleWithPreviousPreferences() {
        val old = AppPreferences.read(mapOf("Dimensions" to 1))
        assertEquals(1, old[Preference.Dimensions])
        assertEquals(1, old[Preference.BoardAngle])
        val invalid = AppPreferences.read(mapOf("Dimensions" to 2, "BoardAngle" to -1))
        assertEquals(0, invalid[Preference.Dimensions])
        assertEquals(1, invalid[Preference.BoardAngle])
    }

    @Test fun meshNamesPreservePieceTypeAndColor() {
        assertEquals('P', meshSymbol("pawn white 5_glb"))
        assertEquals('b', meshSymbol("Bishop black 1_glb"))
        assertEquals('K', meshSymbol("king white_glb"))
        assertNull(meshSymbol("Square_A1_glb"))
        assertNull(meshSymbol("Rank 1 | left"))
    }
}
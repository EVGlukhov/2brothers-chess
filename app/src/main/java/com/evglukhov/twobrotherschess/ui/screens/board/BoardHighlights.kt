package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.core.graphics.createBitmap
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import com.evglukhov.twobrotherschess.chess.PlayerColor
import io.github.sceneview.SceneScope
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Size

// Local dimensions of chess_start_position.glb, before ModelNode scales the board.
internal const val SQUARE = 0.0672f
internal const val SURFACE = 0.043f
private const val TILE_PX = 128
private const val HALO_PX = 24
private const val SLOTS_OCCUPIED = 3
private const val SLOTS_TARGET = 8
private const val LAST_FILL = 0x38FFAA00
private const val LAST_GLOW = 0xA6FF9800.toInt()
private const val LAST_STROKE = 14f
private const val LAST_BLUR = 10f
private const val LAST_EDGE = 0xE6FFC400.toInt()
private const val LAST_EDGE_STROKE = 5f
private const val CHECK_FILL = 0x3DFF4830
private const val TARGET_DOT = .16f

// Keep common move markers alive between taps. Longer sliding moves can add overflow slots.
private enum class Highlight(val slots: Int) {
    Last(2), Check(1), Occupied(SLOTS_OCCUPIED), Target(SLOTS_TARGET)
}

private class Marker {
    var node: io.github.sceneview.node.ImageNode? = null
    var field: String? = null
}

@Composable
internal fun SceneScope.BoardHighlights(game: GameScene) {
    val position = game.state.position
    // Use one plane per square so overlapping markers never compete for depth.
    val squares = buildMap {
        if (game.showLast && game.transition?.moving != true) {
            game.state.moves.lastOrNull()?.let {
                put(it.from, Highlight.Last)
                put(it.to, Highlight.Last)
            }
        }
        game.selected?.let { put(it, Highlight.Occupied) }
        for (target in game.targets) {
            put(target, if (target in position.pieces) Highlight.Occupied else Highlight.Target)
        }
        if (game.transition == null && position.inCheck) {
            val king = if (position.turn == PlayerColor.WHITE) 'K' else 'k'
            position.pieces.entries.firstOrNull { it.value == king }?.let { put(it.key, Highlight.Check) }
        }
    }
    val textures = remember { Highlight.entries.associateWith { squareGlow(it) } }
    for (highlight in Highlight.entries) {
        val fields = squares.filterValues { it == highlight }.keys.toList()
        repeat(maxOf(highlight.slots, fields.size)) { index ->
            key(highlight, index) {
                MarkerPlane(textures.getValue(highlight), fields.getOrNull(index))
            }
        }
    }
}

@Composable
private fun SceneScope.MarkerPlane(glow: Bitmap, square: String?) {
    val marker = remember { Marker() }
    val width = SQUARE * glow.width / TILE_PX
    // The GLB rotates its mesh hierarchy by 180 degrees relative to the model node.
    val position = if (square == null) Position() else Position(
        x = (3.5f - (square[0] - 'a')) * SQUARE,
        y = SURFACE + 0.0005f,
        z = ((square[1] - '0') - 4.5f) * SQUARE
    )
    ImageNode(
        bitmap = glow,
        size = Size(width, width, 0f),
        rotation = Rotation(-90f, 0f, 0f),
        position = position,
        apply = {
            isShadowCaster = false
            isShadowReceiver = false
            isVisible = square != null
            marker.node = this
            marker.field = square
        }
    )
    SideEffect {
        if (marker.field != square) marker.node?.let { node ->
            marker.field = square
            node.isVisible = square != null
            node.requestRender()
        }
    }
}

private fun squareGlow(highlight: Highlight): Bitmap {
    val size = TILE_PX + 2 * HALO_PX
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val start = HALO_PX + 1.5f
    val end = size - start
    fun layer(color: Int, stroke: Float, blur: Float) {
        paint.color = color
        paint.style = if (stroke == 0f) Paint.Style.FILL else Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.maskFilter = if (blur > 0) BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) else null
        canvas.drawRoundRect(start, start, end, end, 8f, 8f, paint)
    }
    when (highlight) {
        Highlight.Last -> {
            layer(LAST_FILL, 0f, 0f)
            layer(LAST_GLOW, LAST_STROKE, LAST_BLUR)
            layer(LAST_EDGE, LAST_EDGE_STROKE, 0f)
        }
        Highlight.Check -> {
            layer(CHECK_FILL, 0f, 0f)
            layer(0xFFFF4830.toInt(), 6f, 0f)
        }
        Highlight.Occupied, Highlight.Target -> {
            layer(0x55FFAA00, 0f, 0f)
            layer(0xFFFF9800.toInt(), 26f, 18f)
            layer(0xFFFFC400.toInt(), 10f, 6f)
            layer(0xFFFFFFC2.toInt(), 3f, 0f)
            if (highlight == Highlight.Target) {
                paint.style = Paint.Style.FILL
                paint.color = 0xFF512C0B.toInt()
                canvas.drawCircle(size / 2f, size / 2f, TILE_PX * TARGET_DOT, paint)
            }
        }
    }
    return bitmap
}

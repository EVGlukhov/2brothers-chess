package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.core.graphics.createBitmap
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.github.sceneview.SceneScope
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Size

// Local dimensions of chess_start_position.glb, before ModelNode scales the board.
internal const val SQUARE = 0.0672f
internal const val SURFACE = 0.043f
private const val TILE_PX = 128
private const val HALO_PX = 24

@Composable
internal fun SceneScope.BoardHighlights(squares: List<String>) {
    val glow = remember { squareGlow() }
    val width = SQUARE * glow.width / TILE_PX
    // The GLB rotates its mesh hierarchy by 180 degrees relative to the model node.
    for (square in squares) {
        ImageNode(
            bitmap = glow,
            size = Size(width, width, 0f),
            rotation = Rotation(-90f, 0f, 0f),
            position = Position(
                x = (3.5f - (square[0] - 'a')) * SQUARE,
                y = SURFACE + 0.0005f,
                z = ((square[1] - '0') - 4.5f) * SQUARE
            ),
            apply = {
                isShadowCaster = false
                isShadowReceiver = false
            }
        )
    }
}

private fun squareGlow(): Bitmap {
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
    layer(0x55FFAA00, 0f, 0f)
    layer(0xFFFF9800.toInt(), 26f, 18f)
    layer(0xFFFFC400.toInt(), 10f, 6f)
    layer(0xFFFFFFC2.toInt(), 3f, 0f)
    return bitmap
}

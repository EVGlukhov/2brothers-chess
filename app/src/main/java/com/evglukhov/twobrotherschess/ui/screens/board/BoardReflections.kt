package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.core.graphics.withTranslation
import androidx.core.graphics.createBitmap
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import io.github.sceneview.node.ModelNode
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import io.github.sceneview.node.ImageNode
import androidx.compose.runtime.produceState
import io.github.sceneview.SceneScope
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.hypot

// Reflected light is heavily blurred, so a coarse map is enough and keeps the
// per-move CPU rasterisation cheap.
private const val PIXELS_PER_CELL = 32
private const val CELL_WORLD = .898f / 8f

// Sampled from chess_start_position.glb at 16 heights. Radii are hundredths of a cell.
private class Profile(val height: Float, vararg val radii: Int)

private val profiles = mapOf(
    'p' to Profile(.95f, 27, 27, 27, 23, 20, 14, 12, 11, 10, 13, 14, 13, 16, 16, 15, 11),
    'r' to Profile(1.32f, 36, 35, 34, 28, 24, 19, 17, 17, 16, 15, 15, 14, 17, 24, 25, 25),
    'n' to Profile(1.48f, 34, 34, 33, 25, 21, 19, 24, 35, 35, 35, 35, 32, 30, 27, 21, 15),
    'b' to Profile(1.58f, 35, 34, 31, 22, 18, 14, 12, 14, 24, 19, 17, 20, 20, 16, 10, 8),
    'q' to Profile(1.73f, 35, 35, 33, 25, 23, 17, 15, 13, 12, 13, 19, 18, 13, 17, 22, 24),
    'k' to Profile(1.97f, 33, 32, 29, 22, 17, 15, 13, 12, 12, 18, 18, 14, 16, 17, 13, 13),
)

private const val ORBIT_STEPS = 6

@Composable
internal fun SceneScope.BoardReflections(
    model: ModelNode,
    pieces: Map<String, Char>,
    eye: Position,
    transition: TurnTransition?,
) {
    val motion by rememberUpdatedState(transition)
    // Keep the final map when the transition clears. Only the position and viewpoint
    // invalidate it, so ending a turn never starts another rasterization.
    val texture by produceState<Bitmap?>(null, pieces, eye) {
        val final = withContext(Dispatchers.Default) { reflectionMap(pieces, eye) }
        val turn = motion
        if (turn != null) {
            while (motion === turn && turn.moving) withFrameNanos { }
            if (turn.rotate) {
                var shown = -1
                while (motion === turn) {
                    val step = (turn.cameraProgress * ORBIT_STEPS + .5f).toInt()
                    if (step >= ORBIT_STEPS) break
                    if (step != shown) {
                        val angle = step.toFloat() / ORBIT_STEPS
                        val map = withContext(Dispatchers.Default) {
                            reflectionMap(pieces, orbitEye(eye, angle))
                        }
                        if (motion !== turn || turn.cameraProgress * ORBIT_STEPS > step + .5f) continue
                        value = map
                        shown = step
                    }
                    withFrameNanos { }
                }
            }
        }
        value = final
    }
    val bitmap = texture ?: return
    // SceneView uploads bitmap changes into the existing, fixed-size texture.
    val initial = remember(model) { bitmap }
    val plane = remember(model) { ReflectionPlane() }
    ImageNode(
        bitmap = initial,
        size = Size(8 * SQUARE, 8 * SQUARE, 0f),
        rotation = Rotation(-90f, 0f, 0f),
        position = Position(0f, SURFACE + .00035f, 0f),
        apply = {
            isShadowCaster = false
            isShadowReceiver = false
            plane.node = this
        }
    )
    LaunchedEffect(plane, bitmap) {
        val node = plane.node ?: return@LaunchedEffect
        if (node.bitmap !== bitmap) node.bitmap = bitmap
        model.requestRender()
        withFrameNanos { }
        model.requestRender()
    }
}

private class ReflectionPlane {
    var node: ImageNode? = null
}

private fun reflectionMap(pieces: Map<String, Char>, eye: Position): Bitmap {
    val size = PIXELS_PER_CELL * 8
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        alpha = (255 * .85f).toInt()
        maskFilter = BlurMaskFilter(PIXELS_PER_CELL * .053f, BlurMaskFilter.Blur.NORMAL)
    }
    val path = Path()
    // Reflected light on the foot, stem and crown, fading into the grain.
    val stops = floatArrayOf(0f, .22f, .36f, .48f, .68f, .82f, .94f, 1f)
    val ivory = intArrayOf(
        0xE6251106.toInt(), 0xCA4E240C.toInt(), 0xA7D28F50.toInt(), 0xAB784423.toInt(),
        0x99502810.toInt(), 0x916E3816.toInt(), 0x63D39659, 0x00D39659
    )
    val ebony = intArrayOf(
        0xE6100703.toInt(), 0xC9140904.toInt(), 0xA75B3822.toInt(), 0xAC21120A.toInt(),
        0x99190C06.toInt(), 0x860E0703.toInt(), 0x59462B1B, 0x00462B1B
    )
    val cameraHeight = eye.y / CELL_WORLD - SURFACE / SQUARE
    if (cameraHeight <= 0f) return bitmap

    for ((square, symbol) in pieces) {
        val profile = profiles[symbol.lowercaseChar()] ?: continue
        val x = 3.5f - (square[0] - 'a')
        val z = (square[1] - '0') - 4.5f
        val dx = eye.x / CELL_WORLD - x
        val dz = eye.z / CELL_WORLD - z
        val distance = hypot(dx, dz) * PIXELS_PER_CELL
        if (distance < 1f) continue

        // Intersect rays from the eye to the mirrored profile with the wooden surface.
        path.rewind()
        val radii = profile.radii
        var length = 0f
        for (index in radii.indices) {
            val height = profile.height * index / radii.lastIndex
            val t = height / (cameraHeight + height)
            val radius = radii[index] * .01f * PIXELS_PER_CELL * (1f - t)
            // Project the whole circular cross-section, including the rounded tip.
            val center = t * distance
            path.addCircle(0f, center, radius, Path.Direction.CW)
            length = maxOf(length, center + radius)
        }
        val colors = if (symbol.isUpperCase()) ivory else ebony
        paint.shader = LinearGradient(
            0f, 0f, 0f, length, colors, stops, Shader.TileMode.CLAMP
        )
        canvas.withTranslation((4f + x) * PIXELS_PER_CELL, (4f + z) * PIXELS_PER_CELL) {
            rotate(-Math.toDegrees(atan2(dx, dz).toDouble()).toFloat())
            drawPath(path, paint)
        }
    }
    return bitmap
}

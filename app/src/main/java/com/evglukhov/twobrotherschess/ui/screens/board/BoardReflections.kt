package com.evglukhov.twobrotherschess.ui.screens.board

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import com.google.android.filament.android.TextureHelper
import io.github.sceneview.SceneScope
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Size
import io.github.sceneview.node.ImageNode
import io.github.sceneview.node.ModelNode
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

// Reflected light is heavily blurred, so a coarse map is enough and keeps the
// per-move CPU rasterisation cheap.
private const val PIXELS_PER_CELL = 32
private const val CELL_WORLD = .898f / 8f
private const val SPARE_BITMAPS = 3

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
    val plane = remember(model) { ReflectionPlane() }
    ImageNode(
        bitmap = plane.initial,
        size = Size(8 * SQUARE, 8 * SQUARE, 0f),
        rotation = Rotation(-90f, 0f, 0f),
        position = Position(0f, SURFACE + .00035f, 0f),
        apply = {
            isShadowCaster = false
            isShadowReceiver = false
            plane.node = this
        }
    )
    // Clearing the transition must not trigger another upload of the final view.
    LaunchedEffect(plane, pieces, eye) {
        val turn = motion
        if (turn != null) plane.animateMove(turn, eye, model) { motion === turn }
        val final = plane.draw(pieces, eye)
        if (turn != null) {
            fun currentStep(): Int = when {
                motion !== turn -> ORBIT_STEPS
                turn.moving -> -1
                !turn.rotate -> ORBIT_STEPS
                else -> (turn.cameraProgress * ORBIT_STEPS).roundToInt()
            }

            // Prepare the next view while the camera is still on the previous one.
            var step = if (turn.rotate) maxOf(0, currentStep()) else ORBIT_STEPS
            while (step < ORBIT_STEPS) {
                val angle = step.toFloat() / ORBIT_STEPS
                val map = plane.draw(pieces, orbitEye(eye, angle))
                val reached = snapshotFlow { currentStep() }.first { it >= step }
                if (reached == step) {
                    plane.upload(map)
                    model.requestRender()
                    step++
                } else {
                    plane.release(map)
                    step = reached
                }
            }
            if (!turn.rotate) snapshotFlow { currentStep() }.first { it >= 0 }
        }
        plane.upload(final)
        model.requestRender()
    }
}

private const val MAP_SIZE = PIXELS_PER_CELL * 8

private class ReflectionPlane {
    // SceneView owns this first bitmap. Never reuse it for drawing.
    val initial = createBitmap(MAP_SIZE, MAP_SIZE)
    var node: ImageNode? = null
    private val main = Handler(Looper.getMainLooper())
    private val renderer = ReflectionRenderer()
    private val available = ArrayDeque<Bitmap>()

    suspend fun draw(pieces: Map<String, Char>, eye: Position, motion: SurfaceMotion? = null): Bitmap {
        val spare = available.removeFirstOrNull()
        return withContext(Dispatchers.Default) {
            val bitmap = spare ?: createBitmap(MAP_SIZE, MAP_SIZE)
            renderer.draw(pieces, eye, bitmap, motion)
            bitmap
        }
    }

    suspend fun animateMove(turn: TurnTransition, eye: Position, model: ModelNode, active: () -> Boolean) {
        val startEye = if (turn.rotate) orbitEye(eye, 0f) else eye
        while (active() && turn.moving) {
            val frame = SurfaceMotion(turn.destinations, turn.move)
            val image = draw(turn.before.position.pieces, startEye, frame)
            if (!active() || !turn.moving) {
                release(image)
                break
            }
            upload(image)
            model.requestRender()
            withFrameNanos { }
        }
    }

    fun release(bitmap: Bitmap) {
        if (available.size < SPARE_BITMAPS) available.addLast(bitmap)
    }

    fun upload(bitmap: Bitmap) {
        val image = node ?: return
        val texture = image.texture
        // Filament may still read the pixels after setBitmap returns.
        TextureHelper.setBitmap(image.engine, texture, 0, bitmap, main) { release(bitmap) }
        if (texture.levels > 1) texture.generateMipmaps(image.engine)
    }
}

// Reflected light on the foot, stem and crown, fading into the grain.
private val stops = floatArrayOf(0f, .22f, .36f, .48f, .68f, .82f, .94f, 1f)
private val ivory = intArrayOf(
    0xE6251106.toInt(), 0xCA4E240C.toInt(), 0xA7D28F50.toInt(), 0xAB784423.toInt(),
    0x99502810.toInt(), 0x916E3816.toInt(), 0x63D39659, 0x00D39659
)
private val ebony = intArrayOf(
    0xE6100703.toInt(), 0xC9140904.toInt(), 0xA75B3822.toInt(), 0xAC21120A.toInt(),
    0x99190C06.toInt(), 0x860E0703.toInt(), 0x59462B1B, 0x00462B1B
)

private const val CACHE_BYTES = 6 * 1024 * 1024
private const val BLUR_MARGIN = 8

private data class ReflectionKey(val square: String, val symbol: Char, val x: Float, val y: Float, val z: Float)
private class Reflection(val bitmap: Bitmap, val left: Float, val top: Float)

internal data class SurfaceMotion(val destinations: Map<String, String>, val progress: Float)

private const val SHADOW_COLOR = 0x880E0603.toInt()
private const val SHADOW_BLUR = 1.6f
private const val SHADOW_X = .47f
private const val SHADOW_Z = -.26f
private const val SHADOW_SPAN = 4
private const val FIRST_FILE_CENTER = 7.5f
private const val RADIUS_SCALE = .01f

// The light is fixed in world space. Only the moving pieces change during a move,
// and the entire shadow layer is reusable through the subsequent camera orbit.
internal class BoardShadows {
    private val shapes = mutableMapOf<Char, Bitmap>()
    private var position: Map<String, Char>? = null
    private var layer: Bitmap? = null

    fun draw(canvas: Canvas, pieces: Map<String, Char>, motion: SurfaceMotion?) {
        val fixed = if (motion == null) pieces else pieces.filterKeys { it !in motion.destinations }
        if (position != fixed) {
            val bitmap = layer ?: createBitmap(MAP_SIZE, MAP_SIZE).also { layer = it }
            bitmap.eraseColor(0)
            val target = Canvas(bitmap)
            for ((square, symbol) in fixed) drawPiece(target, square, symbol)
            position = fixed.toMap()
        }
        layer?.let { canvas.drawBitmap(it, 0f, 0f, null) }
        motion?.destinations?.forEach { (from, _) ->
            pieces[from]?.let { symbol ->
                canvas.atMove(from, motion) { drawPiece(this, from, symbol) }
            }
        }
    }

    private fun drawPiece(canvas: Canvas, square: String, symbol: Char) {
        val type = symbol.lowercaseChar()
        val profile = profiles[type] ?: return
        val image = shapes.getOrPut(type) { silhouette(profile) }
        val x = FIRST_FILE_CENTER - (square[0] - 'a')
        val z = (square[1] - '1') + .5f
        canvas.drawBitmap(image, x * PIXELS_PER_CELL - image.width / 2f, z * PIXELS_PER_CELL - image.height / 2f, null)
    }

    private fun silhouette(profile: Profile): Bitmap {
        val size = SHADOW_SPAN * PIXELS_PER_CELL
        val image = createBitmap(size, size)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SHADOW_COLOR
            maskFilter = BlurMaskFilter(SHADOW_BLUR, BlurMaskFilter.Blur.NORMAL)
        }
        val path = Path()
        for (i in profile.radii.indices) {
            val height = profile.height * i / profile.radii.lastIndex * PIXELS_PER_CELL
            val radius = profile.radii[i] * RADIUS_SCALE * PIXELS_PER_CELL
            path.addCircle(size / 2f + SHADOW_X * height, size / 2f + SHADOW_Z * height, radius, Path.Direction.CW)
        }
        Canvas(image).drawPath(path, paint)
        return image
    }
}

private inline fun Canvas.atMove(square: String, motion: SurfaceMotion?, draw: Canvas.() -> Unit) {
    val to = motion?.destinations?.get(square)
    if (to == null) {
        draw()
    } else {
        val scale = PIXELS_PER_CELL * motion.progress
        withTranslation((square[0] - to[0]) * scale, (to[1] - square[1]) * scale, draw)
    }
}

internal class ReflectionRenderer {
    private val shadows = BoardShadows()
    // Owned by one scene. Cache only immutable pixels, never Filament upload buffers.
    private val cache = object : LruCache<ReflectionKey, Reflection>(CACHE_BYTES) {
        override fun sizeOf(key: ReflectionKey, value: Reflection) = value.bitmap.allocationByteCount
    }

    @Synchronized
    fun draw(pieces: Map<String, Char>, eye: Position, bitmap: Bitmap, motion: SurfaceMotion? = null) {
        bitmap.eraseColor(0)
        val cameraHeight = eye.y / CELL_WORLD - SURFACE / SQUARE
        if (cameraHeight <= 0f) return
        val canvas = Canvas(bitmap)
        shadows.draw(canvas, pieces, motion)
        for ((square, symbol) in pieces) {
            val key = ReflectionKey(square, symbol, eye.x, eye.y, eye.z)
            val image = cache.get(key) ?: profiles[symbol.lowercaseChar()]?.let {
                render(key, it, cameraHeight)?.also { result -> cache.put(key, result) }
            } ?: continue
            canvas.atMove(square, motion) { drawBitmap(image.bitmap, image.left, image.top, null) }
        }
    }

    private fun render(key: ReflectionKey, profile: Profile, cameraHeight: Float): Reflection? {
        val (square, symbol) = key
        val path = Path()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            alpha = (255 * .85f).toInt()
            maskFilter = BlurMaskFilter(PIXELS_PER_CELL * .053f, BlurMaskFilter.Blur.NORMAL)
        }
        val x = 3.5f - (square[0] - 'a')
        val z = (square[1] - '0') - 4.5f
        val dx = key.x / CELL_WORLD - x
        val dz = key.z / CELL_WORLD - z
        val distance = hypot(dx, dz) * PIXELS_PER_CELL
        if (distance < 1f) return null

        // Intersect rays from the eye to the mirrored profile with the wooden surface.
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
        // Keep the entire projected silhouette and blur, aligned to whole map pixels.
        val scale = profile.height / (cameraHeight + profile.height) * PIXELS_PER_CELL
        val margin = ceil(radii.max() * .01f * PIXELS_PER_CELL) + BLUR_MARGIN
        val cx = (4f + x) * PIXELS_PER_CELL
        val cy = (4f + z) * PIXELS_PER_CELL
        val left = cx + floor(minOf(0f, dx * scale)) - margin
        val top = cy + floor(minOf(0f, dz * scale)) - margin
        val right = cx + ceil(maxOf(0f, dx * scale)) + margin
        val bottom = cy + ceil(maxOf(0f, dz * scale)) + margin
        val image = createBitmap((right - left).toInt(), (bottom - top).toInt())
        Canvas(image).withTranslation(cx - left, cy - top) {
            rotate(-Math.toDegrees(atan2(dx, dz).toDouble()).toFloat())
            drawPath(path, paint)
        }
        return Reflection(image, left, top)
    }
}

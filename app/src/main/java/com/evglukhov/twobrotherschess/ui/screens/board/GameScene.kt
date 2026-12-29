package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.evglukhov.twobrotherschess.game.GameState
import io.github.sceneview.math.Position
import io.github.sceneview.node.CameraNode
import kotlin.math.*

private const val NANOS_PER_SECOND = 1_000_000_000L

internal fun orbitEye(end: Position, progress: Float): Position {
    val radians = PI * progress
    return Position((end.z * sin(radians)).toFloat(), end.y, (-end.z * cos(radians)).toFloat())
}

// The playable area spans 0.898 of the normalized walnut frame.
// Keep the near rank just inside the viewport as the elevation changes.
internal const val BOARD_HEIGHT_FRACTION = .90

// Keep the lens width-limited and the centre on the same pixel after cropping.
internal fun boardViewportHeight(size: IntSize): Int {
    val required = kotlin.math.ceil(size.width / BOARD_HEIGHT_FRACTION).toInt()
    val inset = (size.height - required).coerceAtLeast(0) / 2
    return size.height - 2 * inset
}

internal class BoardCamera(angle: Int) {
    private val elevation = Math.toRadians(when (angle) {
        0 -> 66.0
        2 -> 32.0
        else -> 55.0
    })
    val target = Position(0f, .085f, 0f)
    val distance = 2.62f
    fun eye(side: Float) = Position(
        0f, target.y + distance * sin(elevation).toFloat(),
        side * distance * cos(elevation).toFloat()
    )

    fun lens(size: IntSize, coordinates: Boolean): Double {
        val nearDepth = distance - .449 * cos(elevation)
        // Filament uses a 24 mm vertical sensor. Leave room for the coordinate labels.
        val span = min(size.width.toDouble(), size.height * BOARD_HEIGHT_FRACTION)
        val fraction = if (coordinates) .93 else .99
        return 24.0 * fraction * nearDepth / .898 * span / size.height
    }
}

internal data class GameScene(
    val state: GameState,
    val flipped: Boolean,
    val angle: Int,
    val selected: String?,
    val targets: Set<String>,
    val showLast: Boolean,
    val coordinates: Boolean,
    val onTap: (String) -> Unit,
    val onProjectionFailed: () -> Unit,
    val transition: TurnTransition?,
)

@Composable
internal fun GameSceneOverlay(placement: BoardPlacement, camera: CameraNode, size: IntSize, game: GameScene) {
    val node = placement.model
    var grid by remember(node, camera, size, game.flipped, game.angle, game.coordinates) {
        mutableStateOf<BoardProjection?>(null)
    }
    var extra by remember(node) { mutableStateOf(emptyMap<String, Char>()) }
    val framing = remember(game.angle) { BoardCamera(game.angle) }
    val side = remember(node, game.flipped) {
        if ((node.squareCenter("A1")[2] < node.squareCenter("H8")[2]) == game.flipped) 1f else -1f
    }
    val transition = game.transition
    if (transition != null && size.width > 0 && size.height > 0) {
        DisposableEffect(placement, camera, size, framing, game.flipped, game.coordinates, transition) {
            val end = framing.eye(side)
            val lens = framing.lens(size, game.coordinates)
            placement.labels(game.flipped xor transition.rotate, game.coordinates)
            extra = placement.place(transition.before.position.pieces)
            val movers = placement.movers(transition.destinations)
            var landed = false
            fun updateScene() {
                if (transition.moving) {
                    val progress = transition.move
                    movers.forEach { it(progress) }
                    node.requestRender()
                    return
                }
                if (!landed) {
                    extra = placement.place(game.state.position.pieces)
                    landed = true
                    if (!transition.rotate) node.requestRender()
                }
                if (!transition.rotate) return
                val progress = transition.cameraProgress
                camera.position = if (progress == 1f) end else orbitEye(end, progress)
                camera.lookAt(framing.target)
                camera.focalLength = lens * (1.0 - .29 * sin(PI * progress))
                if (progress >= .5f) placement.labels(game.flipped, game.coordinates)
                camera.requestRender()
            }
            // Catch up if the surface became ready partway through a turn.
            updateScene()
            transition.onSceneFrame = ::updateScene
            onDispose { transition.onSceneFrame = null }
        }
    }
    LaunchedEffect(placement, camera, size, game.flipped, framing, game.coordinates, game.state.position, transition) {
        if (transition != null || size.width == 0 || size.height == 0) return@LaunchedEffect
        placement.labels(game.flipped, game.coordinates)
        extra = placement.place(game.state.position.pieces)
        // Piece moves alone leave the confirmed touch projection unchanged.
        if (grid != null) {
            node.requestRender()
            return@LaunchedEffect
        }
        camera.position = framing.eye(side)
        camera.lookAt(framing.target)
        camera.focalLength = framing.lens(size, game.coordinates)
        // A resumed or resized surface can report a stale camera matrix for several frames.
        repeat(2) {
            node.requestRender()
            camera.requestRender()
            withFrameNanos { }
        }
        val started = withFrameNanos { it }
        var now = started
        while (now - started < NANOS_PER_SECOND) {
            val projection = node.projectBoard(camera.camera, size.width, size.height, game.flipped)
            if (projection != null) {
                grid = projection
                return@LaunchedEffect
            }
            camera.position = framing.eye(side)
            camera.lookAt(framing.target)
            camera.focalLength = framing.lens(size, game.coordinates)
            camera.requestRender()
            now = withFrameNanos { it }
        }
        game.onProjectionFailed()
    }
    val projection = grid ?: return
    val current by rememberUpdatedState(game)
    Spacer(Modifier.fillMaxSize().pointerInput(projection) {
        detectTapGestures { point ->
            if (!current.state.isFinished) projection.square(point)?.let(current.onTap)
        }
    })
    // Preserve all legal promotion choices even when both original pieces are still on the board.
    for ((square, piece) in extra) {
        val col = if (game.flipped) 'h' - square[0] else square[0] - 'a'
        val row = if (game.flipped) square[1] - '1' else '8' - square[1]
        val edge = projection.edges[row + 1]
        val width = (edge.right - edge.left) / 8
        val density = androidx.compose.ui.platform.LocalDensity.current
        Box(Modifier.absoluteOffset { IntOffset(edge.point(col).x.roundToInt(), (edge.y - width).roundToInt()) }
            .size(with(density) { width.toDp() })) { PieceArt(piece) }
    }
}

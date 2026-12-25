package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.game.GameState
import com.evglukhov.twobrotherschess.ui.theme.ChessPrimary
import io.github.sceneview.math.Position
import io.github.sceneview.node.CameraNode
import io.github.sceneview.node.ModelNode
import kotlin.math.*

// The playable area spans 0.898 of the normalized walnut frame.
// Keep the near rank just inside the viewport as the elevation changes.
internal class BoardCamera(angle: Int) {
    private val elevation = Math.toRadians(when (angle) {
        0 -> 66.0
        2 -> 32.0
        else -> 47.5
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
        val span = min(size.width.toDouble(), size.height * .90)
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
internal fun GameSceneOverlay(node: ModelNode, camera: CameraNode, size: IntSize, game: GameScene) {
    var grid by remember(node, size, game.flipped, game.angle) { mutableStateOf<BoardProjection?>(null) }
    var extra by remember(node) { mutableStateOf(emptyMap<String, Char>()) }
    LaunchedEffect(node, camera, size, game.flipped, game.angle, game.coordinates, game.state.position, game.transition) {
        if (size.width == 0 || size.height == 0) return@LaunchedEffect
        val framing = BoardCamera(game.angle)
        val side = if ((node.squareCenter("A1")[2] < node.squareCenter("H8")[2]) == game.flipped) 1f else -1f
        val transition = game.transition
        if (transition != null) {
            val movers = mutableListOf<(Float) -> Unit>()
            val startFlipped = game.flipped xor transition.rotate
            val manager = node.engine.transformManager
            extra = node.placePieces(transition.before.position.pieces, startFlipped, game.coordinates) { square, instance, local ->
                val to = transition.destinations[square] ?: return@placePieces
                val x = local[12]
                val z = local[14]
                movers.add { progress ->
                    local[12] = x + (to[0] - square[0]) * SQUARE * progress
                    local[14] = z - (to[1] - square[1]) * SQUARE * progress
                    manager.setTransform(instance, local)
                }
            }
            while (transition.moving) {
                movers.forEach { it(transition.move) }
                node.requestRender()
                withFrameNanos { }
            }
            extra = node.placePieces(game.state.position.pieces, startFlipped, game.coordinates)
            if (transition.rotate) {
                val end = framing.eye(side)
                val lens = framing.lens(size, game.coordinates)
                var switched = false
                while (transition.swap < 1f) {
                    val progress = transition.swap
                    val radians = PI * progress
                    camera.position = Position(
                        (end.z * sin(radians)).toFloat(), end.y, (-end.z * cos(radians)).toFloat()
                    )
                    camera.lookAt(framing.target)
                    camera.focalLength = lens * (1.0 - .29 * sin(radians))
                    if (!switched && progress >= .5f) {
                        node.placePieces(game.state.position.pieces, game.flipped, game.coordinates)
                        switched = true
                    }
                    camera.requestRender()
                    withFrameNanos { }
                }
            }
        }
        extra = node.placePieces(game.state.position.pieces, game.flipped, game.coordinates)
        camera.position = framing.eye(side)
        camera.lookAt(framing.target)
        camera.focalLength = framing.lens(size, game.coordinates)
        grid = node.projectBoard(camera.camera, size.width, size.height, game.flipped)
        // SceneView parks when idle. Submit the new transforms and camera together
        // and keep rendering until the surface has consumed the queued frames.
        repeat(4) {
            node.requestRender()
            camera.requestRender()
            withFrameNanos { }
        }
        // Surface creation can lag behind layout, especially after a resize.
        repeat(60) {
            val projection = node.projectBoard(camera.camera, size.width, size.height, game.flipped)
            if (projection != null) {
                grid = projection
                return@LaunchedEffect
            }
            camera.requestRender()
            withFrameNanos { }
        }
        game.onProjectionFailed()
    }
    val projection = grid ?: return
    val current by rememberUpdatedState(game)
    Canvas(Modifier.fillMaxSize().pointerInput(projection) {
        detectTapGestures { point ->
            if (!current.state.isFinished) projection.square(point)?.let(current.onTap)
        }
    }) {
        val position = game.state.position
        val king = if (position.turn == PlayerColor.WHITE) 'K' else 'k'
        for (row in 0..7) {
            val top = projection.edges[row]
            val bottom = projection.edges[row + 1]
            for (file in 0..7) {
                val square = squareAt(row, file, game.flipped)
                val a = top.point(file)
                val b = bottom.point(file + 1)
                val check = game.transition == null && position.inCheck && position.pieces[square] == king
                if (square == game.selected || check || square in game.targets) {
                    val path = Path().apply {
                        moveTo(a.x, a.y)
                        lineTo(top.point(file + 1).x, a.y)
                        lineTo(b.x, b.y)
                        lineTo(bottom.point(file).x, b.y)
                        close()
                    }
                    val tint = if (check) Color(0xFFFF4830) else ChessPrimary
                    val fill = when {
                        check -> .24f
                        square in position.pieces -> .10f
                        else -> .20f
                    }
                    drawPath(path, tint.copy(alpha = fill))
                    drawPath(path, tint, style = Stroke(2.dp.toPx()))
                    if (square in game.targets && square !in position.pieces)
                        drawCircle(Color(0xFF512C0B), (b.y - a.y) * .16f, (a + b) / 2f)
                }
            }
        }
    }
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

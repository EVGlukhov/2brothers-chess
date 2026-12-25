package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.style.TextAlign
import com.evglukhov.twobrotherschess.ui.kit.ChessBackButton
import com.evglukhov.twobrotherschess.ui.kit.ChessUi
import com.evglukhov.twobrotherschess.ui.kit.chessSelection
import com.evglukhov.twobrotherschess.ui.theme.ChessOutline
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.IntSize
import io.github.sceneview.node.ModelNode as SceneModel
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.kit.ChessPrimaryButton
import com.evglukhov.twobrotherschess.ui.theme.ChessMutedText
import com.evglukhov.twobrotherschess.ui.theme.ChessOnBackground
import com.evglukhov.twobrotherschess.ui.theme.ChessOnPrimary
import com.evglukhov.twobrotherschess.ui.theme.ChessPrimary
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.View
import io.github.sceneview.ModelLoadState
import io.github.sceneview.SceneScope
import io.github.sceneview.SceneView
import io.github.sceneview.SurfaceType
import io.github.sceneview.createEnvironment
import io.github.sceneview.gesture.CameraGestureDetector
import io.github.sceneview.loaders.ModelLoader
import io.github.sceneview.material.setBaseColorFactor
import io.github.sceneview.material.setMetallicFactor
import io.github.sceneview.material.setRoughnessFactor
import io.github.sceneview.math.Direction
import io.github.sceneview.math.Position
import io.github.sceneview.math.Transform
import io.github.sceneview.math.colorOf
import io.github.sceneview.rememberCameraManipulator
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberEnvironment
import io.github.sceneview.rememberEnvironmentLoader
import io.github.sceneview.rememberMainLightNode
import io.github.sceneview.rememberModelLoadState
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberRenderer
import io.github.sceneview.rememberView
import kotlin.math.abs

private const val CHESS_MODEL_ASSET = "models/chess_start_position.glb"

internal class BoardModel(
    val loader: ModelLoader,
    val state: ModelLoadState,
    val retry: () -> Unit
)

// The model and its engine must outlive the individual 3D views that display it.
@Composable
internal fun rememberBoardModel(): BoardModel {
    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    var retry by remember { mutableIntStateOf(0) }
    val loadState = key(retry) {
        rememberModelLoadState(modelLoader, CHESS_MODEL_ASSET)
    }

    return remember(modelLoader, loadState) {
        BoardModel(modelLoader, loadState) { retry++ }
    }
}

@Composable
internal fun ChessBoardScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    boardModel: BoardModel? = null
) {
    var isThreeDimensional by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(vertical = ChessUi.topInset),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = ChessUi.inset),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChessBackButton(onBackClick)
            Spacer(Modifier.weight(1f))
            BoardModeSelector(
                isThreeDimensional = isThreeDimensional,
                onModeSelected = { isThreeDimensional = it }
            )
        }

        Text(
            text = stringResource(R.string.chessboard_title),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.headlineMedium,
            color = ChessOnBackground
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            // Warm up the first frame behind the 2D board. SceneView parks when idle.
            if (boardModel != null && (isThreeDimensional || boardModel.state is ModelLoadState.Ready)) {
                ChessBoard3D(boardModel, visible = isThreeDimensional)
            }
            if (!isThreeDimensional) {
                ChessBoard2D(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ChessUi.inset)
                        .aspectRatio(1f)
                )
            }
        }

        Text(
            text = stringResource(
                if (isThreeDimensional) {
                    R.string.rotate_3d_board_hint
                } else {
                    R.string.chessboard_preview_note
                }
            ),
            color = ChessMutedText,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 8.dp)
        )
    }
}

@Composable
internal fun BoardModeSelector(
    isThreeDimensional: Boolean,
    onModeSelected: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(ChessUi.shape)
            .background(ChessUi.brown)
            .border(1.dp, ChessOutline, ChessUi.shape)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        BoardModeOption(
            label = "2D",
            selected = !isThreeDimensional,
            onClick = { onModeSelected(false) }
        )
        BoardModeOption(
            label = "3D",
            selected = isThreeDimensional,
            onClick = { onModeSelected(true) }
        )
    }
}

@Composable
private fun BoardModeOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .chessSelection(selected)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) ChessOnPrimary else ChessMutedText,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

private val previewPieces = buildMap {
    for ((rank, row) in mapOf(1 to "RNBQKBNR", 2 to "PPPPPPPP", 7 to "pppppppp", 8 to "rnbqkbnr")) {
        row.forEachIndexed { file, piece -> put("${'a' + file}$rank", piece) }
    }
    remove("e2")
    remove("e7")
    put("e4", 'P')
    put("e6", 'p')
}

private class BoardCameraManipulator(
    eye: Position,
    private val center: Position,
    private val onOrbit: (Position) -> Unit
) :
    CameraGestureDetector.DefaultCameraManipulator(eyePosition = eye, targetPosition = center) {

    override fun getTransform(): Transform {
        val pose = super.getTransform()
        // Project both edges of the unit board onto the camera's horizontal axis.
        val right = pose.right
        val width = abs(right.x) + abs(right.z)
        return Transform(pose).apply {
            position = center + (pose.position - center) * width
            onOrbit(position)
        }
    }
}

@Composable
internal fun ChessBoard3D(boardModel: BoardModel, visible: Boolean, game: GameScene? = null) {
    var activeModel by remember(boardModel) { mutableStateOf<SceneModel?>(null) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val modelLoader = boardModel.loader
    val loadState = boardModel.state
    val engine = modelLoader.engine
    val renderer = rememberRenderer(engine)
    val view = rememberView(engine)
    val environmentLoader = rememberEnvironmentLoader(engine)
    val environment = rememberEnvironment(environmentLoader, isOpaque = false) {
        createEnvironment(environmentLoader, isOpaque = false).apply {
            indirectLight?.intensity = 4_200f
        }
    }
    val framing = remember(game?.angle) { BoardCamera(game?.angle ?: 1) }
    val eye = framing.eye(1f)
    val motion = game?.transition
    val pieces = if (motion != null && motion.moving) motion.before.position.pieces
        else game?.state?.position?.pieces ?: previewPieces
    var previewEye by remember { mutableStateOf(eye) }
    val target = framing.target
    val cameraNode = rememberCameraNode(engine) {
        setExposure(16f, 1f / 125f, 270f)
        position = eye
        lookAt(target)
        focusDistance = framing.distance
    }
    val cameraManipulator = rememberCameraManipulator(
        orbitHomePosition = eye,
        targetPosition = target
    ) {
        BoardCameraManipulator(eye, target) { next ->
            // Ignore sub-pixel jitter while the preview camera settles.
            if (abs(next.x - previewEye.x) + abs(next.y - previewEye.y) +
                abs(next.z - previewEye.z) > .06f
            ) previewEye = next
        }
    }
    val mainLightNode = rememberMainLightNode(engine) {
        intensity = 57_000f
        color = colorOf(1f, 0.88f, 0.75f)
        lightDirection = Direction(x = -0.47f, y = -1f, z = 0.26f)
        isShadowCaster = true
        updateShadowOptions {
            mapSize = 1024
            vsm = LightManager.ShadowOptions.Vsm(false, 5f)
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (visible) 1f else 0f)
            .drawWithCache {
                // Backlight the far rank so ebony pieces stand out against the background.
                val span = size.minDimension
                val glowY = size.height / 2f - .31f * span
                val glow = Brush.radialGradient(
                    0f to Color(0xB079431A),
                    .6f to Color(0x66542E12),
                    1f to Color.Transparent,
                    center = Offset(size.width / 2f, glowY),
                    radius = minOf(.59f * span, glowY)
                )
                onDrawBehind { drawRect(glow) }
            },
        contentAlignment = Alignment.Center
    ) {
        SceneView(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { size ->
                    // Filament uses a vertical field of view. Fit the board to the shorter edge.
                    if (size.width > 0 && size.height > 0) {
                        viewport = size
                        cameraNode.focalLength = framing.lens(size, game?.coordinates ?: true)
                    }
                },
            engine = engine,
            renderer = renderer,
            view = view,
            modelLoader = modelLoader,
            cameraNode = cameraNode,
            cameraManipulator = if (game == null) cameraManipulator else null,
            onTouchEvent = { _, _ -> !visible },
            environment = environment,
            mainLightNode = mainLightNode,
            fillLightNode = null,
            surfaceType = SurfaceType.TextureSurface,
            isOpaque = false
        ) {
            BoardFillLights()
            if (loadState is ModelLoadState.Ready) {
                ModelNode(
                    modelInstance = loadState.instance,
                    scaleToUnits = 1f,
                    apply = {
                        activeModel = this
                        placePieces(pieces, game?.flipped ?: true, game?.coordinates ?: true)
                        materialInstances.flatten().distinct().forEach { material ->
                            when (material.name) {
                                "Coordinates | ivory" -> {
                                    material.setBaseColorFactor(colorOf(.76f, .51f, .25f))
                                    material.setMetallicFactor(.18f)
                                    material.setRoughnessFactor(.46f)
                                }
                                "MAT_Frame_Walnut" ->
                                    material.setBaseColorFactor(colorOf(.36f, .29f, .25f))
                                "MAT_Maple_Light_glb" -> {
                                    material.setBaseColorFactor(colorOf(.65f, .54f, .51f))
                                    material.setRoughnessFactor(.36f)
                                }
                                "MAT_Dark_Walnut_glb" -> {
                                    material.setBaseColorFactor(colorOf(.57f, .57f, .59f))
                                    material.setRoughnessFactor(.34f)
                                }
                                "white_glb" -> {
                                    material.setBaseColorFactor(colorOf(0.81f, 0.53f, 0.315f))
                                    material.setMetallicFactor(0.2f)
                                    material.setRoughnessFactor(0.19f)
                                }
                                "black_glb" -> {
                                    material.setBaseColorFactor(colorOf(.045f, .039f, .036f))
                                    material.setMetallicFactor(.10f)
                                    material.setRoughnessFactor(.255f)
                                }
                            }
                        }
                    }
                ) {
                    val reflectionEye = if (game == null) previewEye
                        else if (motion?.rotate == true) {
                            val end = framing.eye(if (game.flipped) 1f else -1f)
                            val angle = kotlin.math.PI * (motion.swap * 12).toInt() / 12
                            Position((end.z * kotlin.math.sin(angle)).toFloat(), end.y,
                                (-end.z * kotlin.math.cos(angle)).toFloat())
                        } else framing.eye(if (game.flipped) 1f else -1f)
                    activeModel?.let { BoardReflections(it, pieces, reflectionEye) }
                    if (game == null) {
                        BoardHighlights(listOf("e4", "e5", "e6"))
                    } else if (game.showLast && motion?.moving != true) {
                        game.state.moves.lastOrNull()?.let { move ->
                            BoardHighlights(listOf(move.from, move.to))
                        }
                    }
                }
            }
        }

        if (game != null) activeModel?.let { model ->
            Box(Modifier.fillMaxSize()) { GameSceneOverlay(model, cameraNode, viewport, game) }
        }

        when (loadState) {
            is ModelLoadState.Loading -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    color = ChessPrimary,
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = stringResource(R.string.chessboard_model_loading),
                    color = ChessOnBackground
                )
            }

            is ModelLoadState.Failed -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.chessboard_model_failed),
                    color = ChessOnBackground
                )
                ChessPrimaryButton(onClick = boardModel.retry) {
                    Text(stringResource(R.string.retry))
                }
            }

            is ModelLoadState.Ready -> Unit
        }
    }

    LaunchedEffect(view, renderer) {
        view.blendMode = View.BlendMode.TRANSLUCENT
        view.shadowType = View.ShadowType.VSM
        view.ambientOcclusionOptions = view.ambientOcclusionOptions.apply {
            enabled = true
            radius = 0.075f
            intensity = 2.6f
        }
        view.bloomOptions = view.bloomOptions.apply { enabled = false }
        renderer.clearOptions = Renderer.ClearOptions().apply {
            clear = true
            clearColor = doubleArrayOf(0.0, 0.0, 0.0, 0.0)
        }
    }
}

@Composable
private fun SceneScope.BoardFillLights() {
    // Side and front lights outline the pieces. Only the main light casts shadows.
    LightNode(
        type = LightManager.Type.POINT,
        position = Position(x = 0.78f, y = 0.23f, z = -0.09f),
        intensity = 87_000f,
        color = colorOf(1f, 0.82f, 0.65f),
        apply = { falloff(2.5f) }
    )
    LightNode(
        type = LightManager.Type.POINT,
        position = Position(x = -0.79f, y = 0.26f, z = 0.14f),
        intensity = 85_000f,
        color = colorOf(1f, 0.87f, 0.69f),
        apply = { falloff(2.5f) }
    )
    LightNode(
        type = LightManager.Type.POINT,
        position = Position(x = -0.16f, y = 0.55f, z = 1.00f),
        intensity = 131_000f,
        color = colorOf(1f, 0.82f, 0.68f),
        apply = { falloff(2.5f) }
    )
    LightNode(
        type = LightManager.Type.POINT,
        position = Position(x = 0.23f, y = 0.58f, z = -0.98f),
        intensity = 142_000f,
        color = colorOf(1f, 0.80f, 0.58f),
        apply = { falloff(2.5f) }
    )
}

@Composable
private fun ChessBoard2D(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.tbc_chess_2d_board),
        contentDescription = stringResource(R.string.chessboard_2d_image_description),
        contentScale = ContentScale.Fit,
        modifier = modifier
    )
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun ChessBoardScreenPreview() {
    TwoBrothersChessTheme {
        ChessBoardScreen(onBackClick = {})
    }
}

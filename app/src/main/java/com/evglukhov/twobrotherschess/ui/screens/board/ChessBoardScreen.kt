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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.evglukhov.twobrotherschess.ui.theme.ChessSurface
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
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBackClick) {
                Text(stringResource(R.string.back))
            }
            Spacer(Modifier.weight(1f))
            BoardModeSelector(
                isThreeDimensional = isThreeDimensional,
                onModeSelected = { isThreeDimensional = it }
            )
        }

        Text(
            text = stringResource(R.string.chessboard_title),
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
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 8.dp)
        )
    }
}

@Composable
private fun BoardModeSelector(
    isThreeDimensional: Boolean,
    onModeSelected: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ChessSurface)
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
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) ChessPrimary else Color.Transparent)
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

private class BoardCameraManipulator(eye: Position, private val center: Position) :
    CameraGestureDetector.DefaultCameraManipulator(eyePosition = eye, targetPosition = center) {

    override fun getTransform(): Transform {
        val pose = super.getTransform()
        // Project both edges of the unit board onto the camera's horizontal axis.
        val right = pose.right
        val width = abs(right.x) + abs(right.z)
        return Transform(pose).apply {
            position = center + (pose.position - center) * width
        }
    }
}

@Composable
private fun ChessBoard3D(boardModel: BoardModel, visible: Boolean) {
    val modelLoader = boardModel.loader
    val loadState = boardModel.state
    val engine = modelLoader.engine
    val renderer = rememberRenderer(engine)
    val view = rememberView(engine)
    val environmentLoader = rememberEnvironmentLoader(engine)
    val environment = rememberEnvironment(environmentLoader, isOpaque = false) {
        createEnvironment(environmentLoader, isOpaque = false).apply {
            indirectLight?.intensity = 5_500f
        }
    }
    // A distant camera keeps the two back ranks close in apparent size.
    val eye = Position(x = 0f, y = 5.44f, z = -3.88f)
    val target = Position(x = 0f, y = 0.09f, z = 0f)
    val cameraNode = rememberCameraNode(engine) {
        setExposure(16f, 1f / 125f, 270f)
        position = eye
        lookAt(target)
        focusDistance = 6.6f
    }
    val cameraManipulator = rememberCameraManipulator(
        orbitHomePosition = eye,
        targetPosition = target
    ) {
        BoardCameraManipulator(eye, target)
    }
    val mainLightNode = rememberMainLightNode(engine) {
        intensity = 31_000f
        color = colorOf(1f, 0.84f, 0.61f)
        lightDirection = Direction(x = 0.2f, y = -1f, z = -0.42f)
        updateShadowOptions {
            mapSize = 512
            vsm = LightManager.ShadowOptions.Vsm(false, 10f)
        }
    }
    Box(
        modifier = Modifier.fillMaxSize().alpha(if (visible) 1f else 0f),
        contentAlignment = Alignment.Center
    ) {
        SceneView(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { size ->
                    // Filament uses a vertical field of view. Fit the board to the shorter edge.
                    if (size.width > 0 && size.height > 0) {
                        cameraNode.focalLength = 149.0 * minOf(size.width, size.height) / size.height
                    }
                },
            engine = engine,
            renderer = renderer,
            view = view,
            modelLoader = modelLoader,
            cameraNode = cameraNode,
            cameraManipulator = cameraManipulator,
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
                        materialInstances.flatten().distinct().forEach { material ->
                            when (material.name) {
                                "MAT_Frame_Walnut" ->
                                    material.setBaseColorFactor(colorOf(4.5f, 1.6f, 0.6f))
                                "MAT_Dark_Walnut_glb" ->
                                    material.setBaseColorFactor(colorOf(1.9f, 1.35f, 0.65f))
                            }
                        }
                    }
                )
            }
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
            radius = 0.075f
            intensity = 2.4f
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
        position = Position(x = 0.94f, y = 0.25f, z = -0.05f),
        intensity = 320_000f,
        color = colorOf(1f, 0.68f, 0.4f),
        apply = { falloff(2.5f) }
    )
    LightNode(
        type = LightManager.Type.POINT,
        position = Position(x = -0.98f, y = 0.32f, z = 0.15f),
        intensity = 350_000f,
        color = colorOf(1f, 0.74f, 0.5f),
        apply = { falloff(2.5f) }
    )
    LightNode(
        type = LightManager.Type.POINT,
        position = Position(x = 0.05f, y = 0.22f, z = -1.06f),
        intensity = 150_000f,
        color = colorOf(1f, 0.65f, 0.42f),
        apply = { falloff(2.5f) }
    )
    LightNode(
        type = LightManager.Type.POINT,
        position = Position(x = 0.06f, y = 0.78f, z = 0.68f),
        intensity = 210_000f,
        color = colorOf(1f, 0.82f, 0.57f),
        apply = { falloff(1.6f) }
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

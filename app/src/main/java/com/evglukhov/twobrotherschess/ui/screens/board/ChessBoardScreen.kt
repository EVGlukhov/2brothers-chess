package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.withFrameNanos
import com.google.android.filament.LightManager
import com.google.android.filament.Camera
import com.google.android.filament.ColorGrading
import com.google.android.filament.View
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.components.ChessPrimaryButton
import com.evglukhov.twobrotherschess.ui.theme.ChessBackground
import com.evglukhov.twobrotherschess.ui.theme.ChessMutedText
import com.evglukhov.twobrotherschess.ui.theme.ChessOnBackground
import com.evglukhov.twobrotherschess.ui.theme.ChessOnPrimary
import com.evglukhov.twobrotherschess.ui.theme.ChessPrimary
import com.evglukhov.twobrotherschess.ui.theme.ChessSurface
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme
import io.github.sceneview.ModelLoadState
import io.github.sceneview.SceneView
import io.github.sceneview.SurfaceType
import io.github.sceneview.math.Direction
import io.github.sceneview.math.Position
import io.github.sceneview.math.colorOf
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEnvironment
import io.github.sceneview.rememberEnvironmentLoader
import io.github.sceneview.rememberMainLightNode
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberModelLoadState

private const val CHESS_MODEL_ASSET = "models/chess_start_position.glb"

@Composable
fun ChessBoardScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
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
            style = MaterialTheme.typography.headlineSmall,
            color = ChessOnBackground,
            fontWeight = FontWeight.SemiBold
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            if (isThreeDimensional) {
                ChessBoard3D(modifier = Modifier.fillMaxSize())
            } else {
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
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun ChessBoard3D(modifier: Modifier = Modifier) {
    val engine = rememberEngine()
    val environmentLoader = rememberEnvironmentLoader(engine)
    val environment = rememberEnvironment(environmentLoader)
    val cameraNode = rememberCameraNode(engine) {
        setProjection(42.0, 1.0, 0.1, 100.0, Camera.Fov.VERTICAL)
        lookAt(
            eye = Position(x = 0f, y = 1.89f, z = -1.57f),
            center = Position(x = 0f, y = 0.14f, z = 0f),
            up = Direction(x = 0f, y = 1f, z = 0f)
        )
        focusDistance = 2.4f
    }
    val mainLightNode = rememberMainLightNode(engine) {
        intensity = 24_000f
        color = colorOf(1f, 0.95f, 0.9f)
        position = Position(x = 0.65f, y = 2.4f, z = 1.2f)
        lookAt(Position(x = 0f, y = 0f, z = 0f), Direction(x = 0f, y = 1f, z = 0f))
    }
    val colorGrading = remember(engine) {
        ColorGrading.Builder()
            .contrast(1f)
            .saturation(1f)
            .build(engine)
    }
    LaunchedEffect(cameraNode, colorGrading) {
        var cameraView = cameraNode.view
        while (cameraView == null) {
            withFrameNanos { }
            cameraView = cameraNode.view
        }
        val view = checkNotNull(cameraView)
        view.setPostProcessingEnabled(true)
        view.bloomOptions = View.BloomOptions().apply {
            enabled = true
            threshold = true
            highlight = 0.85f
            strength = 0.28f
            levels = 6
        }
        view.colorGrading = colorGrading
        view.vignetteOptions = View.VignetteOptions().apply {
            enabled = true
            midPoint = 0.72f
            roundness = 0.8f
            feather = 0.35f
            color = floatArrayOf(0f, 0f, 0f, 1f)
        }
        view.depthOfFieldOptions = View.DepthOfFieldOptions().apply {
            enabled = true
            maxApertureDiameter = 0.0168f
            cocScale = 0.6f
        }
    }
    DisposableEffect(engine, colorGrading) {
        onDispose { engine.destroyColorGrading(colorGrading) }
    }
    val modelLoader = rememberModelLoader(engine)
    var retry by remember { mutableIntStateOf(0) }
    val loadState = key(retry) {
        rememberModelLoadState(modelLoader, CHESS_MODEL_ASSET)
    }

    Box(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF2A2117), Color(0xFF080706))
                )
            )
            .drawBehind {
                val center = Offset(size.width * 0.5f, size.height * 0.44f)
                val radius = size.width * 0.45f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x442A2117), Color(0x00080706)),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            }
            .border(2.dp, ChessPrimary),
        contentAlignment = Alignment.Center
    ) {
        SceneView(
            modifier = Modifier.fillMaxSize(),
            engine = engine,
            modelLoader = modelLoader,
            cameraNode = cameraNode,
            environment = environment,
            mainLightNode = mainLightNode,
            surfaceType = SurfaceType.TextureSurface,
            isOpaque = false
        ) {
            LightNode(
                type = LightManager.Type.POINT,
                position = Position(x = -0.55f, y = 0.9f, z = -0.72f),
                intensity = 700f,
                color = colorOf(0.92f, 0.91f, 0.88f),
                apply = { falloff(2.5f) }
            )
            LightNode(
                type = LightManager.Type.POINT,
                position = Position(x = 0f, y = 0.24f, z = -0.45f),
                intensity = 700f,
                color = colorOf(0.92f, 0.94f, 0.98f),
                apply = { falloff(1.8f) }
            )
            LightNode(
                type = LightManager.Type.POINT,
                position = Position(x = 0.35f, y = 1.45f, z = 0.75f),
                intensity = 900f,
                color = colorOf(1f, 0.88f, 0.74f),
                apply = { falloff(2.5f) }
            )
            if (loadState is ModelLoadState.Ready) {
                ModelNode(
                    modelInstance = loadState.instance,
                    scaleToUnits = 1f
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
                ChessPrimaryButton(onClick = { retry++ }) {
                    Text(stringResource(R.string.retry))
                }
            }

            is ModelLoadState.Ready -> Unit
        }
    }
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

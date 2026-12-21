package com.evglukhov.twobrotherschess.ui.kit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.theme.ChessDisabledText
import com.evglukhov.twobrotherschess.ui.theme.ChessOnBackground
import com.evglukhov.twobrotherschess.ui.theme.ChessOnPrimary
import com.evglukhov.twobrotherschess.ui.theme.ChessOutline
import com.evglukhov.twobrotherschess.ui.theme.ChessPrimary
import com.evglukhov.twobrotherschess.ui.theme.ChessSurface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal enum class MainTab {
    Home,
    Play
}

@Composable
internal fun MainBottomBar(
    selectedTab: MainTab,
    onHomeClick: () -> Unit,
    onPlayClick: () -> Unit
) {
    val items = listOf(
        BottomBarItem(
            label = R.string.nav_home,
            icon = BottomBarIcon.Home,
            selected = selectedTab == MainTab.Home,
            onClick = onHomeClick,
            enabled = true
        ),
        BottomBarItem(
            label = R.string.nav_play,
            icon = BottomBarIcon.Play,
            selected = selectedTab == MainTab.Play,
            onClick = onPlayClick,
            enabled = true
        ),
        BottomBarItem(R.string.nav_practice, BottomBarIcon.Practice),
        BottomBarItem(R.string.nav_stats, BottomBarIcon.Stats),
        BottomBarItem(R.string.nav_settings, BottomBarIcon.Settings)
    )
    val barShape = RoundedCornerShape(24.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .clip(barShape)
                .background(ChessSurface.copy(alpha = 0.92f))
                .border(1.dp, ChessOutline, barShape)
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                BottomBarTab(
                    item = item,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BottomBarTab(
    item: BottomBarItem,
    modifier: Modifier = Modifier
) {
    val selectedColor = ChessPrimary
    val foregroundColor = when {
        item.selected -> ChessOnPrimary
        item.enabled -> ChessOnBackground
        else -> ChessDisabledText
    }
    val tabShape = RoundedCornerShape(17.dp)

    Column(
        modifier = modifier
            .fillMaxHeight()
            .padding(2.dp)
            .clip(tabShape)
            .background(if (item.selected) selectedColor else Color.Transparent)
            .selectable(
                selected = item.selected,
                enabled = item.enabled,
                role = Role.Tab,
                onClick = item.onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        BottomBarIconView(
            icon = item.icon,
            color = foregroundColor,
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = stringResource(item.label),
            color = foregroundColor,
            style = MaterialTheme.typography.labelMedium
        )
    }
}

@Composable
private fun BottomBarIconView(
    icon: BottomBarIcon,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.padding(2.dp)) {
        val w = size.width
        val h = size.height
        val lineWidth = size.minDimension * 0.09f
        val stroke = Stroke(width = lineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (icon) {
            BottomBarIcon.Home -> {
                val path = Path().apply {
                    moveTo(w * 0.12f, h * 0.46f)
                    lineTo(w * 0.5f, h * 0.13f)
                    lineTo(w * 0.88f, h * 0.46f)
                    moveTo(w * 0.22f, h * 0.43f)
                    lineTo(w * 0.22f, h * 0.87f)
                    lineTo(w * 0.78f, h * 0.87f)
                    lineTo(w * 0.78f, h * 0.43f)
                }
                drawPath(path, color, style = stroke)
                drawLine(
                    color = color,
                    start = Offset(w * 0.43f, h * 0.87f),
                    end = Offset(w * 0.43f, h * 0.62f),
                    strokeWidth = lineWidth
                )
                drawLine(
                    color = color,
                    start = Offset(w * 0.57f, h * 0.87f),
                    end = Offset(w * 0.57f, h * 0.62f),
                    strokeWidth = lineWidth
                )
            }

            BottomBarIcon.Play -> {
                val path = Path().apply {
                    moveTo(w * 0.28f, h * 0.13f)
                    lineTo(w * 0.82f, h * 0.5f)
                    lineTo(w * 0.28f, h * 0.87f)
                    close()
                }
                drawPath(path, color)
            }

            BottomBarIcon.Practice -> {
                val path = Path().apply {
                    moveTo(w * 0.1f, h * 0.34f)
                    lineTo(w * 0.5f, h * 0.14f)
                    lineTo(w * 0.9f, h * 0.34f)
                    lineTo(w * 0.5f, h * 0.54f)
                    close()
                    moveTo(w * 0.23f, h * 0.41f)
                    lineTo(w * 0.23f, h * 0.68f)
                    quadraticTo(w * 0.5f, h * 0.84f, w * 0.77f, h * 0.68f)
                    lineTo(w * 0.77f, h * 0.41f)
                }
                drawPath(path, color, style = stroke)
                drawLine(
                    color = color,
                    start = Offset(w * 0.9f, h * 0.34f),
                    end = Offset(w * 0.9f, h * 0.71f),
                    strokeWidth = lineWidth
                )
                drawCircle(color, radius = lineWidth * 0.8f, center = Offset(w * 0.9f, h * 0.78f))
            }

            BottomBarIcon.Stats -> {
                drawLine(
                    color = color,
                    start = Offset(w * 0.15f, h * 0.87f),
                    end = Offset(w * 0.9f, h * 0.87f),
                    strokeWidth = lineWidth,
                    cap = StrokeCap.Round
                )
                listOf(0.65f, 0.45f, 0.18f).forEachIndexed { index, top ->
                    val x = w * (0.25f + index * 0.23f)
                    drawLine(
                        color = color,
                        start = Offset(x, h * 0.84f),
                        end = Offset(x, h * top),
                        strokeWidth = lineWidth,
                        cap = StrokeCap.Round
                    )
                }
            }

            BottomBarIcon.Settings -> {
                val center = Offset(w / 2f, h / 2f)
                val radius = size.minDimension * 0.29f
                drawCircle(color, radius = radius, center = center, style = stroke)
                drawCircle(color, radius = radius * 0.35f, center = center, style = stroke)
                repeat(8) { index ->
                    val angle = PI * index / 4.0
                    drawLine(
                        color = color,
                        start = Offset(
                            center.x + cos(angle).toFloat() * radius * 1.15f,
                            center.y + sin(angle).toFloat() * radius * 1.15f
                        ),
                        end = Offset(
                            center.x + cos(angle).toFloat() * radius * 1.55f,
                            center.y + sin(angle).toFloat() * radius * 1.55f
                        ),
                        strokeWidth = lineWidth,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

private data class BottomBarItem(
    val label: Int,
    val icon: BottomBarIcon,
    val selected: Boolean = false,
    val onClick: () -> Unit = {},
    val enabled: Boolean = false
)

private enum class BottomBarIcon {
    Home,
    Play,
    Practice,
    Stats,
    Settings
}

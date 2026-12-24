package com.evglukhov.twobrotherschess.ui.kit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evglukhov.twobrotherschess.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal enum class MainTab(val label: Int) {
    Home(R.string.nav_home),
    Play(R.string.nav_play),
    Practice(R.string.nav_practice),
    Stats(R.string.nav_stats),
    Settings(R.string.nav_settings),
}

private val gold = Brush.verticalGradient(listOf(Color(0xFFFFCB60), Color(0xFFF9B539), Color(0xFFDA9019)))
private val activeShape = RoundedCornerShape(
    topStart = 28.dp, topEnd = 28.dp, bottomEnd = 14.dp, bottomStart = 14.dp
)

@Composable
internal fun MainBottomBar(
    selectedTab: MainTab,
    onHomeClick: () -> Unit,
    onPlayClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .navigationSurface(selectedTab)
            .navigationBarsPadding()
            .padding(start = 8.dp, end = 8.dp, top = 8.dp)
            .heightIn(min = 56.dp)
            .height(IntrinsicSize.Min)
            .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (tab in MainTab.entries) {
            val action = when (tab) {
                MainTab.Home -> onHomeClick
                MainTab.Play -> onPlayClick
                MainTab.Settings -> onSettingsClick
                MainTab.Practice, MainTab.Stats -> null
            }
            NavigationItem(tab, selectedTab == tab, action, Modifier.weight(1f))
        }
    }
}

private fun Modifier.navigationSurface(selected: MainTab) = drawWithCache {
    val inset = 8.dp.toPx()
    val top = inset + 1.dp.toPx()
    val radius = 20.dp.toPx()
    val w = size.width
    val cell = (w - inset * 2) / MainTab.entries.size
    val x = inset + cell * (selected.ordinal + 0.5f)
    val center = if (layoutDirection == LayoutDirection.Ltr) x else w - x
    // Shorten the outer shoulder at Home and Settings so it meets the corner smoothly.
    val left = maxOf(radius, center - 36.dp.toPx())
    val right = minOf(w - radius, center + 36.dp.toPx())
    val peak = top - inset
    val edge = Path().apply {
        moveTo(0f, size.height)
        lineTo(0f, top + radius)
        cubicTo(0f, top + radius * .45f, radius * .45f, top, radius, top)
        lineTo(left, top)
        cubicTo((left + center) / 2, top, (left + 2 * center) / 3, peak, center, peak)
        cubicTo((right + 2 * center) / 3, peak, (right + center) / 2, top, right, top)
        lineTo(w - radius, top)
        cubicTo(w - radius * .45f, top, w, top + radius * .45f, w, top + radius)
        lineTo(w, size.height)
    }
    val surface = Brush.verticalGradient(listOf(Color(0xFF291105), Color(0xFF1F0F07), Color(0xFF100704)))
    val rim = Brush.verticalGradient(listOf(Color(0xFFFFBD44), Color(0xFFEA941D), Color.Transparent),
        endY = top + radius * 1.6f)
    val stroke = Stroke(1.6.dp.toPx())
    onDrawBehind {
        drawPath(edge, surface)
        drawPath(edge, rim, style = stroke)
    }
}

@Composable
private fun NavigationItem(tab: MainTab, selected: Boolean, action: (() -> Unit)?, modifier: Modifier) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val color = if (selected && !pressed) Color(0xFF1A0902) else Color(0xFFFFD798)
    val highlight = when {
        pressed -> Modifier.background(Color(0xFF54290F), activeShape)
        selected -> Modifier.background(gold, activeShape)
        else -> Modifier
    }
    Box(
        modifier.fillMaxHeight().selectable(
            selected = selected, enabled = action != null, role = Role.Tab,
            interactionSource = interactions, indication = null, onClick = { action?.invoke() },
        ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(min = 56.dp).heightIn(min = 54.dp)
                .then(highlight).padding(horizontal = if (selected) 4.dp else 0.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            NavigationIcon(tab, color)
            Text(
                stringResource(tab.label), color = color,
                style = MaterialTheme.typography.labelMedium,
                fontSize = 12.sp, lineHeight = 16.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun NavigationIcon(tab: MainTab, color: Color) {
    Canvas(Modifier.size(24.dp)) {
        scale(size.width / 24f, pivot = Offset.Zero) {
            val stroke = Stroke(2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (tab) {
                MainTab.Home -> {
                    drawPath(Path().apply {
                        moveTo(3f, 11f); lineTo(12f, 3f); lineTo(21f, 11f)
                        moveTo(5.5f, 9f); lineTo(5.5f, 20f); lineTo(18.5f, 20f); lineTo(18.5f, 9f)
                    }, color, style = stroke)
                    drawLine(color, Offset(12f, 15f), Offset(12f, 20f), 3f)
                }
                MainTab.Play -> drawPath(Path().apply {
                    moveTo(6f, 5f)
                    quadraticTo(6f, 3f, 8f, 4f)
                    lineTo(20f, 11f)
                    quadraticTo(21.5f, 12f, 20f, 13f)
                    lineTo(8f, 20f)
                    quadraticTo(6f, 21f, 6f, 19f)
                    close()
                }, color)
                MainTab.Practice -> drawPath(Path().apply {
                    moveTo(2f, 9f); lineTo(12f, 4f); lineTo(22f, 9f); lineTo(12f, 13f); close()
                    moveTo(5f, 11f); lineTo(5f, 17f); lineTo(12f, 20f)
                    lineTo(19f, 17f); lineTo(19f, 11f)
                    moveTo(22f, 9f); lineTo(22f, 19f)
                }, color, style = stroke)
                MainTab.Stats -> {
                    drawLine(color, Offset(2f, 20f), Offset(22f, 20f), 2f)
                    repeat(3) {
                        val x = 5f + it * 7f
                        drawLine(color, Offset(x, 19f), Offset(x, 14f - it * 5.5f), 3.2f)
                    }
                }
                MainTab.Settings -> {
                    val origin = Offset(12f, 12f)
                    drawCircle(color, 7.5f, origin, style = stroke)
                    drawCircle(color, 2.8f, origin, style = stroke)
                    repeat(8) {
                        val angle = it * PI / 4
                        val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                        drawLine(color, origin + direction * 8f, origin + direction * 11.5f, 3f)
                    }
                }
            }
        }
    }
}

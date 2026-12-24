package com.evglukhov.twobrotherschess.ui.kit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.theme.ChessOutline
import com.evglukhov.twobrotherschess.ui.theme.ChessPrimary
import com.evglukhov.twobrotherschess.ui.theme.ChessSurface
import com.evglukhov.twobrotherschess.ui.screens.settings.LocalPlayerSettings
import com.evglukhov.twobrotherschess.ui.screens.settings.PlayerAvatar

@Composable
internal fun ChessSideDrawer(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val session = LocalPlayerSettings.current
    Row(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .width(292.dp)
                .clip(RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp))
                .background(ChessSurface)
                .border(
                    1.dp,
                    ChessOutline,
                    RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
                )
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (session != null) PlayerAvatar(session.prefs, 38.dp) else CrownMark(Modifier.size(38.dp))
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session?.prefs?.playerName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.app_name),
                        color = MaterialTheme.colorScheme.onBackground,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Canvas(Modifier.size(18.dp)) {
                        val inset = size.minDimension * 0.2f
                        drawLine(
                            ChessPrimary,
                            Offset(inset, inset),
                            Offset(size.width - inset, size.height - inset),
                            strokeWidth = size.minDimension * 0.1f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            ChessPrimary,
                            Offset(size.width - inset, inset),
                            Offset(inset, size.height - inset),
                            strokeWidth = size.minDimension * 0.1f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            listOf(
                DrawerEntry(R.string.profile, DrawerGlyph.Profile),
                DrawerEntry(R.string.achievements, DrawerGlyph.Achievements),
                DrawerEntry(R.string.saved_games, DrawerGlyph.Saved),
                DrawerEntry(R.string.help_feedback, DrawerGlyph.Help),
                DrawerEntry(R.string.about, DrawerGlyph.About)
            ).forEachIndexed { index, entry ->
                val action = if (entry.glyph == DrawerGlyph.Profile && session != null) {
                    Modifier.clickable {
                        onDismiss()
                        session.editProfile()
                    }
                } else Modifier
                DrawerRow(entry, action)
                if (index != 4) {
                    Spacer(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(ChessOutline.copy(alpha = 0.65f))
                    )
                }
            }
        }
        Spacer(
            modifier = Modifier
                .fillMaxHeight()
                .weight(1f)
                .background(Color.Black.copy(alpha = 0.68f))
                .clickable(onClick = onDismiss)
        )
    }
}

@Composable
private fun DrawerRow(entry: DrawerEntry, modifier: Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        DrawerGlyphView(entry.glyph)
        Text(
            text = stringResource(entry.label),
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            ),
            modifier = Modifier.weight(1f)
        )
        Canvas(Modifier.size(14.dp)) {
            val path = Path().apply {
                moveTo(size.width * 0.32f, size.height * 0.16f)
                lineTo(size.width * 0.68f, size.height * 0.5f)
                lineTo(size.width * 0.32f, size.height * 0.84f)
            }
            drawPath(
                path,
                ChessPrimary,
                style = Stroke(
                    width = size.minDimension * 0.12f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

@Composable
private fun DrawerGlyphView(glyph: DrawerGlyph) {
    val color = ChessPrimary
    Canvas(Modifier.size(20.dp)) {
        val stroke = Stroke(
            width = size.minDimension * 0.09f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        when (glyph) {
            DrawerGlyph.Profile -> {
                drawCircle(
                    color = color,
                    radius = size.minDimension * 0.18f,
                    center = Offset(size.width / 2f, size.height * 0.3f),
                    style = stroke
                )
                val path = Path().apply {
                    moveTo(size.width * 0.15f, size.height * 0.9f)
                    quadraticTo(size.width * 0.5f, size.height * 0.48f, size.width * 0.85f, size.height * 0.9f)
                }
                drawPath(path, color, style = stroke)
            }
            DrawerGlyph.Achievements -> {
                val path = Path().apply {
                    moveTo(size.width * 0.3f, size.height * 0.14f)
                    lineTo(size.width * 0.7f, size.height * 0.14f)
                    lineTo(size.width * 0.68f, size.height * 0.55f)
                    quadraticTo(size.width * 0.5f, size.height * 0.78f, size.width * 0.32f, size.height * 0.55f)
                    close()
                    moveTo(size.width * 0.3f, size.height * 0.24f)
                    lineTo(size.width * 0.12f, size.height * 0.24f)
                    quadraticTo(size.width * 0.1f, size.height * 0.55f, size.width * 0.36f, size.height * 0.62f)
                    moveTo(size.width * 0.7f, size.height * 0.24f)
                    lineTo(size.width * 0.88f, size.height * 0.24f)
                    quadraticTo(size.width * 0.9f, size.height * 0.55f, size.width * 0.64f, size.height * 0.62f)
                    moveTo(size.width * 0.5f, size.height * 0.68f)
                    lineTo(size.width * 0.5f, size.height * 0.86f)
                    moveTo(size.width * 0.34f, size.height * 0.88f)
                    lineTo(size.width * 0.66f, size.height * 0.88f)
                }
                drawPath(path, color, style = stroke)
            }
            DrawerGlyph.Saved -> {
                val path = Path().apply {
                    moveTo(size.width * 0.25f, size.height * 0.12f)
                    lineTo(size.width * 0.75f, size.height * 0.12f)
                    lineTo(size.width * 0.75f, size.height * 0.9f)
                    lineTo(size.width * 0.5f, size.height * 0.7f)
                    lineTo(size.width * 0.25f, size.height * 0.9f)
                    close()
                }
                drawPath(path, color, style = stroke)
            }
            DrawerGlyph.Help, DrawerGlyph.About -> {
                drawCircle(color, size.minDimension * 0.42f, center = Offset(size.width / 2f, size.height / 2f), style = stroke)
                drawLine(
                    color,
                    Offset(size.width / 2f, size.height * 0.34f),
                    Offset(size.width / 2f, size.height * 0.61f),
                    strokeWidth = size.minDimension * 0.1f,
                    cap = StrokeCap.Round
                )
                if (glyph == DrawerGlyph.Help) {
                    drawCircle(color, size.minDimension * 0.05f, center = Offset(size.width / 2f, size.height * 0.75f))
                } else {
                    drawCircle(color, size.minDimension * 0.05f, center = Offset(size.width / 2f, size.height * 0.76f))
                }
            }
        }
    }
}

@Composable
private fun CrownMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val path = Path().apply {
            moveTo(size.width * 0.12f, size.height * 0.3f)
            lineTo(size.width * 0.34f, size.height * 0.54f)
            lineTo(size.width * 0.5f, size.height * 0.15f)
            lineTo(size.width * 0.66f, size.height * 0.54f)
            lineTo(size.width * 0.88f, size.height * 0.3f)
            lineTo(size.width * 0.8f, size.height * 0.82f)
            lineTo(size.width * 0.2f, size.height * 0.82f)
            close()
        }
        drawPath(path, ChessPrimary, style = Stroke(width = size.minDimension * 0.09f))
    }
}

private data class DrawerEntry(val label: Int, val glyph: DrawerGlyph)

private enum class DrawerGlyph {
    Profile,
    Achievements,
    Saved,
    Help,
    About
}

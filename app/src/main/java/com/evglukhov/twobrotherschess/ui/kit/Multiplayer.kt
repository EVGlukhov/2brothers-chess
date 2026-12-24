package com.evglukhov.twobrotherschess.ui.kit

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evglukhov.twobrotherschess.data.bluetooth.Side
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.theme.*

internal enum class LobbyIcon {
    Back,
    Next,
    Create,
    Find,
    Search,
    History,
    Info,
    Person,
    Board,
    Refresh,
    Check,
}

@Composable
internal fun LobbySymbol(icon: LobbyIcon, tint: Color, modifier: Modifier = Modifier) {
    if (icon == LobbyIcon.Create) {
        Image(painterResource(R.drawable.create_knight), null, modifier)
        return
    }
    if (icon == LobbyIcon.Find) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                for (inset in listOf(0.03f, 0.16f)) {
                    val diameter = size.minDimension * (1f - 2 * inset)
                    for (start in listOf(-57f, 123f)) {
                        drawArc(
                            tint,
                            start,
                            114f,
                            false,
                            Offset(size.width * inset, size.height * inset),
                            androidx.compose.ui.geometry.Size(diameter, diameter),
                            style = Stroke(1.7.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                }
            }
            ChessBluetoothIcon(Modifier.fillMaxSize(0.61f), tint)
        }
        return
    }
    Canvas(modifier.size(28.dp)) {
        val u = size.minDimension / 24
        fun p(x: Int, y: Int) = Offset(x * u, y * u)
        fun line(a: Int, b: Int, c: Int, d: Int) =
            drawLine(tint, p(a, b), p(c, d), 2 * u, StrokeCap.Round)
        fun circle(x: Int, y: Int, r: Int) = drawCircle(tint, r * u, p(x, y), style = Stroke(2 * u))
        when (icon) {
            LobbyIcon.Back -> {
                line(3, 12, 21, 12)
                line(3, 12, 11, 4)
                line(3, 12, 11, 20)
            }
            LobbyIcon.Next -> {
                line(9, 6, 15, 12)
                line(9, 18, 15, 12)
            }
            LobbyIcon.Create,
            LobbyIcon.Find -> Unit
            LobbyIcon.Search -> {
                circle(10, 10, 7)
                line(15, 15, 21, 21)
            }
            LobbyIcon.Info -> {
                circle(12, 12, 10)
                line(12, 11, 12, 17)
                drawCircle(tint, 1.3f * u, p(12, 7))
            }
            LobbyIcon.History -> {
                for (i in 0..2) {
                    drawRoundRect(
                        tint,
                        p(2 + 7 * i, 13 - 5 * i),
                        androidx.compose.ui.geometry.Size(5 * u, (8 + 5 * i) * u),
                        androidx.compose.ui.geometry.CornerRadius(u),
                    )
                }
            }
            LobbyIcon.Check -> {
                line(4, 12, 10, 18)
                line(10, 18, 20, 6)
            }
            LobbyIcon.Person -> {
                circle(12, 7, 5)
                drawArc(
                    tint,
                    180f,
                    180f,
                    false,
                    p(3, 13),
                    androidx.compose.ui.geometry.Size(18 * u, 16 * u),
                    style = Stroke(2 * u),
                )
                line(3, 21, 21, 21)
            }
            LobbyIcon.Board -> {
                for (i in 0..2) for (j in 0..2) if ((i + j) % 2 == 0)
                    drawRect(
                        tint,
                        p(3 + i * 6, 3 + j * 6),
                        androidx.compose.ui.geometry.Size(6 * u, 6 * u),
                    )
            }
            LobbyIcon.Refresh -> {
                drawArc(
                    tint,
                    30f,
                    285f,
                    false,
                    p(4, 4),
                    androidx.compose.ui.geometry.Size(16 * u, 16 * u),
                    style = Stroke(2 * u),
                )
                line(19, 2, 19, 8)
                line(13, 8, 19, 8)
            }
        }
    }
}

@Composable
internal fun ChessBackButton(onClick: () -> Unit) {
    val back = stringResource(R.string.back)
    Box(
        Modifier.size(ChessUi.backSize)
            .clip(CircleShape)
            .background(ChessUi.brown)
            .border(1.dp, ChessOutline, CircleShape)
            .semantics { contentDescription = back }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        LobbySymbol(LobbyIcon.Back, ChessOnBackground, Modifier.size(28.dp))
    }
}

@Composable
internal fun MultiplayerHero(modifier: Modifier) {
    Image(painterResource(R.drawable.local_knights), null, modifier)
}

@Composable
internal fun LobbyTitle(title: String, description: String) {
    Text(
        title,
        style = if (ChessUi.compact) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
        color = ChessOnBackground,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(12.dp))
    Text(
        description,
        style = MaterialTheme.typography.bodyLarge,
        fontSize = if (ChessUi.compact) 15.sp else 17.sp,
        color = ChessOnBackground,
        textAlign = TextAlign.Center,
    )
}

@Composable
internal fun LobbyPanel(onClick: (() -> Unit)? = null, content: @Composable RowScope.() -> Unit) {
    ChessActionRow(onClick, Modifier.fillMaxWidth(), arrangement = Arrangement.spacedBy(16.dp)) {
        ProvideTextStyle(MaterialTheme.typography.bodyLarge) { content() }
    }
}

@Composable
internal fun LobbyAction(
    label: String,
    icon: LobbyIcon? = null,
    primary: Boolean = true,
    onClick: () -> Unit,
) {
    ChessActionRow(onClick, Modifier.fillMaxWidth(), primary) {
        if (icon != null) {
            LobbySymbol(icon, if (primary) ChessOnPrimary else ChessPrimary, Modifier.size(if (ChessUi.compact) 24.dp else 30.dp))
            Spacer(Modifier.width(12.dp))
        } else {
            Spacer(Modifier.width(26.dp))
        }
        Text(label, Modifier.weight(1f, fill = icon == null), textAlign = TextAlign.Center)
        if (icon == null)
            LobbySymbol(LobbyIcon.Next, LocalContentColor.current, Modifier.size(26.dp))
    }
}

internal val Side.label: Int
    get() = when (this) {
        Side.Random -> R.string.side_random
        Side.White -> R.string.side_white
        Side.Black -> R.string.side_black
    }

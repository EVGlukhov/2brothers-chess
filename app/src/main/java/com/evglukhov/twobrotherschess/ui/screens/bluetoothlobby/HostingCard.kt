package com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.data.bluetooth.Side
import com.evglukhov.twobrotherschess.ui.kit.*
import com.evglukhov.twobrotherschess.ui.theme.*

@Composable
internal fun HostingCard(side: Side, online: Boolean = false) {
    val shape = RoundedCornerShape(18.dp)
    val panel = RoundedCornerShape(14.dp)
    val surface = Brush.verticalGradient(listOf(Color(0xFF351907), Color(0xFF210E04)))
    Column(
        Modifier.widthIn(max = 440.dp).fillMaxWidth()
            .background(surface, shape).border(1.dp, ChessAccent, shape).padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val badge = Modifier.size(44.dp).border(1.dp, ChessPrimary, RoundedCornerShape(11.dp)).padding(8.dp)
        if (online) LobbySymbol(LobbyIcon.Online, ChessPrimary, badge)
        else ChessBluetoothIcon(badge, ChessPrimary)
        Spacer(Modifier.height(8.dp))
        val title = if (online) R.string.online_multiplayer else R.string.local_multiplayer
        Text(stringResource(title), color = ChessOnBackground,
            style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        val subtitle = if (online) R.string.online_host_description else R.string.hosting_description
        Text(stringResource(subtitle), color = ChessMutedText,
            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().background(Color(0xFF381906), panel)
                .border(1.dp, Color(0xFF80410D), panel).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HostingDetail(R.string.hosting_side, side.label) {
                if (side == Side.Random) ShuffleSymbol() else King(side == Side.White, 36.dp)
            }
            VerticalDivider(Modifier.height(38.dp), color = Color(0xFF985319))
            HostingDetail(R.string.hosting_device, R.string.hosting_visible) {
                Canvas(Modifier.size(32.dp)) {
                    val unit = size.width / 32
                    val origin = Offset(center.x, 26 * unit)
                    for (radius in listOf(7f, 14f)) {
                        val r = radius * unit
                        drawArc(ChessPrimary, 205f, 130f, false, origin - Offset(r, r),
                            Size(2*r, 2*r), style = Stroke(3.2f*unit, cap = StrokeCap.Round))
                    }
                    drawCircle(ChessPrimary, 2.4f * unit, origin)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            WaitingIndicator()
            Text(stringResource(R.string.waiting_for_player), color = ChessOnBackground,
                style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
internal fun RowScope.HostingDetail(label: Int, value: Int, icon: @Composable () -> Unit) {
    Row(Modifier.weight(1f).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        icon()
        Column {
            Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = ChessMutedText)
            Text(stringResource(value), style = MaterialTheme.typography.titleMedium, color = ChessOnBackground)
        }
    }
}

@Composable
internal fun WaitingIndicator() {
    val rotation by rememberInfiniteTransition(label = "Waiting").animateFloat(
        0f, 360f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "Spinner"
    )
    Canvas(Modifier.size(24.dp)) {
        val width = 2.5.dp.toPx()
        val bounds = Size(size.width - width, size.height - width)
        repeat(10) { i ->
            drawArc(ChessPrimary.copy(alpha = .35f + .07f * i), rotation + i * 36f, 14f,
                false, Offset(width / 2, width / 2), bounds, style = Stroke(width, cap = StrokeCap.Round))
        }
    }
}

@Preview(widthDp = 320)
@Composable
private fun HostingCardPreview() {
    TwoBrothersChessTheme { HostingCard(Side.White) }
}

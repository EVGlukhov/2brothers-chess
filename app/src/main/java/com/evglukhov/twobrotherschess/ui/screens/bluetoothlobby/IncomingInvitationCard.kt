package com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.data.bluetooth.Side
import com.evglukhov.twobrotherschess.ui.kit.*
import com.evglukhov.twobrotherschess.ui.theme.*

private val cardShape = RoundedCornerShape(24.dp)
private val panelShape = RoundedCornerShape(16.dp)
private val goldEdge = Brush.horizontalGradient(
    listOf(ChessAccent, ChessPrimary, Color(0xFFFFE598), ChessPrimary, ChessAccent)
)
private val panelColor = Color(0xFF301505)

@Composable
internal fun IncomingInvitationCard(
    side: Side,
    status: BluetoothLobbyStatus.IncomingInvitation,
    onDecision: (Boolean) -> Unit,
) {
    val compact = ChessUi.compact
    val background = Brush.verticalGradient(
        listOf(Color(0xFF391A07), Color(0xFF190A03), Color(0xFF291204))
    )
    Column(
        Modifier.widthIn(max = 400.dp).fillMaxWidth()
            .background(background, cardShape)
            .border(1.dp, goldEdge, cardShape)
            .padding(horizontal = if (compact) 14.dp else 22.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PlayersIcon()
            Text(
                stringResource(R.string.incoming_invitation),
                style = MaterialTheme.typography.titleLarge,
                color = ChessOnBackground,
                textAlign = TextAlign.Center,
            )
        }
        Row(
            Modifier.fillMaxWidth().background(panelColor, panelShape)
                .border(1.dp, ChessOutline, panelShape).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HostingDetail(R.string.hosting_side, side.label) {
                InvitationPiece(side)
            }
            VerticalDivider(Modifier.height(38.dp), color = Color(0xFF764319))
            HostingDetail(R.string.invitation_connection, R.string.invitation_nearby) {
                LobbySymbol(LobbyIcon.Find, ChessPrimary, Modifier.size(28.dp))
            }
        }
        if (status.isSendingDecision) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 132.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier.fillMaxWidth().background(panelColor, panelShape)
                        .border(1.dp, ChessOutline, panelShape).padding(16.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WaitingIndicator()
                    Text(
                        stringResource(
                            if (status.sendingAcceptance == true) R.string.invitation_connecting
                            else R.string.sending_invitation_decision
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = ChessOnBackground,
                    )
                }
            }
        } else {
            Text(
                stringResource(R.string.player_wants_to_play),
                style = MaterialTheme.typography.bodyMedium,
                color = ChessOnBackground,
                textAlign = TextAlign.Center,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InvitationButton(primary = true, label = R.string.accept) { onDecision(true) }
                InvitationButton(primary = false, label = R.string.decline) { onDecision(false) }
            }
        }
    }
}

@Composable
private fun InvitationButton(primary: Boolean, label: Int, onClick: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val fill = when {
        primary && pressed -> Color(0xFFDC8E04)
        primary -> ChessPrimary
        pressed -> panelColor
        else -> Color.Transparent
    }
    val surface = if (primary && !pressed) {
        Modifier.background(Brush.verticalGradient(listOf(Color(0xFFFFD35E), Color(0xFFF9A900))))
    } else Modifier.background(fill)
    val color = if (primary) ChessOnPrimary else ChessOnBackground
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).then(surface)
            .border(1.dp, ChessPrimary, CircleShape)
            .clickable(interactionSource = interactions, indication = null, role = Role.Button, onClick = onClick)
            .heightIn(min = if (ChessUi.compact) 48.dp else 56.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        if (primary) LobbySymbol(LobbyIcon.Check, color, Modifier.size(24.dp))
        Text(stringResource(label), style = MaterialTheme.typography.titleMedium, color = color)
    }
}

@Composable
internal fun InvitationDeclined() {
    val color = Color(0xFFE95242)
    val background = Color(0xFF39100B)
    Row(
        Modifier.widthIn(max = 400.dp).fillMaxWidth().background(background, panelShape)
            .border(1.dp, color, panelShape).padding(16.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
    ) {
        Box(Modifier.size(36.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(14.dp)) {
                drawLine(ChessOnPrimary, Offset.Zero, Offset(size.width, size.height), 3.dp.toPx())
                drawLine(ChessOnPrimary, Offset(size.width, 0f), Offset(0f, size.height), 3.dp.toPx())
            }
        }
        Column {
            Text(
                stringResource(R.string.invitation_declined),
                color = ChessOnBackground, style = MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(R.string.invitation_rejected),
                color = ChessOnBackground, style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun PlayersIcon() {
    Canvas(Modifier.size(28.dp)) {
        scale(size.width / 28, pivot = Offset.Zero) {
            val stroke = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawCircle(ChessPrimary, 4.5f, Offset(10f, 9f), style = stroke)
            drawPath(Path().apply {
                moveTo(1.5f, 23f)
                lineTo(1.5f, 20f)
                cubicTo(1.5f, 14f, 18.5f, 14f, 18.5f, 20f)
                lineTo(18.5f, 23f)
                close()
                moveTo(18f, 6f)
                cubicTo(24f, 5f, 24f, 14f, 18f, 13f)
                moveTo(21f, 16f)
                quadraticTo(26f, 17f, 26f, 20f)
                lineTo(26f, 22f)
                lineTo(22f, 22f)
            }, ChessPrimary, style = stroke)
        }
    }
}

@Composable
private fun InvitationPiece(side: Side) {
    Canvas(Modifier.size(32.dp)) {
        scale(size.width / 32, pivot = Offset.Zero) {
            val piece = Path().apply {
                moveTo(4f, 30f)
                lineTo(6f, 25f)
                cubicTo(1f, 14f, 7f, 6f, 17f, 5f)
                lineTo(20f, 1.5f)
                lineTo(21f, 6f)
                lineTo(28f, 13f)
                quadraticTo(28f, 18f, 24f, 17f)
                lineTo(17f, 14f)
                cubicTo(17f, 20f, 27f, 21f, 27f, 30f)
                close()
            }
            val white = side == Side.White
            drawPath(piece, if (white) ChessOnBackground else ChessBackground)
            drawPath(piece, ChessOnBackground, style = Stroke(1.4f, join = StrokeJoin.Round))
            drawCircle(if (white) ChessBackground else ChessOnBackground, 1f, Offset(20f, 9f))
        }
    }
}

@Preview(widthDp = 320)
@Composable
private fun IncomingInvitationPreview() {
    TwoBrothersChessTheme {
        IncomingInvitationCard(Side.Black, BluetoothLobbyStatus.IncomingInvitation()) {}
    }
}

package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.data.bluetooth.VoiceChat
import com.evglukhov.twobrotherschess.ui.screens.settings.AppPreferences
import com.evglukhov.twobrotherschess.ui.screens.settings.Preference
import com.evglukhov.twobrotherschess.ui.theme.ChessOnBackground
import com.evglukhov.twobrotherschess.ui.theme.ChessOnPrimary
import com.evglukhov.twobrotherschess.ui.theme.ChessPrimary
import com.evglukhov.twobrotherschess.ui.theme.ChessSurface
import kotlinx.coroutines.delay

private const val INVITE_MS = 5_000L
private const val PULSE_MS = 900
private const val MIN_ALPHA = .06f
private const val MAX_ALPHA = .22f

internal class VoiceInvitation {
    var joinRequested by mutableStateOf(false)
    var unread by mutableStateOf(true)
        private set
    var banner by mutableStateOf(true)
        private set

    fun later() {
        banner = false
    }

    fun read() {
        later()
        unread = false
    }
}

@Composable
internal fun rememberVoiceInvitation(chat: VoiceChat, open: Boolean, prefs: AppPreferences): VoiceInvitation? {
    val peer by chat.peerEnabled.collectAsState()
    val joined by chat.enabled.collectAsState()
    if (!peer || prefs[Preference.VoiceEnabled] == 0) return null
    val invitation = remember(chat) { VoiceInvitation().apply { if (open || joined) read() } }
    LaunchedEffect(invitation, open, joined) {
        if (open || joined) invitation.read()
    }
    return invitation
}

@Suppress("FunctionNaming")
@Composable
internal fun VoiceInvitationBanner(
    invitation: VoiceInvitation,
    opponent: String,
    available: Boolean,
    modifier: Modifier,
    join: () -> Unit,
) {
    val visible = available && invitation.banner
    LaunchedEffect(visible, invitation) {
        if (visible) {
            delay(INVITE_MS)
            invitation.later()
        }
    }
    AnimatedVisibility(visible, modifier, enter = fadeIn(), exit = fadeOut()) {
        Surface(
            modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite },
            color = ChessSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, ChessPrimary),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TabIcon(GameTab.Voice, ChessPrimary)
                    Text(stringResource(R.string.voice_invite_message, opponent), color = ChessOnBackground,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = invitation::later) {
                        Text(stringResource(R.string.voice_invite_later), color = ChessOnBackground)
                    }
                    Button(onClick = join, colors = ButtonDefaults.buttonColors(ChessPrimary, ChessOnPrimary)) {
                        Text(stringResource(R.string.voice_invite_join))
                    }
                }
            }
        }
    }
}

@Composable
internal fun Modifier.voicePulse(active: Boolean): Modifier {
    if (!active) return this
    val label = stringResource(R.string.voice_peer_joined)
    val pulse = rememberInfiniteTransition(label = "voice invitation")
    val alpha by pulse.animateFloat(
        MIN_ALPHA, MAX_ALPHA, infiniteRepeatable(tween(PULSE_MS), RepeatMode.Reverse), label = "gold highlight"
    )
    return semantics { stateDescription = label }.drawWithContent {
        drawRect(ChessPrimary, alpha = alpha)
        drawContent()
        val inset = 9.dp.toPx()
        drawCircle(ChessPrimary, 4.dp.toPx(), Offset(size.width - inset, inset))
    }
}

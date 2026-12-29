package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.core.net.toUri
import com.evglukhov.twobrotherschess.ui.kit.LocalAudio
import com.evglukhov.twobrotherschess.ui.kit.Cue
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.semantics.*
import kotlin.math.roundToInt
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.data.voice.VoiceChat
import com.evglukhov.twobrotherschess.data.voice.VoiceStatus
import com.evglukhov.twobrotherschess.data.voice.VoiceTransport
import com.evglukhov.twobrotherschess.ui.kit.ChessPrimaryButton
import com.evglukhov.twobrotherschess.ui.screens.settings.*
import com.evglukhov.twobrotherschess.ui.theme.*
import kotlinx.coroutines.flow.collectLatest

private val liveColor = Color(0xFF81CC65)
private const val mic = Manifest.permission.RECORD_AUDIO

@Composable
internal fun rememberVoice(transport: VoiceTransport, available: Boolean): VoiceChat? {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    if (!available) return null
    val chat = remember(transport) { VoiceChat(context, transport) }
    val prefs = LocalPlayerSettings.current?.prefs ?: return null
    LaunchedEffect(chat, prefs) {
        chat.configure(prefs.voiceOptions())
        if (prefs[Preference.VoiceEnabled] == 0) chat.stop()
    }
    LaunchedEffect(chat) {
        if (prefs[Preference.VoiceEnabled] == 1 && prefs[Preference.VoiceAutoJoin] == 1 &&
            context.checkSelfPermission(mic) == PackageManager.PERMISSION_GRANTED) chat.enabled.value = true
    }
    DisposableEffect(owner, chat) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) chat.stop()
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            chat.stop()
        }
    }
    LaunchedEffect(chat, transport) {
        try {
            chat.enabled.collect { transport.announce(it) }
        } finally {
            transport.announce(false)
        }
    }
    val audio = LocalAudio.current
    LaunchedEffect(transport, owner) {
        var announced = false
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            transport.peerEnabled.collect { enabled ->
                if (enabled && !announced) {
                    audio.play(Cue.VoiceJoin)
                } else if (!enabled && announced) {
                    audio.play(Cue.VoiceLeave)
                }
                announced = enabled
            }
        }
    }
    LaunchedEffect(chat, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            chat.enabled.collectLatest { if (it) chat.run() }
        }
    }
    return chat
}

@Composable
internal fun VoiceIndicator(chat: VoiceChat, open: () -> Unit) {
    val s by chat.state.collectAsState()
    val live = s.status == VoiceStatus.Live
    val color = when {
        !live -> ChessMutedText
        s.muted -> Color(0xFFFF765C)
        else -> liveColor
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        VoiceButton(chat, open)
        TextButton(open) {
        Spacer(Modifier.width(5.dp))
        Text(stringResource(when {
            !live -> R.string.voice_tab
            s.muted -> R.string.voice_mic_off
            else -> R.string.voice_mic_on
        }), color = color, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun Meter(level: Float, bars: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(bars) { i ->
            Box(Modifier.width(4.dp).height((9 + i % 5 * 3).dp).background(
                if (level * bars > i) liveColor else ChessOutline, RoundedCornerShape(2.dp)))
        }
    }
}

@Composable
private fun Person(prefs: AppPreferences, title: String, level: Float, muted: Boolean) {
    Column(Modifier.width(86.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        PlayerAvatar(prefs, 40.dp)
        Text(title, color = ChessOnBackground, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium)
        if (muted) TabIcon(GameTab.Voice, Color(0xFFFF765C), muted = true) else Meter(level, 7)
    }
}

@Composable
internal fun VoicePanel(
    chat: VoiceChat,
    me: AppPreferences,
    opponent: String,
    avatar: Int,
    invitation: VoiceInvitation? = null,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val s by chat.state.collectAsState()
    val enabled by chat.enabled.collectAsState()
    var permanent by remember { mutableStateOf(false) }
    var rationale by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var routes by remember { mutableStateOf(false) }
    val session = LocalPlayerSettings.current
    val push = me[Preference.PushToTalk] == 1
    if (settings && session != null) {
        CompositionLocalProvider(LocalVoiceBusy provides enabled) {
            SettingsDialog(Setting.Voice, session.prefs, session.version, { settings = false }) {
                session.save(it)
                settings = false
            }
        }
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) chat.enabled.value = true else {
            permanent = activity?.shouldShowRequestPermissionRationale(mic) == false
            chat.stop(VoiceStatus.Denied)
        }
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!enabled) {
            if (session != null) TextButton({ settings = true }) { Text(stringResource(R.string.audio_voice)) }
            if (me[Preference.VoiceEnabled] == 0) {
                Text(stringResource(R.string.voice_disabled), color = ChessMutedText)
                return@Column
            }
            Text(stringResource(when {
                rationale || s.status == VoiceStatus.Denied -> R.string.voice_permission
                s.status == VoiceStatus.Failed -> R.string.voice_failed
                else -> R.string.voice_hint
            }), textAlign = TextAlign.Center, color = ChessOnBackground)
            val join: () -> Unit = {
                when {
                    context.checkSelfPermission(mic) == PackageManager.PERMISSION_GRANTED -> chat.enabled.value = true
                    permanent -> context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        "package:${context.packageName}".toUri()))
                    !rationale && activity?.shouldShowRequestPermissionRationale(mic) == true -> rationale = true
                    else -> request.launch(mic)
                }
            }
            LaunchedEffect(invitation) {
                if (invitation?.joinRequested == true) {
                    invitation.joinRequested = false
                    if (chat.peerEnabled.value) join()
                }
            }
            ChessPrimaryButton(join, Modifier.fillMaxWidth()) {
                Text(stringResource(when {
                    permanent && context.checkSelfPermission(mic) != PackageManager.PERMISSION_GRANTED -> R.string.voice_open
                    rationale || s.status == VoiceStatus.Failed -> R.string.voice_retry
                    else -> R.string.voice_join
                }))
            }
            return@Column
        }
        val live = s.status == VoiceStatus.Live
        Text(stringResource(if (live) R.string.voice_live else R.string.voice_waiting),
            color = if (live) liveColor else ChessPrimary)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly) {
            Person(me, stringResource(R.string.voice_you), s.local, s.muted)
            Meter(maxOf(s.local, s.remote), 11)
            Person(remember(opponent, avatar) { AppPreferences(playerName = opponent).updated(Preference.Avatar, avatar) },
                opponent, s.remote, s.peerMuted)
        }
        if (s.peerMuted || s.peerSilent) Text(stringResource(
            if (s.peerSilent) R.string.voice_peer_silent else R.string.voice_peer_muted), color = ChessMutedText)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            @Composable fun RowScope.control(label: Int, active: Boolean, icon: String, action: () -> Unit) {
                val shape = RoundedCornerShape(12.dp)
                val tint = if (active) ChessOnPrimary else ChessOnBackground
                Column(Modifier.weight(1f).clip(shape).border(1.dp, ChessOutline, shape)
                    .background(if (active) ChessPrimary else Color.Transparent)
                    .then(if (icon.isEmpty() && push) Modifier.holdToTalk(chat) else Modifier.clickable(onClick = action))
                    .heightIn(min = 66.dp).padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    if (icon.isEmpty()) TabIcon(GameTab.Voice, tint, muted = s.muted)
                    else Text(icon, color = tint, style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(label), style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center, color = tint)
                }
            }
            control(if (push) R.string.voice_hold else if (s.muted) R.string.voice_unmute else R.string.voice_mute, !s.muted, "") { chat.mute() }
            control(if (s.silent) R.string.voice_listen else R.string.voice_sound, !s.silent, if (s.silent) "×" else "◖))") { chat.silence() }
            control(R.string.voice_output, routes, "◉") { routes = !routes; settings = false }
            control(R.string.voice_settings, settings, "⚙") { settings = !settings; routes = false }
        }
        if (routes && live) {
            @Composable fun device(id: Int, label: String) {
                Row(Modifier.fillMaxWidth().clickable { chat.route(id) }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(id == s.route, { chat.route(id) })
                    Text(label, color = ChessOnBackground)
                }
            }
            device(0, stringResource(R.string.voice_system))
            if (Build.VERSION.SDK_INT >= 31) {
                for (d in chat.devices()) device(d.id, when (d.type) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> stringResource(R.string.voice_speaker)
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> stringResource(R.string.voice_phone)
                    else -> d.productName.toString().ifBlank { stringResource(R.string.voice_headset) }
                })
            } else device(-1, stringResource(R.string.voice_speaker))
            if (s.routeFailed) Text(stringResource(R.string.voice_route_error), color = ChessPrimary)
        }
        TextButton({ chat.stop() }) { Text(stringResource(R.string.voice_leave)) }
    }
}

internal fun Modifier.holdToTalk(chat: VoiceChat) = pointerInput(chat) {
    detectTapGestures(onPress = {
        chat.hold(true)
        try { tryAwaitRelease() } finally { chat.hold(false) }
    })
}

@Composable
private fun VoiceButton(chat: VoiceChat, open: () -> Unit) {
    val s by chat.state.collectAsState()
    val push = LocalPlayerSettings.current?.prefs?.get(Preference.PushToTalk) == 1
    val live = s.status == VoiceStatus.Live
    val color = when {
        s.status == VoiceStatus.Failed || s.status == VoiceStatus.Denied -> Color(0xFFFF765C)
        !live -> ChessMutedText
        s.muted -> Color(0xFFFF765C)
        s.local > .05f -> liveColor
        else -> ChessPrimary
    }
    val label = stringResource(when {
        !live -> R.string.voice_title
        push -> R.string.voice_hold
        s.muted -> R.string.voice_unmute
        else -> R.string.voice_mute
    })
    Box(Modifier.size(48.dp).clip(CircleShape).background(ChessSurface).border(1.dp, color, CircleShape)
        .semantics { contentDescription = label; onClick { open(); true } }
        .pointerInput(chat, live, push) {
            detectTapGestures(
                onDoubleTap = { open() },
                onTap = { if (!live) open() else if (!push) chat.mute() },
                onPress = {
                    if (push && live) {
                        chat.hold(true)
                        try { tryAwaitRelease() } finally { chat.hold(false) }
                    }
                }
            )
        }, contentAlignment = Alignment.Center) {
        TabIcon(GameTab.Voice, color, muted = live && s.muted)
    }
}

@Composable
internal fun CompactVoice(chat: VoiceChat, open: () -> Unit) {
    val enabled by chat.enabled.collectAsState()
    if (!enabled) return
    val s by chat.state.collectAsState()
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).background(ChessSurface, RoundedCornerShape(18.dp))
        .padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween) {
        VoiceButton(chat, open)
        Meter(maxOf(s.local, s.remote), 8)
        TextButton({ chat.silence() }) {
            Text(stringResource(if (s.silent) R.string.voice_listen else R.string.voice_sound))
        }
        TextButton(open) { Text(stringResource(R.string.voice_tab) + " ⌃") }
    }
}

@Composable
internal fun FloatingVoice(chat: VoiceChat, open: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = (constraints.maxWidth - with(androidx.compose.ui.platform.LocalDensity.current) { 56.dp.roundToPx() }).coerceAtLeast(0)
        val height = (constraints.maxHeight - with(androidx.compose.ui.platform.LocalDensity.current) { 56.dp.roundToPx() }).coerceAtLeast(0)
        var at by remember(width, height) { mutableStateOf(Offset(width.toFloat(), height * .8f)) }
        Box(Modifier.offset { IntOffset(at.x.roundToInt(), at.y.roundToInt()) }
            .pointerInput(width, height) {
                detectDragGestures { event, delta ->
                    event.consume()
                    at = Offset((at.x + delta.x).coerceIn(0f, width.toFloat()),
                        (at.y + delta.y).coerceIn(0f, height.toFloat()))
                }
            }) { VoiceButton(chat, open) }
    }
}

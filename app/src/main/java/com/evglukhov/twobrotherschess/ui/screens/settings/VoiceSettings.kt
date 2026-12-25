package com.evglukhov.twobrotherschess.ui.screens.settings

import androidx.core.net.toUri
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.*
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.data.bluetooth.SpeechGate
import com.evglukhov.twobrotherschess.data.bluetooth.VoiceOptions as AudioOptions
import com.evglukhov.twobrotherschess.ui.theme.*
import kotlinx.coroutines.*
import kotlin.math.abs

internal val LocalVoiceBusy = compositionLocalOf { false }

internal fun AppPreferences.voiceOptions() = AudioOptions(
    push = this[Preference.PushToTalk] == 1,
    echo = this[Preference.EchoFilter] == 1,
    noise = this[Preference.NoiseFilter] == 1,
    gain = this[Preference.MicLevel],
    volume = this[Preference.VoiceLevel],
    sensitivity = this[Preference.Sensitivity],
    inputType = this[Preference.InputType],
    rememberOutput = this[Preference.RememberOutput] == 1,
)

@Composable
internal fun VoiceOptions(prefs: AppPreferences, set: (Preference, Int) -> Unit) {
    val context = LocalContext.current
    val audio = context.getSystemService(AudioManager::class.java)
    var advanced by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    @Composable fun toggle(key: Preference, label: Int) {
        val checked = prefs[key] == 1
        Row(Modifier.fillMaxWidth().heightIn(min = 50.dp)
            .toggleable(checked, role = Role.Switch) { set(key, if (it) 1 else 0) },
            verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(label), Modifier.weight(1f).padding(end = 8.dp), color = ChessOnBackground)
            GoldSwitch(checked, null)
        }
    }
    @Composable fun slider(key: Preference, label: Int) {
        Row(Modifier.fillMaxWidth()) {
            Text(stringResource(label), Modifier.weight(1f), color = ChessOnBackground)
            Text("${prefs[key]}%", color = ChessPrimary)
        }
        VolumeSlider(prefs[key], { set(key, it) })
    }
    @Composable fun section(title: Int) {
        Text(stringResource(title), Modifier.fillMaxWidth().padding(vertical = 10.dp),
            color = ChessPrimary, style = MaterialTheme.typography.titleMedium)
    }
    @Composable fun choices(key: Preference, labels: List<Int>) {
        labels.chunked(2).forEachIndexed { row, items ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items.forEachIndexed { index, label ->
                    val id = row * 2 + index
                    val selected = prefs[key] == id
                    Box(Modifier.weight(1f).heightIn(min = 54.dp)
                        .background(if (selected) ChessSurfaceVariant else ChessSurface, shape)
                        .border(if (selected) 2.dp else 1.dp, if (selected) ChessPrimary else ChessOutline, shape)
                        .clickable { set(key, id) }.padding(6.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(label), color = if (selected) ChessPrimary else ChessOnBackground,
                            textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
    toggle(Preference.VoiceEnabled, R.string.voice_title)
    if (prefs[Preference.VoiceEnabled] == 0) return
    choices(Preference.PushToTalk, listOf(R.string.voice_activity, R.string.voice_push))
    val devices = remember(audio) {
        runCatching { audio?.getDevices(AudioManager.GET_DEVICES_INPUTS).orEmpty().filter {
            it.type in listOf(AudioDeviceInfo.TYPE_BUILTIN_MIC, AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO) ||
                (android.os.Build.VERSION.SDK_INT >= 31 && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
        }.distinctBy { it.type } }.getOrDefault(emptyList())
    }
    val input = devices.find { it.type == prefs[Preference.InputType] }
    var menu by remember { mutableStateOf(false) }
    Box {
        TextButton({ menu = true }, Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.voice_input) + " · " +
                (input?.productName?.toString() ?: stringResource(R.string.voice_system)) + " ▾")
        }
        DropdownMenu(menu, { menu = false }) {
            DropdownMenuItem({ Text(stringResource(R.string.voice_system)) }, { set(Preference.InputType, 0); menu = false })
            devices.forEach { device ->
                DropdownMenuItem({ Text(device.productName.toString()) }, { set(Preference.InputType, device.type); menu = false })
            }
        }
    }
    toggle(Preference.NoiseFilter, R.string.voice_noise)
    toggle(Preference.EchoFilter, R.string.voice_echo)
    section(R.string.voice_levels)
    slider(Preference.MicLevel, R.string.voice_gain)
    slider(Preference.VoiceLevel, R.string.voice_volume)
    TextButton({ advanced = !advanced }, Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.voice_advanced) + if (advanced) " ▴" else " ▾")
    }
    if (advanced) {
        if (prefs[Preference.PushToTalk] == 0) slider(Preference.Sensitivity, R.string.voice_sensitivity)
        toggle(Preference.RememberOutput, R.string.voice_remember)
        toggle(Preference.VoiceAutoJoin, R.string.voice_auto)
        Text(stringResource(R.string.voice_auto_hint), color = ChessMutedText, style = MaterialTheme.typography.bodySmall)
        section(R.string.voice_placement)
        choices(Preference.VoicePlacement, listOf(R.string.voice_bottom, R.string.voice_float,
            R.string.voice_top, R.string.voice_hide))
        if (LocalVoiceBusy.current) Text(stringResource(R.string.voice_no_test), color = ChessMutedText)
        else MicrophoneTest(prefs.voiceOptions(), input)
    }
}

@Composable
private fun MicrophoneTest(options: AudioOptions, input: AudioDeviceInfo?) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val owner = LocalLifecycleOwner.current
    val permission = Manifest.permission.RECORD_AUDIO
    var testing by remember { mutableStateOf(false) }
    var level by remember { mutableFloatStateOf(0f) }
    var message by remember { mutableIntStateOf(0) }
    var permanent by remember { mutableStateOf(false) }
    val latest by rememberUpdatedState(options)
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        testing = granted
        if (!granted) {
            message = R.string.voice_permission
            permanent = activity?.shouldShowRequestPermissionRationale(permission) == false
        }
    }
    LaunchedEffect(testing, input, owner) {
        if (!testing) return@LaunchedEffect
        message = 0
        try {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                try {
                    withContext(Dispatchers.IO) {
                        if (context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED)
                            throw SecurityException()
                        val channel = AudioFormat.CHANNEL_IN_MONO
                        val format = AudioFormat.ENCODING_PCM_16BIT
                        val record = AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, 16000, channel,
                            format, maxOf(6400, AudioRecord.getMinBufferSize(16000, channel, format)))
                        try {
                            if (input != null) record.setPreferredDevice(input)
                            record.startRecording()
                            val pcm = ShortArray(320)
                            val gate = SpeechGate()
                            repeat(250) {
                                ensureActive()
                                check(record.read(pcm, 0, pcm.size) == pcm.size)
                                gate.process(pcm, latest)
                                level = (pcm.maxOf { abs(it.toInt()) } / 12000f).coerceAtMost(1f)
                            }
                        } finally { record.release() }
                    }
                } finally { testing = false }
            }
        } catch (e: CancellationException) { throw e }
        catch (_: SecurityException) { message = R.string.voice_permission }
        catch (_: RuntimeException) { message = R.string.voice_failed }
    }
    if (message != 0) Text(stringResource(message), color = ChessMutedText)
    if (testing) LinearProgressIndicator(progress = { level }, modifier = Modifier.fillMaxWidth())
    TextButton({
        when {
            testing -> testing = false
            context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED -> testing = true
            permanent -> context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                "package:${context.packageName}".toUri()))
            activity?.shouldShowRequestPermissionRationale(permission) == true && message == 0 ->
                message = R.string.voice_permission
            else -> request.launch(permission)
        }
    }) {
        Text(stringResource(when {
            testing -> R.string.voice_testing
            permanent && context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED -> R.string.voice_open
            else -> R.string.voice_test
        }))
    }
}

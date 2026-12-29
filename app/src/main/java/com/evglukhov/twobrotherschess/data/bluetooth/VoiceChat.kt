package com.evglukhov.twobrotherschess.data.bluetooth

import androidx.core.content.edit
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.*
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import java.io.DataInputStream
import java.io.IOException
import java.io.OutputStream
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

internal enum class VoiceStatus { Off, Waiting, Live, Failed, Denied }
internal data class VoiceState(
    val status: VoiceStatus = VoiceStatus.Off,
    val muted: Boolean = false,
    val silent: Boolean = false,
    val volume: Float = .8f,
    val local: Float = 0f,
    val remote: Float = 0f,
    val peerMuted: Boolean = false,
    val peerSilent: Boolean = false,
    val route: Int = 0,
    val routeFailed: Boolean = false,
)

@Suppress("DEPRECATION")
internal class VoiceChat(context: Context, private val match: PeerGame) {
    private val app = context.applicationContext
    private val audio = checkNotNull(app.getSystemService(AudioManager::class.java))
    private val data = MutableStateFlow(VoiceState())
    val state = data.asStateFlow()
    val enabled = MutableStateFlow(false)
    val peerEnabled = match.peerVoice

    private val storage = app.getSharedPreferences("voice_route", Context.MODE_PRIVATE)
    @Volatile private var options = VoiceOptions()
    val push get() = options.push

    fun configure(next: VoiceOptions) {
        val changed = next.push != options.push
        options = next
        if (!next.rememberOutput) storage.edit { clear() }
        data.update { it.copy(volume = next.volume / 100f, muted = if (changed) next.push else it.muted) }
    }

    fun hold(pressed: Boolean) {
        if (push) data.update { it.copy(muted = !pressed, local = 0f) }
    }

    fun mute() = data.update { it.copy(muted = !it.muted, local = 0f) }
    fun silence() = data.update { it.copy(silent = !it.silent) }
    fun volume(value: Float) = data.update { it.copy(volume = value.coerceIn(0f, 1f)) }
    fun stop(status: VoiceStatus = VoiceStatus.Off) {
        enabled.value = false
        data.update { VoiceState(status, volume = it.volume, muted = push) }
    }

    fun devices(): List<AudioDeviceInfo> = if (Build.VERSION.SDK_INT >= 31) {
        runCatching { audio.availableCommunicationDevices }.getOrDefault(emptyList())
    } else emptyList()

    fun route(id: Int) {
        if (data.value.status != VoiceStatus.Live) return
        val ok = runCatching {
            if (Build.VERSION.SDK_INT >= 31) {
                if (id == 0) {
                    audio.clearCommunicationDevice()
                    true
                } else devices().find { it.id == id }?.let { audio.setCommunicationDevice(it) } == true
            } else {
                audio.isSpeakerphoneOn = id == -1
                true
            }
        }.getOrDefault(false)
        if (ok && options.rememberOutput) {
            val type = if (id == -1) -1 else devices().find { it.id == id }?.type ?: 0
            storage.edit { putInt("type", type) }
        }
        data.update { it.copy(route = if (ok) id else it.route, routeFailed = !ok) }
    }

    suspend fun run() = withContext(Dispatchers.IO) {
        try {
            while (isActive && enabled.value) {
                data.update { it.copy(status = VoiceStatus.Waiting, local = 0f, remote = 0f) }
                try {
                    match.voiceLink(app, ::duplex)
                } catch (_: IOException) {
                    ensureActive()
                    data.update { it.copy(status = VoiceStatus.Waiting, local = 0f, remote = 0f,
                        peerMuted = false, peerSilent = false) }
                    delay(1000)
                }
            }
        } catch (_: SecurityException) {
            stop(VoiceStatus.Denied)
        } catch (e: CancellationException) {
            throw e
        } catch (_: RuntimeException) {
            stop(VoiceStatus.Failed)
        }
    }

    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()

    private suspend fun duplex(input: DataInputStream, output: OutputStream) = coroutineScope {
        if (app.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            throw SecurityException()
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { if (it < 0) stop() }.build()
        val oldMode = audio.mode
        val oldSpeaker = audio.isSpeakerphoneOn
        val oldDevice = if (Build.VERSION.SDK_INT >= 31) audio.communicationDevice else null
        check(audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        var record: AudioRecord? = null
        var track: AudioTrack? = null
        var echo: AcousticEchoCanceler? = null
        var noise: NoiseSuppressor? = null
        try {
            audio.mode = AudioManager.MODE_IN_COMMUNICATION
            val rate = VoiceFrame.RATE
            val format = AudioFormat.ENCODING_PCM_16BIT
            val size = VoiceFrame.SAMPLES * 8
            val capture = AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, rate,
                AudioFormat.CHANNEL_IN_MONO, format,
                maxOf(size, AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, format)))
            record = capture
            check(capture.state == AudioRecord.STATE_INITIALIZED)
            echo = runCatching { AcousticEchoCanceler.create(capture.audioSessionId) }.getOrNull()
            noise = runCatching { NoiseSuppressor.create(capture.audioSessionId) }.getOrNull()

            val player = AudioTrack.Builder().setAudioAttributes(attributes)
                .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(format)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(size, AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, format)))
                .setTransferMode(AudioTrack.MODE_STREAM).build()
            track = player
            player.play()
            data.update { it.copy(status = VoiceStatus.Live) }
            val preferred = if (options.rememberOutput) storage.getInt("type", 0) else 0
            val outputId = if (preferred == -1) -1 else devices().find { it.type == preferred }?.id
            if (outputId != null) route(outputId) else if (data.value.route != 0) route(data.value.route)
            coroutineScope {
                // Closing either stream unblocks its sibling on the same socket.
                launch {
                    try {
                        transmit(capture, output, echo, noise)
                    } finally {
                        tryAudioOperation("close output") { output.close() }
                    }
                }
                launch {
                    try {
                        listen(player, input)
                    } finally {
                        tryAudioOperation("close input") { input.close() }
                    }
                }
            }
        } finally {
            tryAudioOperation("stop recording") { record?.stop() }
            tryAudioOperation("release echo canceller") { echo?.release() }
            tryAudioOperation("release noise suppressor") { noise?.release() }
            tryAudioOperation("release recorder") { record?.release() }
            tryAudioOperation("release player") { track?.release() }
            tryAudioOperation("restore audio route") {
                if (Build.VERSION.SDK_INT >= 31) {
                    audio.clearCommunicationDevice()
                    if (oldMode == AudioManager.MODE_IN_COMMUNICATION && oldDevice != null)
                        audio.setCommunicationDevice(oldDevice)
                } else audio.isSpeakerphoneOn = oldSpeaker
            }
            tryAudioOperation("restore audio mode") { audio.mode = oldMode }
            audio.abandonAudioFocusRequest(focus)
        }
    }

    private inline fun tryAudioOperation(operation: String, block: () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: java.io.IOException) {
            android.util.Log.w("VoiceChat", "Could not $operation", e)
        } catch (e: IllegalStateException) {
            android.util.Log.w("VoiceChat", "Could not $operation", e)
        } catch (e: IllegalArgumentException) {
            android.util.Log.w("VoiceChat", "Could not $operation", e)
        } catch (e: SecurityException) {
            android.util.Log.w("VoiceChat", "Could not $operation", e)
        } catch (e: UnsupportedOperationException) {
            android.util.Log.w("VoiceChat", "Could not $operation", e)
        }
    }

    private fun level(pcm: ShortArray) = sqrt(pcm.maxOf { abs(it.toInt()) } / 16000f).coerceAtMost(1f)

    private suspend fun transmit(record: AudioRecord, output: OutputStream,
        echo: AcousticEchoCanceler?, noise: NoiseSuppressor?) {
        val gate = SpeechGate()
        var applied: VoiceOptions? = null
        val samples = ShortArray(VoiceFrame.SAMPLES)
        val packet = ByteArray(VoiceFrame.SIZE)
        var count = 0
        while (currentCoroutineContext().isActive && enabled.value) {
            val next = options
            if (next != applied) {
                tryAudioOperation("configure echo cancellation") { echo?.enabled = next.echo }
                tryAudioOperation("configure noise suppression") { noise?.enabled = next.noise }
                if (applied?.inputType != next.inputType) tryAudioOperation("select microphone") {
                    val device = audio.getDevices(AudioManager.GET_DEVICES_INPUTS).find { it.type == next.inputType }
                    record.setPreferredDevice(device)
                }
                applied = next
            }
            if (data.value.muted) {
                if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) record.stop()
                samples.fill(0)
                delay(20)
            } else {
                if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    record.startRecording()
                    check(record.recordingState == AudioRecord.RECORDSTATE_RECORDING)
                }
                check(record.read(samples, 0, samples.size, AudioRecord.READ_BLOCKING) == samples.size)
            }
            currentCoroutineContext().ensureActive()
            if (!enabled.value) break
            val s = data.value
            gate.process(samples, next)
            VoiceFrame.encode(samples, packet, s.muted, s.silent)
            output.write(packet)
            if (++count % 4 == 0) data.update { it.copy(local = if (it.muted) 0f else level(samples)) }
        }
    }

    private suspend fun listen(player: AudioTrack, input: DataInputStream) {
        val samples = ShortArray(VoiceFrame.SAMPLES)
        val packet = ByteArray(VoiceFrame.SIZE)
        var count = 0
        while (currentCoroutineContext().isActive) {
            val flags = VoiceFrame.read(input, packet, samples)
            val s = data.value
            player.setVolume(if (s.silent) 0f else s.volume)
            check(player.write(samples, 0, samples.size) == samples.size)
            if (++count % 4 == 0) data.update {
                it.copy(remote = level(samples), peerMuted = flags and 1 != 0, peerSilent = flags and 2 != 0)
            }
        }
    }
}

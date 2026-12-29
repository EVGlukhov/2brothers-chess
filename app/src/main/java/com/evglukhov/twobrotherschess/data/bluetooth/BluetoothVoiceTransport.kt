package com.evglukhov.twobrotherschess.data.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import java.io.DataInputStream
import java.io.IOException
import java.io.OutputStream
import java.util.UUID
import com.evglukhov.twobrotherschess.data.voice.VoiceChannel
import com.evglukhov.twobrotherschess.data.voice.VoiceTransport
import kotlinx.coroutines.*

/** Separate secure RFCOMM service, scoped to this game and the connected device. */
internal class BluetoothVoiceTransport(context: Context, private val match: PeerGame) : VoiceTransport {
    private val app = context.applicationContext
    override val peerEnabled = match.peerVoice

    override fun announce(enabled: Boolean) {
        match.localVoice.value = enabled
    }

    override suspend fun connect(stream: suspend (VoiceChannel) -> Unit) {
        match.voiceLink(app, stream)
    }
}

internal fun voiceService(game: UUID): UUID = UUID.nameUUIDFromBytes("tbc-voice-v1/$game".toByteArray())

private class BluetoothVoiceChannel(
    private val socket: BluetoothSocket,
    private val input: DataInputStream,
    private val output: OutputStream,
) : VoiceChannel {
    override suspend fun send(packet: ByteArray) = output.write(packet)
    override suspend fun receive(packet: ByteArray) = input.readFully(packet)
    override fun close() = socket.close()
}

@SuppressLint("MissingPermission")
private suspend fun PeerGame.voiceLink(
    context: Context,
    stream: suspend (VoiceChannel) -> Unit,
) = withContext(Dispatchers.IO) {
    val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: error("No adapter")
    val device = adapter.getRemoteDevice(requireNotNull(remoteAddress))
    val uuid = voiceService(service)
    suspend fun exchange(socket: BluetoothSocket) = socket.guarded(null) {
        val input = DataInputStream(socket.inputStream)
        val output = socket.outputStream
        val hello = byteArrayOf(84, 66, 67, 1)
        output.write(hello)
        output.flush()
        val response = ByteArray(hello.size)
        socket.guarded(5000) {
            input.readFully(response)
            if (!hello.contentEquals(response)) throw IOException("Voice version mismatch")
        }
        stream(BluetoothVoiceChannel(socket, input, output))
    }
    if (host) {
        val socket = adapter.listenUsingRfcommWithServiceRecord("Two Brothers Voice", uuid).use { server ->
            server.guarded(null) {
                var candidate = server.accept()
                while (candidate.remoteDevice != device) {
                    candidate.close()
                    candidate = server.accept()
                }
                candidate
            }
        }
        socket.use { exchange(it) }
    } else {
        device.createRfcommSocketToServiceRecord(uuid).use { socket ->
            socket.guarded(6000) { socket.connect() }
            exchange(socket)
        }
    }
}

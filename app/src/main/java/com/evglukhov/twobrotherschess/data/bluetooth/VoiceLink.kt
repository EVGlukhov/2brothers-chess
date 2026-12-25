package com.evglukhov.twobrotherschess.data.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import java.io.DataInputStream
import java.io.IOException
import java.io.OutputStream
import kotlinx.coroutines.*

/** Separate secure RFCOMM service, scoped to this game and the connected device. */
@SuppressLint("MissingPermission")
internal suspend fun PeerGame.voiceLink(
    context: Context,
    stream: suspend (DataInputStream, OutputStream) -> Unit,
) = withContext(Dispatchers.IO) {
    val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: error("No adapter")
    val device = adapter.getRemoteDevice(requireNotNull(remoteAddress))
    val uuid = VoiceFrame.service(service)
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
        stream(input, output)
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

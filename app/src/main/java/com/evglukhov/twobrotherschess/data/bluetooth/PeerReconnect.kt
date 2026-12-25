package com.evglukhov.twobrotherschess.data.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import java.io.Closeable
import java.io.IOException
import kotlinx.coroutines.*

private fun Closeable.release() {
    try { close() } catch (_: IOException) { }
}

// Closing RFCOMM is what unblocks Android's blocking connect, accept and read calls.
internal suspend fun <T> Closeable.guarded(timeout: Long?, block: suspend () -> T): T = coroutineScope {
    val completed = java.util.concurrent.atomic.AtomicBoolean()
    val guard = launch(start = CoroutineStart.UNDISPATCHED) {
        try {
            if (timeout == null) awaitCancellation() else delay(timeout)
        } finally {
            if (timeout == null || !completed.get()) release()
        }
    }
    try { block().also { completed.set(true) } } finally { guard.cancelAndJoin() }
}

@SuppressLint("MissingPermission")
internal suspend fun PeerGame.playConnected(context: Context, initial: BluetoothSocket) {
    val remote = initial.remoteDevice
    remoteAddress = remote.address
    val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
    suspend fun play(socket: BluetoothSocket) = socket.guarded(null) {
        run(socket.inputStream, socket.outputStream) { socket.release() }
    }
    play(initial)
    if (adapter == null) return
    while (board.value?.disconnected == true) {
        reconnecting(true)
        try {
            val connected = withTimeoutOrNull(30000) {
                var socket: BluetoothSocket? = null
                try {
                    while (socket == null) {
                        ensureActive()
                        try {
                            if (host) {
                                adapter.listenUsingRfcommWithServiceRecord("Two Brothers Chess", service).use { server ->
                                    server.guarded(null) {
                                        val candidate = server.accept(6000)
                                        if (candidate.remoteDevice == remote) socket = candidate else candidate.release()
                                    }
                                }
                            } else {
                                delay(800)
                                val candidate = remote.createRfcommSocketToServiceRecord(service)
                                try {
                                    candidate.guarded(6000) { candidate.connect() }
                                    socket = candidate
                                } finally {
                                    if (socket == null) candidate.release()
                                }
                            }
                        } catch (_: IOException) {
                            delay(500)
                        }
                    }
                    socket
                } finally {
                    if (!isActive) socket?.release()
                }
            } ?: return
            try {
                play(connected)
            } catch (_: IOException) {
                return
            }
        } catch (_: SecurityException) {
            return
        } finally {
            reconnecting(false)
        }
    }
}

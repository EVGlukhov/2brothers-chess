package com.evglukhov.twobrotherschess.data.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import java.io.IOException

enum class BluetoothGameClientStartResult {
    STARTED,
    BLUETOOTH_UNAVAILABLE,
    BLUETOOTH_DISABLED,
    PERMISSION_DENIED,
    ALREADY_ACTIVE,
    INVALID_ADDRESS
}

class BluetoothGameClient(context: Context) {
    private val applicationContext = context.applicationContext
    private val bluetoothAdapter =
        applicationContext.getSystemService(BluetoothManager::class.java)?.adapter
    private val mainHandler = Handler(Looper.getMainLooper())
    private val lock = Any()

    private var activeSocket: BluetoothSocket? = null
    private var connectThread: Thread? = null
    private var generation = 0

    private fun hasRequiredPermissions(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true

        return listOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT
        ).all { permission ->
            ContextCompat.checkSelfPermission(
                applicationContext,
                permission
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(
        address: String,
        gameId: java.util.UUID,
        guestPreference: Side,
        onConnected: (BluetoothSocket) -> Unit,
        onError: (Exception) -> Unit
    ): BluetoothGameClientStartResult {
        val adapter = bluetoothAdapter
            ?: return BluetoothGameClientStartResult.BLUETOOTH_UNAVAILABLE

        if (!hasRequiredPermissions()) {
            return BluetoothGameClientStartResult.PERMISSION_DENIED
        }

        if (!adapter.isEnabled) {
            return BluetoothGameClientStartResult.BLUETOOTH_DISABLED
        }

        val device = try {
            adapter.getRemoteDevice(address)
        } catch (_: IllegalArgumentException) {
            return BluetoothGameClientStartResult.INVALID_ADDRESS
        }

        val worker = synchronized(lock) {
            if (connectThread != null || activeSocket != null) {
                return BluetoothGameClientStartResult.ALREADY_ACTIVE
            }

            val currentGeneration = ++generation
            Thread(
                {
                    connectInBackground(adapter, device, currentGeneration, gameId, guestPreference, onConnected, onError)
                },
                "BluetoothGameClient"
            ).also { connectThread = it }
        }

        worker.start()
        return BluetoothGameClientStartResult.STARTED
    }

    @SuppressLint("MissingPermission")
    private fun connectInBackground(
        adapter: BluetoothAdapter,
        device: BluetoothDevice,
        currentGeneration: Int,
        gameId: java.util.UUID,
        guestPreference: Side,
        onConnected: (BluetoothSocket) -> Unit,
        onError: (Exception) -> Unit
    ) {
        var pendingSocket: BluetoothSocket? = null

        try {
            adapter.cancelDiscovery()

            val socket = device.createRfcommSocketToServiceRecord(
                gameId
            )
            pendingSocket = socket

            val canContinue = synchronized(lock) {
                if (
                    currentGeneration != generation ||
                    connectThread !== Thread.currentThread()
                ) {
                    false
                } else {
                    activeSocket = socket
                    true
                }
            }

            if (!canContinue) {
                closeBluetoothSocket(socket)
                return
            }

            socket.connect()
            if (BluetoothGameService.hostSideFor(gameId) == Side.Random) {
                socket.outputStream.write(guestPreference.code)
                socket.outputStream.flush()
            }

            val shouldDeliver = synchronized(lock) {
                if (currentGeneration != generation) {
                    false
                } else {
                    connectThread = null
                    true
                }
            }

            if (!shouldDeliver) {
                closeBluetoothSocket(socket)
                return
            }

            mainHandler.post {
                val stillCurrent = synchronized(lock) {
                    currentGeneration == generation && activeSocket === socket
                }
                if (stillCurrent) {
                    onConnected(socket)
                } else {
                    closeBluetoothSocket(socket)
                }
            }
        } catch (error: IOException) {
            reportError(currentGeneration, pendingSocket, error, onError)
        } catch (error: SecurityException) {
            reportError(currentGeneration, pendingSocket, error, onError)
        }
    }

    private fun reportError(
        currentGeneration: Int,
        socket: BluetoothSocket?,
        error: Exception,
        onError: (Exception) -> Unit
    ) {
        val shouldReport = synchronized(lock) {
            if (currentGeneration != generation) {
                false
            } else {
                if (activeSocket === socket) activeSocket = null
                connectThread = null
                true
            }
        }

        if (shouldReport) {
            closeBluetoothSocket(socket)
            mainHandler.post {
                val stillCurrent = synchronized(lock) {
                    currentGeneration == generation
                }
                if (stillCurrent) onError(error)
            }
        }
    }

    fun awaitInvitationDecision(
        onDecision: (InvitationDecision) -> Unit,
        onError: (Exception) -> Unit
    ) {
        val socketAndGeneration = synchronized(lock) {
            activeSocket?.let { it to generation }
        }

        if (socketAndGeneration == null) {
            mainHandler.post {
                onError(IllegalStateException("No active Bluetooth connection"))
            }
            return
        }

        val (socket, currentGeneration) = socketAndGeneration

        Thread({
            try {
                val decision = readInvitationDecision(socket)
                val stillCurrent = synchronized(lock) {
                    currentGeneration == generation && activeSocket === socket
                }

                if (stillCurrent) {
                    mainHandler.post {
                        val isCurrent = synchronized(lock) {
                            currentGeneration == generation && activeSocket === socket
                        }
                        if (isCurrent) onDecision(decision)
                    }
                }
            } catch (error: IOException) {
                val shouldReport = synchronized(lock) {
                    if (currentGeneration != generation || activeSocket !== socket) {
                        false
                    } else {
                        activeSocket = null
                        true
                    }
                }

                if (shouldReport) {
                    closeBluetoothSocket(socket)
                    mainHandler.post {
                        val isCurrent = synchronized(lock) {
                            currentGeneration == generation
                        }
                        if (isCurrent) onError(error)
                    }
                }
            }
        }, "BluetoothGameDecisionReader").start()
    }

    fun stop() {
        val socket = synchronized(lock) {
            generation++
            connectThread = null
            activeSocket.also { activeSocket = null }
        }

        closeBluetoothSocket(socket)
    }

    private fun readInvitationDecision(socket: BluetoothSocket): InvitationDecision {
        val response = buildString {
            while (true) {
                val value = socket.inputStream.read()
                if (value == -1) throw IOException("Connection closed before host response")
                if (value == '\n'.code) break
                if (length >= 16) throw IOException("Invalid invitation response")
                append(value.toChar())
            }
        } + "\n"

        return InvitationDecision.entries.firstOrNull { it.message == response }
            ?: throw IOException("Unexpected invitation response")
    }

    private fun closeBluetoothSocket(socket: BluetoothSocket?) {
        try {
            socket?.close()
        } catch (error: IOException) {
            Log.e(TAG, "Failed to close Bluetooth connection", error)
        }
    }

    private companion object {
        const val TAG = "BluetoothGameClient"
    }
}
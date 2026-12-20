package com.evglukhov.twobrotherschess.data.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.evglukhov.twobrotherschess.R
import java.io.IOException

enum class BluetoothGameServerStartResult {
    STARTED,
    BLUETOOTH_UNAVAILABLE,
    BLUETOOTH_DISABLED,
    PERMISSION_DENIED,
    ALREADY_RUNNING
}

class BluetoothGameServer(context: Context) {
    private val applicationContext = context.applicationContext
    private val bluetoothAdapter =
        applicationContext.getSystemService(BluetoothManager::class.java)?.adapter
    private val mainHandler = Handler(Looper.getMainLooper())
    private val lock = Any()

    private var serverSocket: BluetoothServerSocket? = null
    private var activeConnection: BluetoothSocket? = null
    private var acceptThread: Thread? = null
    private var generation = 0

    private fun hasConnectPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true

        return ContextCompat.checkSelfPermission(
            applicationContext,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun start(
        onConnected: (BluetoothSocket) -> Unit,
        onError: (Exception) -> Unit
    ): BluetoothGameServerStartResult {
        val adapter =
            bluetoothAdapter ?: return BluetoothGameServerStartResult.BLUETOOTH_UNAVAILABLE

        if (!hasConnectPermission()) {
            return BluetoothGameServerStartResult.PERMISSION_DENIED
        }

        if (!adapter.isEnabled) {
            return BluetoothGameServerStartResult.BLUETOOTH_DISABLED
        }

        val worker = synchronized(lock) {
            if (acceptThread != null) {
                return BluetoothGameServerStartResult.ALREADY_RUNNING
            }

            val currentGeneration = ++generation
            Thread(
                {
                    acceptConnection(adapter, currentGeneration, onConnected, onError)
                },
                "BluetoothGameServer"
            ).also { acceptThread = it }
        }

        worker.start()
        return BluetoothGameServerStartResult.STARTED
    }

    @SuppressLint("MissingPermission")
    private fun acceptConnection(
        adapter: BluetoothAdapter,
        currentGeneration: Int,
        onConnected: (BluetoothSocket) -> Unit,
        onError: (Exception) -> Unit
    ) {
        var listeningSocket: BluetoothServerSocket? = null

        try {
            val socket = adapter.listenUsingRfcommWithServiceRecord(
                applicationContext.getString(R.string.app_name),
                BluetoothGameService.serviceUuid
            )
            listeningSocket = socket

            val canContinue = synchronized(lock) {
                if (currentGeneration != generation) {
                    false
                } else {
                    serverSocket = socket
                    true
                }
            }

            if (!canContinue) return

            val connectedSocket = socket.accept()
            val shouldDeliver = synchronized(lock) {
                if (currentGeneration != generation) {
                    false
                } else {
                    activeConnection = connectedSocket
                    serverSocket = null
                    acceptThread = null
                    true
                }
            }

            if (!shouldDeliver) {
                closeBluetoothSocket((connectedSocket))
                return
            }

            mainHandler.post {
                val stillCurrent = synchronized(lock) {
                    currentGeneration == generation
                }
                if (stillCurrent) {
                    onConnected(connectedSocket)
                } else {
                    closeBluetoothSocket(connectedSocket)
                }
            }
        } catch (error: IOException) {
            reportError(currentGeneration, error, onError)
        } catch (error: SecurityException) {
            reportError(currentGeneration, error, onError)
        } finally {
            synchronized(lock) {
                if (serverSocket == listeningSocket) {
                    serverSocket = null
                }
            }
            closeServerSocket(listeningSocket)
        }
    }

    private fun reportError(
        currentGeneration: Int,
        error: Exception,
        onError: (Exception) -> Unit
    ) {
        val shouldReport = synchronized(lock) {
            if (currentGeneration != generation) {
                false
            } else {
                serverSocket = null
                acceptThread = null
                true
            }
        }

        if (shouldReport) {
            Log.e(TAG, "RFCOMM server failed", error)
            mainHandler.post {
                val stillCurrent = synchronized(lock) {
                    currentGeneration == generation
                }
                if (stillCurrent) onError(error)
            }
        }
    }

    fun sendInvitationDecision(
        accepted: Boolean,
        onSent: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        val socket = synchronized(lock) { activeConnection }

        if (socket == null) {
            mainHandler.post {
                onError(IllegalStateException("No active bluetooth connection"))
            }
            return
        }

        Thread({
            try {
                val message = if (accepted) {
                    BluetoothGameService.INVITATION_ACCEPTED
                } else {
                    BluetoothGameService.INVITATION_DECLINED
                }

                socket.outputStream.write(message.toByteArray(Charsets.UTF_8))
                socket.outputStream.flush()
                mainHandler.post { onSent() }
            } catch (error: IOException) {
                mainHandler.post { onError(error) }
            }
        }, "BluetoothGameDecisionWriter").start()
    }

    fun stop() {
        val sockets = synchronized(lock) {
            generation++
            acceptThread = null
            val activeSockets = serverSocket to activeConnection
            serverSocket = null
            activeConnection = null
            activeSockets
        }
        closeServerSocket(sockets.first)
        closeBluetoothSocket(sockets.second)
    }

    private fun closeServerSocket(socket: BluetoothServerSocket?) {
        try {
            socket?.close()
        } catch (error: IOException) {
            Log.e(TAG, "Failed to close Bluetooth server socket", error)
        }
    }

    private fun closeBluetoothSocket(socket: BluetoothSocket?) {
        try {
            socket?.close()
        } catch (error: IOException) {
            Log.e(TAG, "Failed to close Bluetooth connection", error)
        }
    }

    private companion object {
        const val TAG = "BluetoothGameServer"
    }
}
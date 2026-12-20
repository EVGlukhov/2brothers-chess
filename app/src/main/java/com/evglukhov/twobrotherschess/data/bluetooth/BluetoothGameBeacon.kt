package com.evglukhov.twobrotherschess.data.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.util.Log
import androidx.core.content.ContextCompat

enum class BluetoothGameBeaconStartResult {
    STARTED,
    BLUETOOTH_UNAVAILABLE,
    BLUETOOTH_DISABLED,
    PERMISSION_DENIED,
    ALREADY_ADVERTISING,
    ADVERTISING_UNAVAILABLE,
    START_FAILED
}

class BluetoothGameBeacon(context: Context) {
    private val applicationContext = context.applicationContext
    private val bluetoothAdapter =
        applicationContext.getSystemService(BluetoothManager::class.java)?.adapter
    private val mainHandler = Handler(Looper.getMainLooper())
    private val lock = Any()

    private var advertiseCallback: AdvertiseCallback? = null
    private var advertiser: BluetoothLeAdvertiser? = null
    private var generation = 0

    private fun hasRequiredPermissions(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true

        return listOf(
            Manifest.permission.BLUETOOTH_ADVERTISE,
            Manifest.permission.BLUETOOTH_CONNECT
        ).all { permission ->
            ContextCompat.checkSelfPermission(
                applicationContext,
                permission
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun start(onError: (Int) -> Unit): BluetoothGameBeaconStartResult {
        val adapter = bluetoothAdapter
            ?: return BluetoothGameBeaconStartResult.BLUETOOTH_UNAVAILABLE

        if (!hasRequiredPermissions()) {
            return BluetoothGameBeaconStartResult.PERMISSION_DENIED
        }

        if (!adapter.isEnabled) {
            return BluetoothGameBeaconStartResult.BLUETOOTH_DISABLED
        }

        val activeAdvertiser = adapter.bluetoothLeAdvertiser
            ?: return BluetoothGameBeaconStartResult.ADVERTISING_UNAVAILABLE

        val currentGeneration = synchronized(lock) {
            if (advertiseCallback != null) {
                return BluetoothGameBeaconStartResult.ALREADY_ADVERTISING
            }
            ++generation
        }

        val callback = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
                val isCurrent = synchronized(lock) {
                    generation == currentGeneration && advertiseCallback === this
                }

                if (!isCurrent) {
                    stopAdvertiser(activeAdvertiser, this)
                }
            }

            override fun onStartFailure(errorCode: Int) {
                val shouldReport = synchronized(lock) {
                    if (generation != currentGeneration || advertiseCallback !== this) {
                        false
                    } else {
                        advertiseCallback = null
                        advertiser = null
                        true
                    }
                }

                if (shouldReport) {
                    Log.e(TAG, "BLE game beacon failed to start: errorCode=$errorCode")
                    mainHandler.post {
                        val isCurrent = synchronized(lock) {
                            generation == currentGeneration
                        }
                        if (isCurrent) onError(errorCode)
                    }
                }
            }
        }

        synchronized(lock) {
            advertiseCallback = callback
            advertiser = activeAdvertiser
        }

        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setConnectable(false)
            .setTimeout(0)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM)
            .build()
        val data = AdvertiseData.Builder()
            .addServiceUuid(ParcelUuid(BluetoothGameService.serviceUuid))
            .build()

        try {
            activeAdvertiser.startAdvertising(settings, data, callback)
        } catch (error: SecurityException) {
            clearCallback(callback)
            Log.e(TAG, "Permission denied while starting BLE game beacon", error)
            return BluetoothGameBeaconStartResult.PERMISSION_DENIED
        } catch (error: IllegalArgumentException) {
            clearCallback(callback)
            Log.e(TAG, "Invalid BLE game beacon configuration", error)
            return BluetoothGameBeaconStartResult.START_FAILED
        }

        return BluetoothGameBeaconStartResult.STARTED
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        val (activeAdvertiser, activeCallback) = synchronized(lock) {
            generation++
            val activeCallback = advertiseCallback
            val activeAdvertiser = advertiser
            advertiseCallback = null
            advertiser = null
            activeAdvertiser to activeCallback
        }

        if (activeAdvertiser != null && activeCallback != null) {
            stopAdvertiser(activeAdvertiser, activeCallback)
        }
    }

    private fun clearCallback(callback: AdvertiseCallback) {
        synchronized(lock) {
            if (advertiseCallback === callback) {
                generation++
                advertiseCallback = null
                advertiser = null
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopAdvertiser(
        activeAdvertiser: BluetoothLeAdvertiser,
        callback: AdvertiseCallback
    ) {
        try {
            activeAdvertiser.stopAdvertising(callback)
        } catch (error: SecurityException) {
            Log.e(TAG, "Permission denied while stopping BLE game beacon", error)
        }
    }

    private companion object {
        const val TAG = "BluetoothGameBeacon"
    }
}

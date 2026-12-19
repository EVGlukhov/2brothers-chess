package com.evglukhov.twobrotherschess.data.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

enum class BluetoothScanStartResult {
    STARTED,
    BLUETOOTH_UNAVAILABLE,
    BLUETOOTH_DISABLED,
    PERMISSION_DENIED,
    ALREADY_SCANNING,
    START_FAILED
}

data class NearbyBluetoothDevice(
    val name: String?,
    val address: String
)

class BluetoothDeviceScanner(context: Context) {
    private val applicationContext = context.applicationContext

    private val bluetoothAdapter =
        applicationContext.getSystemService(BluetoothManager::class.java)?.adapter

    private var receiver: BroadcastReceiver? = null
    private val discoveredAddresses = mutableSetOf<String>()

    private fun hasRequiredPermissions(): Boolean {
        val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            listOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

        return requiredPermissions.all { permission ->
            ContextCompat.checkSelfPermission(
                applicationContext,
                permission
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery(
        onDeviceFound: (NearbyBluetoothDevice) -> Unit,
        onDiscoveryFinished: () -> Unit
    ): BluetoothScanStartResult {
        val adapter = bluetoothAdapter ?: return BluetoothScanStartResult.BLUETOOTH_UNAVAILABLE

        if (receiver != null) {
            return BluetoothScanStartResult.ALREADY_SCANNING
        }

        if (!hasRequiredPermissions()) {
            return BluetoothScanStartResult.PERMISSION_DENIED
        }

        if (!adapter.isEnabled) {
            return BluetoothScanStartResult.BLUETOOTH_DISABLED
        }

        discoveredAddresses.clear()

        val discoveryReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val device = intent.bluetoothDeviceExtra()
                        if (device != null && discoveredAddresses.add(device.address)) {
                            onDeviceFound(
                                NearbyBluetoothDevice(
                                    name = device.name,
                                    address = device.address
                                )
                            )
                        }

                    }

                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        stopDiscovery()
                        onDiscoveryFinished()
                    }
                }
            }
        }

        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }

        ContextCompat.registerReceiver(
            applicationContext,
            discoveryReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )

        receiver = discoveryReceiver

        if (!adapter.startDiscovery()) {
            stopDiscovery()
            return BluetoothScanStartResult.START_FAILED
        }

        return BluetoothScanStartResult.STARTED
    }

    @SuppressLint("MissingPermission")
    fun stopDiscovery() {
        val activeReceiver = receiver ?: return
        receiver = null
        applicationContext.unregisterReceiver(activeReceiver)

        if (hasRequiredPermissions()) {
            bluetoothAdapter?.cancelDiscovery()
        }
    }

    @Suppress("DEPRECATION")
    private fun Intent.bluetoothDeviceExtra(): BluetoothDevice? =
        getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
}


package com.evglukhov.twobrotherschess.data.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.util.Log
import androidx.core.content.ContextCompat

enum class BluetoothScanStartResult {
    STARTED,
    BLUETOOTH_UNAVAILABLE,
    BLUETOOTH_DISABLED,
    PERMISSION_DENIED,
    LOCATION_SERVICES_DISABLED,
    ALREADY_SCANNING,
    START_FAILED
}

data class NearbyBluetoothDevice(
    val name: String?,
    val address: String,
    val hostSide: Side? = null,
    val gameId: java.util.UUID = BluetoothGameService.uuidFor(hostSide),
    val invitationDeadline: Long? = null
) {
    val guestCanChoose get() = hostSide == Side.Random
    val assignedSide get() = hostSide?.takeUnless { it == Side.Random }
        ?.let { InvitationDecision.forHost(it).guestSide }
}

internal fun gameFilters() = BluetoothGameService.scanUuids.map { uuid ->
    val mask = ParcelUuid(java.util.UUID(-65536L, 0L))
    ScanFilter.Builder().setServiceUuid(ParcelUuid(uuid), mask).build()
}

class BluetoothDeviceScanner(context: Context) {
    private val applicationContext = context.applicationContext
    private val bluetoothAdapter =
        applicationContext.getSystemService(BluetoothManager::class.java)?.adapter
    private val mainHandler = Handler(Looper.getMainLooper())

    private var bluetoothLeScanner: BluetoothLeScanner? = null
    private var scanCallback: ScanCallback? = null
    private var completionTimeout: Runnable? = null
    private var discoveryFinishedCallback: (() -> Unit)? = null
    private var scanErrorCallback: ((Int) -> Unit)? = null
    private val foundAddresses = mutableSetOf<String>()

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

    @Suppress("DEPRECATION")
    private fun areLocationServicesEnabled(): Boolean {
        val locationManager =
            applicationContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                ?: return false

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            locationManager.isLocationEnabled
        } else {
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery(
        onDeviceFound: (NearbyBluetoothDevice) -> Unit,
        onDiscoveryFinished: () -> Unit,
        onScanError: (Int) -> Unit
    ): BluetoothScanStartResult {
        val adapter = bluetoothAdapter
            ?: return BluetoothScanStartResult.BLUETOOTH_UNAVAILABLE

        if (scanCallback != null) {
            return BluetoothScanStartResult.ALREADY_SCANNING
        }

        if (!hasRequiredPermissions()) {
            return BluetoothScanStartResult.PERMISSION_DENIED
        }

        if (!adapter.isEnabled) {
            return BluetoothScanStartResult.BLUETOOTH_DISABLED
        }

        if (
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S &&
            !areLocationServicesEnabled()
        ) {
            return BluetoothScanStartResult.LOCATION_SERVICES_DISABLED
        }

        val scanner = adapter.bluetoothLeScanner
            ?: return BluetoothScanStartResult.BLUETOOTH_UNAVAILABLE

        foundAddresses.clear()
        discoveryFinishedCallback = onDiscoveryFinished
        scanErrorCallback = onScanError

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                mainHandler.post {
                    if (scanCallback !== this) return@post

                    val service = result.scanRecord?.serviceUuids
                        ?.firstOrNull { it.uuid in BluetoothGameService.scanUuids || BluetoothGameService.isGame(it.uuid) } ?: return@post
                    val device = result.device
                    if (foundAddresses.add(device.address)) {
                        onDeviceFound(
                            NearbyBluetoothDevice(
                                name = device.name,
                                address = device.address,
                                hostSide = BluetoothGameService.hostSideFor(service.uuid),
                                gameId = service.uuid
                            )
                        )
                    }
                }
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { result ->
                    onScanResult(ScanSettings.CALLBACK_TYPE_ALL_MATCHES, result)
                }
            }

            override fun onScanFailed(errorCode: Int) {
                mainHandler.post {
                    if (scanCallback !== this) return@post

                    Log.e(TAG, "BLE scan failed: errorCode=$errorCode")
                    val errorCallback = scanErrorCallback
                    stopDiscovery()
                    errorCallback?.invoke(errorCode)
                }
            }
        }

        bluetoothLeScanner = scanner
        scanCallback = callback
        val timeout = Runnable { finishDiscovery() }
        completionTimeout = timeout
        mainHandler.postDelayed(timeout, SCAN_DURATION_MS)

        val filters = gameFilters()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        try {
            scanner.startScan(filters, settings, callback)
        } catch (error: SecurityException) {
            clearScanState()
            Log.e(TAG, "Permission denied while starting BLE scan", error)
            return BluetoothScanStartResult.PERMISSION_DENIED
        } catch (error: IllegalArgumentException) {
            clearScanState()
            Log.e(TAG, "Invalid BLE scan configuration", error)
            return BluetoothScanStartResult.START_FAILED
        }

        return BluetoothScanStartResult.STARTED
    }

    private fun finishDiscovery() {
        val callback = discoveryFinishedCallback ?: return
        stopDiscovery()
        callback()
    }

    @SuppressLint("MissingPermission")
    fun stopDiscovery() {
        val scanner = bluetoothLeScanner
        val callback = scanCallback
        clearScanState()

        if (scanner != null && callback != null) {
            try {
                scanner.stopScan(callback)
            } catch (error: SecurityException) {
                Log.e(TAG, "Permission denied while stopping BLE scan", error)
            }
        }
    }

    private fun clearScanState() {
        completionTimeout?.let(mainHandler::removeCallbacks)
        completionTimeout = null
        bluetoothLeScanner = null
        scanCallback = null
        discoveryFinishedCallback = null
        scanErrorCallback = null
        foundAddresses.clear()
    }

    private companion object {
        const val TAG = "BluetoothDeviceScanner"
        const val SCAN_DURATION_MS = 15_000L
    }
}

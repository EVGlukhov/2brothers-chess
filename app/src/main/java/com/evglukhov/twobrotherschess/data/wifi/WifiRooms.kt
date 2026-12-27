package com.evglukhov.twobrotherschess.data.wifi

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.net.wifi.p2p.WifiP2pManager
import android.net.wifi.p2p.nsd.WifiP2pDnsSdServiceInfo
import android.net.wifi.p2p.nsd.WifiP2pDnsSdServiceRequest
import android.os.Build
import android.os.Looper
import androidx.core.location.LocationManagerCompat
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameService
import java.util.UUID

internal const val ROOM_TYPE = "_tbcgame._tcp"

internal fun parseRoom(instance: String, type: String): UUID? {
    val service = type.lowercase().removeSuffix(".").removeSuffix(".local")
    if (service != ROOM_TYPE || instance.length != 36) return null
    val id = runCatching { UUID.fromString(instance) }.getOrNull() ?: return null
    return id.takeIf { it.toString().equals(instance, true) && BluetoothGameService.timeFor(it) != null }
}

internal val wifiPermissions: Array<String>
    get() = if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
    else arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)

/** Each lobby owns its channel. Never use a Wi-Fi address as a Bluetooth address. */
@SuppressLint("MissingPermission")
internal class WifiRooms(context: Context) {
    private val app = context.applicationContext
    private val manager = app.getSystemService(WifiP2pManager::class.java)
    private var channel: WifiP2pManager.Channel? = null
    private var service: WifiP2pDnsSdServiceInfo? = null
    private var request: WifiP2pDnsSdServiceRequest? = null

    fun start(room: UUID?, status: (Int) -> Unit, found: (UUID) -> Unit = {}) {
        stop()
        val p2p = manager ?: return status(R.string.wifi_unsupported)
        if (!app.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT)) {
            return status(R.string.wifi_unsupported)
        }
        if (app.checkSelfPermission(wifiPermissions.last()) != PackageManager.PERMISSION_GRANTED) {
            return status(R.string.wifi_permission)
        }
        if (app.getSystemService(WifiManager::class.java)?.isWifiEnabled != true) {
            return status(R.string.wifi_disabled)
        }
        if (room == null && !LocationManagerCompat.isLocationEnabled(app.getSystemService(LocationManager::class.java))) {
            return status(R.string.wifi_location)
        }
        status(R.string.wifi_starting)
        try {
            lateinit var active: WifiP2pManager.Channel
            fun fail(reason: Int) {
                if (channel !== active) return
                stop()
                status(reason)
            }
            active = p2p.initialize(app, Looper.getMainLooper()) { fail(R.string.wifi_failed) }
                ?: return status(R.string.wifi_failed)
            channel = active
            fun listener(success: () -> Unit) = object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    if (channel === active) success()
                }
                override fun onFailure(reason: Int) {
                    fail(if (reason == WifiP2pManager.P2P_UNSUPPORTED) R.string.wifi_unsupported else R.string.wifi_failed)
                }
            }
            if (room != null) {
                val info = WifiP2pDnsSdServiceInfo.newInstance(room.toString(), ROOM_TYPE, emptyMap())
                service = info
                p2p.addLocalService(active, info, listener { status(R.string.wifi_published) })
            } else {
                p2p.setDnsSdResponseListeners(active, { instance, type, _ ->
                    if (channel === active) parseRoom(instance, type)?.let(found)
                }, null)
                val query = WifiP2pDnsSdServiceRequest.newInstance(ROOM_TYPE)
                request = query
                p2p.addServiceRequest(active, query, listener {
                    try {
                        p2p.discoverServices(active, listener { status(R.string.wifi_searching) })
                    } catch (_: RuntimeException) {
                        fail(R.string.wifi_failed)
                    }
                })
            }
        } catch (_: RuntimeException) {
            stop()
            status(R.string.wifi_failed)
        }
    }

    fun stop() {
        val active = channel ?: return
        channel = null
        service?.let { runCatching { manager?.removeLocalService(active, it, null) } }
        request?.let { runCatching { manager?.removeServiceRequest(active, it, null) } }
        service = null
        request = null
        if (Build.VERSION.SDK_INT >= 27) runCatching { active.close() }
    }
}

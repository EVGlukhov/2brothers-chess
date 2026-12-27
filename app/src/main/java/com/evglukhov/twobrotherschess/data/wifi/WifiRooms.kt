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
private const val ROOM_ID_LENGTH = 36

internal fun parseRoom(instance: String, type: String): UUID? {
    val service = type.lowercase().removeSuffix(".").removeSuffix(".local")
    val id = if (service == ROOM_TYPE && instance.length == ROOM_ID_LENGTH) {
        runCatching { UUID.fromString(instance) }.getOrNull()
    } else null
    return id?.takeIf { it.toString().equals(instance, true) && BluetoothGameService.timeFor(it) != null }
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

    private fun preflightError(room: UUID?): Int? = when {
        manager == null || !app.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT) ->
            R.string.wifi_unsupported
        app.checkSelfPermission(wifiPermissions.last()) != PackageManager.PERMISSION_GRANTED ->
            R.string.wifi_permission
        app.getSystemService(WifiManager::class.java)?.isWifiEnabled != true -> R.string.wifi_disabled
        room == null && !LocationManagerCompat.isLocationEnabled(
            app.getSystemService(LocationManager::class.java)
        ) -> R.string.wifi_location
        else -> null
    }

    fun start(room: UUID?, status: (Int) -> Unit, found: (UUID) -> Unit = {}) {
        stop()
        val p2p = manager
        val problem = preflightError(room)
        if (p2p == null || problem != null) {
            status(problem ?: R.string.wifi_unsupported)
            return
        }
        status(R.string.wifi_starting)
        try {
            launch(p2p, room, status, found)
        } catch (_: RuntimeException) {
            stop()
            status(R.string.wifi_failed)
        }
    }

    private fun launch(
        p2p: WifiP2pManager,
        room: UUID?,
        status: (Int) -> Unit,
        found: (UUID) -> Unit,
    ) {
        lateinit var active: WifiP2pManager.Channel
        fun fail(reason: Int) {
            if (channel !== active) return
            stop()
            status(reason)
        }
        active = p2p.initialize(app, Looper.getMainLooper()) { fail(R.string.wifi_failed) }
            ?: run {
                status(R.string.wifi_failed)
                return
            }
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
    }

    fun stop() {
        val active = channel ?: return
        channel = null
        service?.let { quietly { manager?.removeLocalService(active, it, null) } }
        request?.let { quietly { manager?.removeServiceRequest(active, it, null) } }
        service = null
        request = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) quietly { active.close() }
    }

    /** Best-effort cleanup: failures here must never break the caller. */
    private inline fun quietly(block: () -> Unit) {
        runCatching(block).fold(onSuccess = {}, onFailure = {})
    }
}

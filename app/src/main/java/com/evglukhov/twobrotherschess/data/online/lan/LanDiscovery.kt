package com.evglukhov.twobrotherschess.data.online.lan

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.evglukhov.twobrotherschess.protocol.Limits
import com.evglukhov.twobrotherschess.protocol.PROTOCOL_VERSION
import com.evglukhov.twobrotherschess.protocol.RoomInfo
import com.evglukhov.twobrotherschess.protocol.TimeControl
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import java.net.Inet4Address
import java.util.UUID

private const val TYPE = "_tbc-lan._tcp."
private const val MAX_PORT = 65535
private const val MAX_SERVICES = 32

internal data class LanRoom(val id: String, val url: String, val room: RoomInfo)

internal fun Context.wifiAddress(): Inet4Address? {
    val manager = getSystemService(ConnectivityManager::class.java) ?: return null
    val network = manager.activeNetwork
    val wifi = manager.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    return if (wifi == true) manager.getLinkProperties(network)?.linkAddresses
        ?.map { it.address }?.filterIsInstance<Inet4Address>()?.firstOrNull() else null
}

private fun service(room: RoomInfo, portNumber: Int) = NsdServiceInfo().apply {
    serviceName = "TBC-${UUID.randomUUID()}"
    serviceType = TYPE
    port = portNumber
    setAttribute("v", PROTOCOL_VERSION.toString())
    setAttribute("host", room.host)
    setAttribute("room", room.roomId)
    setAttribute("min", (room.control.minutes ?: 0).toString())
    setAttribute("inc", room.control.incrementSeconds.toString())
}

@Suppress("DEPRECATION")
private fun NsdServiceInfo.asRoom(): LanRoom? = runCatching {
    fun field(key: String) = attributes.getValue(key).decodeToString()
    require(field("v") == PROTOCOL_VERSION.toString() && port in 1..MAX_PORT)
    val address = if (android.os.Build.VERSION.SDK_INT >= 34) {
        hostAddresses.filterIsInstance<Inet4Address>().first()
    } else host as Inet4Address
    require(address.isSiteLocalAddress || address.isLinkLocalAddress)
    val control = TimeControl(field("min").toInt().takeUnless { it == 0 }, field("inc").toInt())
    val hostName = field("host").trim()
    val id = field("room")
    require(hostName.length in 1..Limits.MAX_NAME_LENGTH && id.length in 1..Limits.MAX_ID_LENGTH)
    LanRoom(serviceName, "ws://${address.hostAddress}:$port/ws", RoomInfo(id, hostName, "", control, 1))
}.getOrNull()

internal class LanDiscovery(context: Context) {
    private val nsd = requireNotNull(context.getSystemService(NsdManager::class.java))

    fun advertise(room: RoomInfo, port: Int) = callbackFlow {
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) { trySend(Unit) }
            override fun onRegistrationFailed(info: NsdServiceInfo, code: Int) {
                close(IllegalStateException("NSD registration: $code"))
            }
            override fun onServiceUnregistered(info: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(info: NsdServiceInfo, code: Int) = Unit
        }
        nsd.registerService(service(room, port), NsdManager.PROTOCOL_DNS_SD, listener)
        awaitClose {
            runCatching { nsd.unregisterService(listener) }.onFailure {
                android.util.Log.d("LanDiscovery", "NSD closed")
            }
        }
    }

    // Older Android versions permit one outstanding resolve per discovery manager.
    @Suppress("DEPRECATION")
    fun browse() = callbackFlow {
        val pending = ArrayDeque<NsdServiceInfo>()
        val visible = mutableMapOf<String, NsdServiceInfo>()
        val rooms = mutableMapOf<String, LanRoom>()
        var resolving = false
        fun resolveNext() {
            if (resolving) return
            val item = pending.removeFirstOrNull() ?: return
            resolving = true
            val resolver = object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo, code: Int) {
                    resolving = false
                    resolveNext()
                }
                override fun onServiceResolved(info: NsdServiceInfo) {
                    if (visible[item.serviceName] === item) {
                        info.asRoom()?.let { rooms[it.id] = it }
                        trySend(rooms.values.toList())
                    }
                    resolving = false
                    resolveNext()
                }
            }
            runCatching { nsd.resolveService(item, resolver) }.onFailure { close(it) }
        }
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(type: String) { trySend(emptyList<LanRoom>()) }
            override fun onStartDiscoveryFailed(type: String, code: Int) {
                close(IllegalStateException("NSD discovery: $code"))
            }
            override fun onServiceFound(info: NsdServiceInfo) {
                if (visible.size < MAX_SERVICES && visible.putIfAbsent(info.serviceName, info) == null) {
                    pending.addLast(info)
                    resolveNext()
                }
            }
            override fun onServiceLost(info: NsdServiceInfo) {
                visible.remove(info.serviceName)
                pending.removeAll { it.serviceName == info.serviceName }
                rooms.remove(info.serviceName)
                trySend(rooms.values.toList())
            }
            override fun onDiscoveryStopped(type: String) = Unit
            override fun onStopDiscoveryFailed(type: String, code: Int) = Unit
        }
        nsd.discoverServices(TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        awaitClose {
            runCatching { nsd.stopServiceDiscovery(listener) }.onFailure {
                android.util.Log.d("LanDiscovery", "NSD closed")
            }
        }
    }
}

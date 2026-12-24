package com.evglukhov.twobrotherschess.data.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.app.*
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.evglukhov.twobrotherschess.MainActivity
import com.evglukhov.twobrotherschess.R
import org.json.JSONObject
import java.util.UUID

@SuppressLint("MissingPermission")
internal class GameAlerts(private val context: Context) {
    private val prefs = context.getSharedPreferences("nearby_alerts", Context.MODE_PRIVATE)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val adapter get() = context.getSystemService(BluetoothManager::class.java)?.adapter
    val enabled get() = prefs.getBoolean("enabled", true)

    fun initialize(request: (Array<String>) -> Unit) {
        if (!enabled) return
        val missing = permissions.filterNot(::granted)
        if (missing.isEmpty()) {
            start()
        } else if (!prefs.getBoolean("requested", false)) {
            prefs.edit().putBoolean("requested", true).apply()
            request(missing.toTypedArray())
        }
    }

    val permissions = buildList {
        if (Build.VERSION.SDK_INT >= 31) {
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_CONNECT)
        } else add(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }

    fun granted(permission: String) =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    val needsBackgroundLocation get() = Build.VERSION.SDK_INT in 29..30 &&
        !granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)

    fun allowed() = permissions.all(::granted) && !needsBackgroundLocation &&
        notifications.areNotificationsEnabled() &&
        notifications.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    // BluetoothLeScanner fills in the scan results, so only this explicit broadcast is mutable.
    private fun scanIntent(extraFlags: Int = 0): PendingIntent? {
        val flags = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        return PendingIntent.getBroadcast(context, 0,
            Intent(context, GameAlertReceiver::class.java).setAction(SCAN), flags or extraFlags)
    }

    private fun unregister(scanner: BluetoothLeScanner?) {
        val pending = scanIntent(PendingIntent.FLAG_NO_CREATE) ?: return
        try {
            scanner?.stopScan(pending)
        } finally {
            pending.cancel()
        }
    }

    private fun createChannel() {
        notifications.createNotificationChannel(NotificationChannel(
            CHANNEL, context.getString(R.string.nearby_notifications), NotificationManager.IMPORTANCE_HIGH
        ))
    }

    fun start(): Boolean {
        createChannel()
        if (!allowed()) return false
        return try {
            val scanner = adapter?.bluetoothLeScanner ?: return false
            val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_POWER)
                .build()
            // Some devices retain a stale scan token after an app update.
            unregister(scanner)
            val result = scanner.startScan(gameFilters(), settings, checkNotNull(scanIntent()))
            val ok = result == 0 || result == ScanCallback.SCAN_FAILED_ALREADY_STARTED
            if (ok) prefs.edit().putBoolean("enabled", true).apply()
            else Log.w(TAG, "Background scan registration failed: $result")
            ok
        } catch (error: SecurityException) {
            Log.w(TAG, "Permission denied for nearby game scan", error)
            false
        } catch (error: IllegalStateException) {
            Log.w(TAG, "Bluetooth is unavailable for nearby game scan", error)
            false
        }
    }

    fun stop() {
        prefs.edit().clear().putBoolean("enabled", false).apply()
        try {
            unregister(adapter?.bluetoothLeScanner)
        } catch (_: SecurityException) {
            // Access may already have been revoked in system settings.
        } catch (_: IllegalStateException) {
            // Bluetooth was turned off.
        }
        notifications.activeNotifications.filter { it.notification.channelId == CHANNEL }
            .forEach { notifications.cancel(it.tag, it.id) }
    }

    private fun prune(now: Long) {
        val edit = prefs.edit()
        for ((key, value) in prefs.all) {
            if (value !is String) continue
            val seen = if (value.isBlank()) -1L else JSONObject(value).optLong("seen", -1L)
            if (now - seen !in 0..600_000L || seen < 0) edit.remove(key)
        }
        edit.apply()
    }

    fun found(results: List<ScanResult>) {
        if (!enabled || !allowed()) return
        for (result in results) {
            val id = result.scanRecord?.serviceUuids?.firstOrNull {
                BluetoothGameService.isGame(it.uuid)
            }?.uuid ?: continue
            if (prefs.contains(id.toString())) continue
            val seen = result.timestampNanos / 1_000_000L
            if (SystemClock.elapsedRealtime() - seen !in 0L..30_000L) continue
            announce(NearbyBluetoothDevice(result.device.name, result.device.address,
                BluetoothGameService.hostSideFor(id), id), seen)
        }
    }

    internal fun announce(device: NearbyBluetoothDevice, seen: Long = SystemClock.elapsedRealtime()) {
        val id = device.gameId
        if (!enabled || !allowed() || !BluetoothGameService.isGame(id)) return
        val key = id.toString()
        if (prefs.contains(key)) return
        val now = SystemClock.elapsedRealtime()
        prune(now)
        val deadline = seen + BluetoothGameService.lifetimeOnDiscovery(id)
        if (deadline <= now) return
        val name = device.name?.take(48)?.trim().orEmpty()
        val record = JSONObject().put("address", device.address).put("name", name)
            .put("seen", seen).put("deadline", deadline)
        val open = Intent(context, MainActivity::class.java).setAction(JOIN + key)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val dismiss = Intent(context, GameAlertReceiver::class.java).setAction(DECLINE + key)
        val join = PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE)
        val decline = PendingIntent.getBroadcast(context, 0, dismiss, PendingIntent.FLAG_IMMUTABLE)
        val text = if (name.isBlank()) context.getString(R.string.nearby_unknown)
            else context.getString(R.string.nearby_created, name)
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_game_alert)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(text).setContentIntent(join).setAutoCancel(true)
            .setTimeoutAfter(deadline - now)
            .addAction(Notification.Action.Builder(null, context.getString(R.string.nearby_join), join).build())
            .addAction(Notification.Action.Builder(null, context.getString(R.string.nearby_decline), decline).build())
            .build()
        notifications.notify(key, 1, notification)
        prefs.edit().putString(key, record.toString()).apply()
        Log.i(TAG, "Nearby game notification posted")
    }

    fun invitation(key: String): NearbyBluetoothDevice? {
        val id = runCatching { UUID.fromString(key) }.getOrNull() ?: return null
        if (!enabled || !allowed() || !BluetoothGameService.isGame(id)) return null
        val data = prefs.getString(key, null)?.takeIf { it.isNotEmpty() } ?: return null
        val record = JSONObject(data)
        val deadline = record.optLong("deadline")
        if (record.optBoolean("declined") || deadline - SystemClock.elapsedRealtime() !in 1..300_000L) return null
        notifications.cancel(key, 1)
        return NearbyBluetoothDevice(record.getString("name").ifBlank { null },
            record.getString("address"), BluetoothGameService.hostSideFor(id), id, deadline)
    }

    fun decline(key: String) {
        notifications.cancel(key, 1)
        val data = prefs.getString(key, null)?.takeIf { it.isNotBlank() } ?: return
        prefs.edit().putString(key, JSONObject(data).put("declined", true).toString()).apply()
    }

    companion object {
        const val TAG = "GameAlerts"
        const val CHANNEL = "nearby_games"
        const val SCAN = "com.evglukhov.twobrotherschess.SCAN"
        const val JOIN = "com.evglukhov.twobrotherschess.JOIN."
        const val DECLINE = "com.evglukhov.twobrotherschess.DECLINE."
    }
}

class GameAlertReceiver : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        val alerts = GameAlerts(context)
        if (!alerts.enabled) return
        val action = intent.action ?: return
        try {
            when {
                action == GameAlerts.SCAN -> {
                    val error = intent.getIntExtra(BluetoothLeScanner.EXTRA_ERROR_CODE, 0)
                    if (error != 0) {
                        Log.w(GameAlerts.TAG, "Background scan failed: $error")
                        return
                    }
                    alerts.found(intent.getParcelableArrayListExtra<ScanResult>(
                        BluetoothLeScanner.EXTRA_LIST_SCAN_RESULT
                    ) ?: return)
                }
                action.startsWith(GameAlerts.DECLINE) -> alerts.decline(action.removePrefix(GameAlerts.DECLINE))
                action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED ||
                    (action == BluetoothAdapter.ACTION_STATE_CHANGED &&
                        intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1) == BluetoothAdapter.STATE_ON) ->
                    alerts.start()
            }
        } catch (_: SecurityException) {
            Log.w(GameAlerts.TAG, "Unable to deliver scan result: permission revoked")
        }
    }
}

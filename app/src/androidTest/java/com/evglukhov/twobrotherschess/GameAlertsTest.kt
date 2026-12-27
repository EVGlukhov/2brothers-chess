package com.evglukhov.twobrotherschess

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import com.evglukhov.twobrotherschess.data.bluetooth.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class GameAlertsTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun notificationsDefaultToOnAndRememberOptOut() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = context.getSharedPreferences("nearby_alerts", Context.MODE_PRIVATE)
        val previous = prefs.all["enabled"] as? Boolean
        try {
            prefs.edit().remove("enabled").apply()
            assertTrue(GameAlerts(context).enabled)
            GameAlerts(context).stop()
            assertFalse(GameAlerts(context).enabled)
            GameAlerts(context).initialize { fail("Disabled notifications requested permissions") }
        } finally {
            if (previous != false) GameAlerts(context).start()
            if (previous == null) prefs.edit().remove("enabled").apply()
        }
    }

    @Test
    fun declineSuppressesRepeatsAndJoinOpensTheRightGame() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val alerts = GameAlerts(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        alerts.permissions.filterNot(alerts::granted).forEach {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, it)
        }
        if (alerts.needsBackgroundLocation) {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName,
                android.Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
        val adapter = context.getSystemService(android.bluetooth.BluetoothManager::class.java).adapter
        org.junit.Assume.assumeTrue(adapter?.isEnabled == true)
        val prefs = context.getSharedPreferences("nearby_alerts", Context.MODE_PRIVATE)
        val previous = alerts.enabled
        assertTrue("Background scan registration failed", alerts.start())
        val game = NearbyBluetoothDevice("Alex", "00:11:22:33:44:55", Side.White,
            BluetoothGameService.newGame(Side.White, 120))
        val next = game.copy(name = "Sam", gameId = BluetoothGameService.newGame(Side.White, 120))
        fun notification(device: NearbyBluetoothDevice) = manager.activeNotifications
            .firstOrNull { it.tag == device.gameId.toString() }?.notification
        try {
            alerts.announce(game)
            compose.waitUntil(5000) { notification(game) != null }
            val first = checkNotNull(notification(game))
            assertEquals(context.getString(R.string.nearby_created, "Alex"),
                first.extras.getString(Notification.EXTRA_TEXT))
            assertTrue(first.timeoutAfter in 1..121000L)
            first.actions[1].actionIntent.send()
            compose.waitUntil(5000) { notification(game) == null }
            alerts.announce(game)
            assertNull(alerts.invitation(game.gameId.toString()))
            alerts.announce(next)
            compose.waitUntil(5000) { notification(next) != null }
            checkNotNull(notification(next)).actions[0].actionIntent.send()
            compose.waitUntil(15000) { compose.onAllNodesWithText("Sam").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Your side: Black").performScrollTo().assertIsDisplayed()
        } finally {
            for (device in listOf(game, next)) {
                manager.cancel(device.gameId.toString(), 1)
                prefs.edit().remove(device.gameId.toString()).apply()
            }
            if (!previous) alerts.stop()
        }
    }
}

package com.evglukhov.twobrotherschess

import com.evglukhov.twobrotherschess.data.bluetooth.Side
import org.junit.Assert.assertEquals
import org.junit.Test
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameService
import com.evglukhov.twobrotherschess.data.bluetooth.InvitationDecision
import com.evglukhov.twobrotherschess.data.bluetooth.NearbyBluetoothDevice

class SideTest {
    @Test
    fun freshBeaconSurvivesClockSkewInBothDirections() {
        val now = 1_800_000_000_000L
        for (side in Side.entries) {
            val id = BluetoothGameService.newGame(side, 120, now)
            assertEquals(side, BluetoothGameService.hostSideFor(id))
            assertEquals(true, BluetoothGameService.isGame(id))
            assertEquals(120_000L, BluetoothGameService.lifetimeOnDiscovery(id, now - 310_000))
            assertEquals(120_000L, BluetoothGameService.lifetimeOnDiscovery(id, now + 310_000))
            assertEquals(90_000L, BluetoothGameService.lifetimeOnDiscovery(id, now + 30_000))
            assertEquals(false, BluetoothGameService.isGame(BluetoothGameService.uuidFor(side)))
        }
    }

    @Test
    fun advertisedAndConfirmedGuestSidesAreOppositeToHost() {
        for ((host, guest) in listOf(Side.White to Side.Black, Side.Black to Side.White)) {
            val uuid = BluetoothGameService.uuidFor(host)
            val device = NearbyBluetoothDevice(null, "test", BluetoothGameService.hostSideFor(uuid))
            assertEquals(guest, device.assignedSide)
            val message = InvitationDecision.forHost(host).message
            assertEquals(guest, InvitationDecision.entries.single { it.message == message }.guestSide)
        }
    }

    @Test
    fun onlyTwoRandomChoicesNeedAToss() {
        for (guest in Side.entries) {
            assertEquals(guest, Side.fromCode(guest.code))
            for (host in listOf(Side.White, Side.Black)) {
                assertEquals(host, host.resolveHost(guest) { error("Fixed host") })
            }
        }
        assertEquals(Side.Black, Side.Random.resolveHost(Side.White) { error("Fixed guest") })
        assertEquals(Side.White, Side.Random.resolveHost(Side.Black) { error("Fixed guest") })
        assertEquals(Side.White, Side.Random.resolveHost(Side.Random) { true })
        assertEquals(Side.Black, Side.Random.resolveHost(Side.Random) { false })
    }
}

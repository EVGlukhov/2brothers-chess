package com.evglukhov.twobrotherschess.data.wifi

import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameService
import com.evglukhov.twobrotherschess.data.bluetooth.PeerTime
import com.evglukhov.twobrotherschess.data.bluetooth.Side
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WifiRoomsTest {
    @Test fun wifiAndBluetoothShareRoomIdentity() {
        for (side in Side.entries) {
            val id = BluetoothGameService.room(side, 120, PeerTime(5, 3))
            assertEquals(id, parseRoom(id.toString(), "_tbcgame._tcp.local."))
            assertEquals(id, parseRoom(id.toString().uppercase(), "_TBCGAME._TCP"))
        }
    }

    @Test fun rejectsOtherServicesAndMalformedRooms() {
        val id = BluetoothGameService.room(Side.White, 60, PeerTime())
        assertNull(parseRoom(id.toString(), "_other._tcp.local."))
        assertNull(parseRoom("not-a-room", ROOM_TYPE))
        assertNull(parseRoom(UUID.randomUUID().toString(), ROOM_TYPE))
        assertNull(parseRoom(BluetoothGameService.legacyUuid.toString(), ROOM_TYPE))
    }
}

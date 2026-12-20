package com.evglukhov.twobrotherschess.data.bluetooth

import java.util.UUID

object BluetoothGameService {
    val serviceUuid: UUID = UUID.fromString("6e1d4a84-8f3b-4d7a-9c52-1b6e2d7f0a31")
    const val INVITATION_ACCEPTED = "ACCEPT\n"
    const val INVITATION_DECLINED = "DECLINE\n"
}
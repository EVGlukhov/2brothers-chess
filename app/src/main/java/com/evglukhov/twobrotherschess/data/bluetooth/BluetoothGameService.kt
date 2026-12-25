package com.evglukhov.twobrotherschess.data.bluetooth

import java.util.UUID

object BluetoothGameService {
    // Older fixed-side advertisements did not identify the host's color.
    val legacyUuid = UUID.fromString("6e1d4a84-8f3b-4d7a-9c52-1b6e2d7f0a31")
    private val services = mapOf(
        Side.Random to UUID.fromString("c7127a38-d998-4874-b374-c59dd68aca90"),
        Side.White to UUID.fromString("e5ef9e3f-f18c-44bd-a898-c1117bf5f9ac"),
        Side.Black to UUID.fromString("9350143a-f50a-493a-b6a8-073844bb94aa"),
    )
    val scanUuids = services.values + legacyUuid

    fun uuidFor(hostSide: Side?): UUID = hostSide?.let(services::getValue) ?: legacyUuid

    // The upper 64 bits identify the app and side. The lower 64 bits hold
    // a nonce, duration (9 bits) and Unix expiry for older clients.
    fun newGame(side: Side, durationSeconds: Int, now: Long = System.currentTimeMillis()): UUID {
        val expires = (now + 999) / 1000 + durationSeconds
        val nonce = kotlin.random.Random.nextInt().toLong() shl 41
        val duration = durationSeconds.coerceIn(1, 300).toLong() shl 32
        return UUID(uuidFor(side).mostSignificantBits, nonce or duration or expires)
    }

    // 48-bit side prefix, 10 marker, 8 bits of minutes and 6 bits of increment.
    internal fun room(side: Side, durationSeconds: Int, time: PeerTime): UUID {
        val id = newGame(side, durationSeconds)
        val high = (id.mostSignificantBits and -65536L) or 0x8000L or
            (time.minutes.toLong() shl 6) or time.increment.toLong()
        return UUID(high, id.leastSignificantBits)
    }

    internal fun timeFor(uuid: UUID): PeerTime? {
        val high = uuid.mostSignificantBits
        if ((high and 0xc000L) != 0x8000L ||
            services.values.none { (it.mostSignificantBits ushr 16) == (high ushr 16) }
        ) return null
        val minutes = (high.toInt() ushr 6) and 255
        val increment = high.toInt() and 63
        if (minutes > 180 || increment > 60 || (minutes == 0 && increment != 0)) return null
        return PeerTime(minutes, increment)
    }

    fun hostSideFor(uuid: UUID): Side? = services.entries.firstOrNull {
        it.value.mostSignificantBits == uuid.mostSignificantBits ||
            ((it.value.mostSignificantBits ushr 16) == (uuid.mostSignificantBits ushr 16) && timeFor(uuid) != null)
    }?.key

    fun isGame(uuid: UUID) = uuid !in scanUuids && hostSideFor(uuid) != null

    // A fresh advertisement proves the host is still broadcasting. Its clock
    // may be minutes ahead or behind ours. Never discard it based on wall time.
    fun lifetimeOnDiscovery(uuid: UUID, now: Long = System.currentTimeMillis()): Long {
        val duration = (uuid.leastSignificantBits ushr 32) and 0x1ffL
        val limit = (duration.takeIf { it in 1..300 } ?: 120L) * 1000
        val remaining = (uuid.leastSignificantBits and 0xffffffffL) * 1000 - now
        return remaining.takeIf { it in 1..limit } ?: limit
    }
}

enum class InvitationDecision(val message: String, val guestSide: Side?) {
    GuestBlack("ACCEPT\n", Side.Black),
    GuestWhite("ACCEPT_WHITE\n", Side.White),
    Declined("DECLINE\n", null);

    companion object {
        fun forHost(hostSide: Side): InvitationDecision = when (hostSide) {
            Side.White -> GuestBlack
            Side.Black -> GuestWhite
            Side.Random -> error("Resolve the host side before accepting")
        }
    }
}

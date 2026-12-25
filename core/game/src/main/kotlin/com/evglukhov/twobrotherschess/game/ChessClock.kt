package com.evglukhov.twobrotherschess.game

import com.evglukhov.twobrotherschess.chess.PlayerColor

data class ClockReading(val whiteMs: Long, val blackMs: Long) {
    operator fun get(side: PlayerColor) = if (side == PlayerColor.WHITE) whiteMs else blackMs

    fun withTime(side: PlayerColor, ms: Long) =
        if (side == PlayerColor.WHITE) copy(whiteMs = ms) else copy(blackMs = ms)
}

/** All timestamps are monotonic milliseconds. Only elapsed time, never an epoch, is saved. */
class ChessClock(minutes: Int, private val incrementSeconds: Int = 0, saved: LongArray? = null) {
    private val initial = ClockReading(minutes * 60_000L, minutes * 60_000L)
    private val turns = mutableListOf<ClockReading>()
    private var remaining = initial
    private var running: PlayerColor? = null
    private var started = 0L

    init {
        require(minutes > 0 && incrementSeconds >= 0)
        if (saved != null) {
            require(saved.size >= 2 && saved.size % 2 == 0 && saved.all { it >= 0 })
            for (i in saved.indices step 2) {
                val pair = ClockReading(saved[i], saved[i + 1])
                if (i == saved.size - 2) remaining = pair else turns.add(pair)
            }
        }
    }

    fun resume(side: PlayerColor, now: Long) {
        if (running != null) return
        started = now
        running = side
    }

    fun read(now: Long): ClockReading {
        val side = running ?: return remaining
        val elapsed = (now - started).coerceAtLeast(0)
        return remaining.withTime(side, (remaining[side] - elapsed).coerceAtLeast(0))
    }

    fun pause(now: Long) {
        remaining = read(now)
        running = null
    }

    /** Call only for an accepted move, after checking the deadline at the same timestamp. */
    fun moved(side: PlayerColor, now: Long) {
        pause(now)
        check(remaining[side] > 0)
        remaining = remaining.withTime(side, remaining[side] + incrementSeconds * 1000L)
        turns.add(remaining)
    }

    fun undo() {
        running = null
        turns.removeLastOrNull()
        remaining = turns.lastOrNull() ?: initial
    }

    fun save(now: Long): LongArray {
        val current = read(now)
        return LongArray(2 * (turns.size + 1)) { index ->
            val pair = turns.getOrNull(index / 2) ?: current
            if (index % 2 == 0) pair.whiteMs else pair.blackMs
        }
    }
}

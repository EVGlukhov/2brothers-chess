package com.evglukhov.twobrotherschess.data.bluetooth

import java.io.Closeable
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contract of [guarded]: with a timeout the socket is only closed when the
 * block hangs past the deadline (to unblock Android's blocking IO calls);
 * with a null timeout the socket is always released when the block ends.
 */
class PeerReconnectTest {
    private class FakeSocket(val closeFails: Boolean = false) : Closeable {
        var closed = false
            private set

        override fun close() {
            closed = true
            if (closeFails) throw IOException("close failed")
        }
    }

    @Test fun nullTimeoutReleasesTheSocketWhenTheBlockEnds() = runBlocking {
        val socket = FakeSocket()
        val result = socket.guarded(null) { "value" }
        assertEquals("value", result)
        assertTrue(socket.closed)
    }

    @Test fun blockFinishingBeforeTheTimeoutKeepsTheSocketOpen() = runBlocking {
        val socket = FakeSocket()
        val result = socket.guarded(5_000) { "value" }
        assertEquals("value", result)
        assertFalse(socket.closed)
    }

    @Test fun timeoutClosesTheSocketToUnblockIo() = runBlocking {
        val socket = FakeSocket()
        socket.guarded(50) { delay(300) }
        assertTrue(socket.closed)
    }

    @Test fun blockFailureClosesTheSocketAndPropagates() = runBlocking {
        val socket = FakeSocket()
        val error = runCatching {
            socket.guarded(1_000) { throw IOException("boom") }
        }.exceptionOrNull()
        assertTrue(error is IOException)
        assertTrue(socket.closed)
    }

    @Test fun closeFailureNeverEscapesTheGuard() = runBlocking {
        val socket = FakeSocket(closeFails = true)
        socket.guarded(10) { delay(100) }
        assertTrue(socket.closed)
    }
}

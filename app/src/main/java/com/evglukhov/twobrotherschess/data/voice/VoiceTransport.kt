package com.evglukhov.twobrotherschess.data.voice

import java.io.Closeable
import kotlinx.coroutines.flow.StateFlow

internal interface VoiceTransport {
    val peerEnabled: StateFlow<Boolean>
    fun announce(enabled: Boolean)

    /** Own the connection for the duration of the call and release it on cancellation. */
    suspend fun connect(stream: suspend (VoiceChannel) -> Unit)
}

internal interface VoiceChannel : Closeable {
    /** Consume one complete packet before returning. The caller reuses the buffer. */
    suspend fun send(packet: ByteArray)

    /** Fill one packet or throw IOException. Closing either direction must unblock both. */
    suspend fun receive(packet: ByteArray)
}

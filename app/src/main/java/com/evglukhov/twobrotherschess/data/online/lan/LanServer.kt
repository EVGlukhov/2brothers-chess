package com.evglukhov.twobrotherschess.data.online.lan

import com.evglukhov.twobrotherschess.multiplayer.Connection
import com.evglukhov.twobrotherschess.multiplayer.OnlineHub
import com.evglukhov.twobrotherschess.protocol.ClientMessage
import com.evglukhov.twobrotherschess.protocol.Decoded
import com.evglukhov.twobrotherschess.protocol.ProtocolCodec
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.application.install
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.timeout
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.seconds

/** One LAN match. Only the local, in-process player can create a room. */
internal class LanServer(address: String) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val hub = OnlineHub(scope)
    private val engine = embeddedServer(CIO, host = address, port = 0) {
        install(WebSockets) {
            maxFrameSize = ProtocolCodec.MAX_FRAME_CHARS.toLong()
            pingPeriod = PING_SECONDS.seconds
            timeout = TIMEOUT_SECONDS.seconds
        }
        routing {
            webSocket("/ws") {
                val connection = Connection { this@webSocket.cancel() }
                val peer = hub.open(connection)
                val writer = launch {
                    for (event in connection.events) send(Frame.Text(hub.codec.encode(event)))
                }
                try {
                    for (frame in incoming) {
                        if (frame is Frame.Text) guestMessage(peer, frame.readText())
                    }
                } finally {
                    writer.cancel()
                    connection.close()
                    withContext(NonCancellable) { hub.onClose(peer) }
                }
            }
        }
    }

    private suspend fun guestMessage(peer: OnlineHub.Client, text: String) {
        val message = (hub.codec.decode(text) as? Decoded.Ok)?.message
        if (message !is ClientMessage.CreateRoom && message !is ClientMessage.CancelRoom) {
            hub.onText(peer, text)
        }
    }

    suspend fun start(): Int = withContext(Dispatchers.IO) {
        engine.start(wait = false)
        engine.engine.resolvedConnectors().single().port
    }

    suspend fun stop() = withContext(Dispatchers.IO + NonCancellable) {
        try {
            engine.stop(GRACE_MS, STOP_MS)
        } finally {
            scope.cancel()
        }
    }

    private companion object {
        const val PING_SECONDS = 5
        const val TIMEOUT_SECONDS = 15
        const val GRACE_MS = 250L
        const val STOP_MS = 1_000L
    }
}

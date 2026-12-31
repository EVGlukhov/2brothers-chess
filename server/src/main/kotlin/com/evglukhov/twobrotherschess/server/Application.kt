package com.evglukhov.twobrotherschess.server

import com.evglukhov.twobrotherschess.multiplayer.Connection
import com.evglukhov.twobrotherschess.multiplayer.OnlineHub
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.timeout
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.seconds

/** Предел одного WebSocket-кадра, байт. Ограничение действует до разбора содержимого. */
const val MAX_FRAME_SIZE: Long = 64 * 1024

fun main() {
    val port = (System.getenv("PORT") ?: "8080").toInt()
    require(port in 1..65535) { "PORT must be between 1 and 65535" }
    // 0.0.0.0 нужен, чтобы телефоны в сети Wi-Fi (или через туннель для 4G) дошли до Mac.
    val host = System.getenv("HOST") ?: "0.0.0.0"
    embeddedServer(Netty, host = host, port = port, module = Application::module)
        .start(wait = true)
}

fun Application.module() {
    install(WebSockets) {
        pingPeriod = 15.seconds
        timeout = 30.seconds
        maxFrameSize = MAX_FRAME_SIZE
        masking = false
    }
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val hub = OnlineHub(scope)
    monitor.subscribe(ApplicationStopped) { scope.cancel() }

    routing {
        get("/health") { call.respondText("OK") }
        webSocket("/ws") {
            val connection = Connection { this@webSocket.cancel() }
            val client = hub.open(connection)
            val writer = launch {
                for (event in connection.events) {
                    send(Frame.Text(hub.codec.encode(event)))
                }
            }
            try {
                for (frame in incoming) {
                    when (frame) {
                        is Frame.Text -> hub.onText(client, frame.readText())
                        is Frame.Close -> break
                        else -> Unit
                    }
                }
            } finally {
                writer.cancel()
                connection.close()
                withContext(NonCancellable) { hub.onClose(client) }
            }
        }
    }
}

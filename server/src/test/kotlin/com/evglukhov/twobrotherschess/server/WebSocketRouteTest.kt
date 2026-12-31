package com.evglukhov.twobrotherschess.server

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URI
import java.net.http.HttpClient
import java.net.http.WebSocket
import java.nio.ByteBuffer
import java.util.concurrent.CompletionStage
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * Транспортные тесты шага O1. Ping/Pong проверяется через JDK-клиент:
 * встроенный pinger Ktor-клиента перехватывает Pong до приложения.
 */
class WebSocketRouteTest {

    @Test
    fun `health отвечает 200`() = testApplication {
        application { module() }
        val client = createClient {}

        val response = client.get("/health")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("OK", response.bodyAsText())
    }

    @Test
    fun `два клиента одновременно получают Pong со своими данными`() = runBlocking {
        withServer { port ->
            val (first, firstListener) = connect(port)
            val (second, secondListener) = connect(port)
            try {
                val payloadFirst = "ping-first".toByteArray()
                val payloadSecond = "ping-second".toByteArray()

                first.sendPing(ByteBuffer.wrap(payloadFirst)).get(5, TimeUnit.SECONDS)
                second.sendPing(ByteBuffer.wrap(payloadSecond)).get(5, TimeUnit.SECONDS)

                assertArrayEquals(payloadFirst, firstListener.awaitPong())
                assertArrayEquals(payloadSecond, secondListener.awaitPong())
            } finally {
                closeQuietly(first)
                closeQuietly(second)
            }
        }
    }

    @Test
    fun `закрытие одного соединения не мешает второму`() = runBlocking {
        withServer { port ->
            val (first, _) = connect(port)
            val (second, secondListener) = connect(port)
            try {
                closeQuietly(first)

                val payload = "still-alive".toByteArray()
                second.sendPing(ByteBuffer.wrap(payload)).get(5, TimeUnit.SECONDS)

                assertArrayEquals(payload, secondListener.awaitPong())
            } finally {
                closeQuietly(second)
            }
        }
    }

    @Test
    fun `повторный вход после закрытия работает`() = runBlocking {
        withServer { port ->
            val payload = "reconnect".toByteArray()

            val (first, firstListener) = connect(port)
            first.sendPing(ByteBuffer.wrap(payload)).get(5, TimeUnit.SECONDS)
            assertArrayEquals(payload, firstListener.awaitPong())
            closeQuietly(first)

            val (second, secondListener) = connect(port)
            try {
                second.sendPing(ByteBuffer.wrap(payload)).get(5, TimeUnit.SECONDS)
                assertArrayEquals(payload, secondListener.awaitPong())
            } finally {
                closeQuietly(second)
            }
        }
    }

    @Test
    fun `кадр больше предела отклоняется закрытием соединения`() = runBlocking {
        withServer { port ->
            val (socket, listener) = connect(port)
            try {
                val oversized = "x".repeat((MAX_FRAME_SIZE + 1).toInt())
                // Отправка может оборваться, когда сервер уже закрыл соединение.
                try {
                    socket.sendText(oversized, true).get(5, TimeUnit.SECONDS)
                } catch (_: Exception) {
                    // Ожидаемо: сервер закрывает соединение из-за превышения предела кадра.
                }

                // 1009 — TOO_BIG, 1006 — аварийное закрытие соединения.
                val status = listener.awaitClose()
                assertTrue(
                    "Ожидалось закрытие из-за размера кадра, получен код $status",
                    status == 1009 || status == 1006,
                )
            } finally {
                closeQuietly(socket)
            }
        }
    }

    @Test
    fun `кадр в пределах предела принимается без закрытия`() = runBlocking {
        withServer { port ->
            val (socket, listener) = connect(port)
            try {
                // Текстовый кадр в пределах лимита не является игровой командой и не закрывает связь.
                socket.sendText("o1-transport-check", true).get(5, TimeUnit.SECONDS)
                val payload = "after-text".toByteArray()
                socket.sendPing(ByteBuffer.wrap(payload)).get(5, TimeUnit.SECONDS)

                assertArrayEquals(payload, listener.awaitPong())
            } finally {
                closeQuietly(socket)
            }
        }
    }

    private suspend fun withServer(block: suspend (Int) -> Unit) {
        val server = embeddedServer(Netty, port = 0, host = "127.0.0.1") { module() }
        server.start(wait = false)
        try {
            val port = server.engine.resolvedConnectors().first().port
            block(port)
        } finally {
            server.stop(100, 500)
        }
    }

    private fun connect(port: Int): Pair<WebSocket, PongListener> {
        val listener = PongListener()
        val socket = HttpClient.newHttpClient()
            .newWebSocketBuilder()
            .buildAsync(URI.create("ws://127.0.0.1:$port/ws"), listener)
            .get(5, TimeUnit.SECONDS)
        return socket to listener
    }

    private fun closeQuietly(socket: WebSocket) {
        try {
            socket.sendClose(WebSocket.NORMAL_CLOSURE, "bye").get(5, TimeUnit.SECONDS)
        } catch (_: Exception) {
            // Соединение уже закрыто.
        }
    }

    private class PongListener : WebSocket.Listener {
        private val pongs = LinkedBlockingQueue<ByteArray>()
        private val closed = LinkedBlockingQueue<Int>()

        override fun onOpen(webSocket: WebSocket) {
            webSocket.request(1)
        }

        override fun onPong(webSocket: WebSocket, message: ByteBuffer): CompletionStage<*>? {
            val bytes = ByteArray(message.remaining())
            message.get(bytes)
            pongs.offer(bytes)
            webSocket.request(1)
            return null
        }

        override fun onText(webSocket: WebSocket, data: CharSequence, last: Boolean): CompletionStage<*>? {
            webSocket.request(1)
            return null
        }

        override fun onClose(webSocket: WebSocket, statusCode: Int, reason: String): CompletionStage<*>? {
            closed.offer(statusCode)
            return null
        }

        override fun onError(webSocket: WebSocket, error: Throwable) {
            closed.offer(-1)
        }

        fun awaitPong(timeoutMs: Long = 5_000): ByteArray =
            pongs.poll(timeoutMs, TimeUnit.MILLISECONDS)
                ?: throw AssertionError("Pong не получен за $timeoutMs мс")

        fun awaitClose(timeoutMs: Long = 5_000): Int =
            closed.poll(timeoutMs, TimeUnit.MILLISECONDS)
                ?: throw AssertionError("Соединение не закрыто за $timeoutMs мс")
    }
}

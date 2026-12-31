package com.evglukhov.twobrotherschess.data.online

import com.evglukhov.twobrotherschess.protocol.ClientMessage
import com.evglukhov.twobrotherschess.protocol.ProtocolCodec
import com.evglukhov.twobrotherschess.protocol.ServerEvent
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import io.ktor.websocket.send
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.CancellationException
import com.evglukhov.twobrotherschess.protocol.ErrorCode
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.cancel
import com.evglukhov.twobrotherschess.multiplayer.Connection
import com.evglukhov.twobrotherschess.multiplayer.OnlineHub
import io.ktor.client.engine.cio.CIO

/** Состояние связи с сервером. */
sealed interface OnlineStatus {
    data object Disconnected : OnlineStatus
    data object Connecting : OnlineStatus
    data object Connected : OnlineStatus
    data object Reconnecting : OnlineStatus
}

/**
 * Один WebSocket на весь онлайн-режим. Соединение переживает переход из лобби на доску,
 * само переподключается с тем же секретом сессии и сообщает о потере связи.
 *
 * События отдаются только текущим подписчикам: устаревшие события новым подписчикам
 * не доставляются (replay = 0). Секрет сессии привязан к адресу сервера: при смене
 * адреса он сбрасывается. Готовность к командам наступает только после Welcome.
 */
class OnlineClient(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val http = HttpClient(OkHttp) { install(WebSockets) }
    private val lanHttp by lazy { HttpClient(CIO) { install(WebSockets) } }
    @Volatile private var local = false
    internal val isLan get() = local
    private val codec = ProtocolCodec()
    private val outbox = Channel<ClientMessage>(OUTBOX_CAPACITY)

    private val _events = MutableSharedFlow<ServerEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<ServerEvent> = _events

    private val _status = MutableStateFlow<OnlineStatus>(OnlineStatus.Disconnected)
    val status: StateFlow<OnlineStatus> = _status

    internal var store: OnlineSessionStore? = null
    private var job: Job? = null
    @Volatile private var url: String = DEFAULT_URL
    @Volatile private var name: String = "Player"
    @Volatile private var resumeToken: String? = null
    @Volatile private var gameId: String? = null
    @Volatile private var playerId: String? = null

    val lastResumeToken: String? get() = resumeToken

    val playerName: String get() = name

    val currentPlayerId: String? get() = playerId

    fun connect(serverUrl: String, playerName: String) {
        val normalized = normalize(serverUrl)
        val previous = job
        disconnect()
        job = scope.launch {
            previous?.join()
            currentCoroutineContext().ensureActive()
            if (local || url != normalized) forgetSessionInMemory()
            local = false
            url = normalized
            name = playerName.trim().ifBlank { "Player" }
            val saved = store?.load()
            currentCoroutineContext().ensureActive()
            if (saved != null && saved.url == normalized) {
                resumeToken = saved.token
                gameId = saved.gameId
            }
            if (saved != null && saved.url != normalized) forgetSession()
            runLoop(http)
        }
    }

    /** Сохраняет место за столом для следующего подключения. */
    private fun persistGame(id: String?) {
        gameId = id
        if (!local) resumeToken?.let { store?.save(SavedMatch(url, it, id)) }
    }

    /** Забывает секрет и матч: выход в лобби без автоматического возврата в партию. */
    private fun forgetSession() {
        if (!local) store?.clear()
        forgetSessionInMemory()
    }

    private fun forgetSessionInMemory() {
        resumeToken = null
        gameId = null
        playerId = null
    }

    /**
     * Отправка команды. false, если нет соединения или очередь отправки переполнена:
     * команда не теряется молча, вызывающий показывает ошибку.
     */
    fun send(message: ClientMessage): Boolean {
        if (_status.value != OnlineStatus.Connected) return false
        return outbox.trySend(message).isSuccess
    }

    fun disconnect() {
        job?.cancel()
        _status.value = OnlineStatus.Disconnected
        while (outbox.tryReceive().isSuccess) { /* discard queued commands on explicit disconnect */ }
    }

    internal fun connectLan(playerName: String, endpoint: String, hub: OnlineHub? = null) {
        val previous = job
        disconnect()
        job = scope.launch {
            previous?.join()
            currentCoroutineContext().ensureActive()
            local = true
            forgetSessionInMemory()
            name = playerName
            url = endpoint
            if (hub == null) runLoop(lanHttp) else loopback(hub)
        }
    }

    private suspend fun loopback(hub: OnlineHub) = coroutineScope {
        val connection = Connection { this@coroutineScope.cancel() }
        val host = hub.open(connection)
        hub.onText(host, codec.encodeClient(greeting))
        val writer = launch {
            for (message in outbox) hub.onText(host, codec.encodeClient(message))
        }
        try {
            for (event in connection.events) receiveEvent(event)
        } finally {
            writer.cancel()
            hub.onClose(host)
        }
    }

    private suspend fun runLoop(transport: HttpClient) {
        var attempt = 0
        while (currentCoroutineContext().isActive) {
            _status.value = if (attempt == 0) OnlineStatus.Connecting else OnlineStatus.Reconnecting
            try {
                transport.webSocket(url) {
                    send(Frame.Text(codec.encodeClient(greeting)))
                    val writer = launch {
                        for (message in outbox) {
                            send(Frame.Text(codec.encodeClient(message)))
                        }
                    }
                    try {
                        for (frame in incoming) {
                            val event = codec.readEvent(frame) ?: continue
                            currentCoroutineContext().ensureActive()
                            if (event.invalidSession(resumeToken)) {
                                forgetSession()
                                send(Frame.Text(codec.encodeClient(greeting)))
                            } else {
                                if (event is ServerEvent.Welcome) attempt = 0
                                receiveEvent(event)
                            }
                        }
                    } finally {
                        writer.cancel()
                    }
                }
            } catch (_: CancellationException) {
                currentCoroutineContext().ensureActive()
            } catch (failure: java.io.IOException) {
                android.util.Log.w("OnlineClient", "WebSocket: ${failure.javaClass.simpleName}")
            } catch (failure: io.ktor.client.plugins.websocket.WebSocketException) {
                android.util.Log.w("OnlineClient", "WebSocket: ${failure.javaClass.simpleName}")
            } catch (_: IllegalArgumentException) {
                _status.value = OnlineStatus.Disconnected
                return
            }
            currentCoroutineContext().ensureActive()
            _status.value = OnlineStatus.Reconnecting
            attempt++
            delay(backoff(attempt))
        }
    }

    private suspend fun receiveEvent(event: ServerEvent) {
        when (event) {
            is ServerEvent.Welcome -> {
                resumeToken = event.resumeToken
                playerId = event.playerId
                persistGame(gameId)
                _status.value = OnlineStatus.Connected
            }
            is ServerEvent.GameStarted -> persistGame(event.gameId)
            is ServerEvent.Snapshot -> persistGame(event.gameId)
            is ServerEvent.GameLeft -> forgetSession()
            is ServerEvent.Failure -> if (event.code == ErrorCode.GAME_NOT_FOUND) persistGame(null)
            else -> Unit
        }
        _events.emit(event)
    }

    private val greeting get() = ClientMessage.Hello(name = name, resumeToken = resumeToken, gameId = gameId)

    companion object {
        const val DEFAULT_URL = ""

        /** Ограничение очереди отправки: медленный сокет не копит команды бесконечно. */
        const val OUTBOX_CAPACITY = 64
    }
}

private const val RETRY_STEP_MS = 1_000L
private const val MAX_RETRY_MS = 5_000L
private fun backoff(attempt: Int): Long = (RETRY_STEP_MS * attempt).coerceAtMost(MAX_RETRY_MS)

private fun normalize(value: String): String {
    val trimmed = value.trim().removeSuffix("/")
    return when {
        trimmed.startsWith("ws://") || trimmed.startsWith("wss://") -> trimmed
        trimmed.startsWith("http://") -> "ws://" + trimmed.removePrefix("http://")
        trimmed.startsWith("https://") -> "wss://" + trimmed.removePrefix("https://")
        else -> "ws://$trimmed"
    } + if (trimmed.endsWith("/ws")) "" else "/ws"
}

private fun ProtocolCodec.readEvent(frame: Frame): ServerEvent? =
    if (frame is Frame.Text) runCatching { decodeServer(frame.readText()) }.getOrNull() else null

private fun ServerEvent.invalidSession(token: String?) =
    this is ServerEvent.Failure && code == ErrorCode.NOT_AUTHENTICATED && token != null

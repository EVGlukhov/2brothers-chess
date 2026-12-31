package com.evglukhov.twobrotherschess.protocol

import com.evglukhov.twobrotherschess.chess.ChessMove
import kotlinx.serialization.json.Json

/** Результат разбора кадра. Повреждённые данные не доходят до движка. */
sealed interface Decoded {
    data class Ok(val message: ClientMessage) : Decoded
    data class Invalid(val code: ErrorCode, val reason: String) : Decoded
}

/**
 * Общий, не имеющий состояния переводчик кадра в типизированное сообщение и обратно.
 * Единственная точка, где JSON становится объектами домена.
 */
class ProtocolCodec(private val json: Json = DefaultJson) {

    fun decode(text: String): Decoded {
        if (text.length > MAX_FRAME_CHARS) {
            return Decoded.Invalid(ErrorCode.MALFORMED_MESSAGE, "кадр больше $MAX_FRAME_CHARS символов")
        }
        val message = try {
            json.decodeFromString(ClientMessage.serializer(), text)
        } catch (error: Exception) {
            return Decoded.Invalid(ErrorCode.MALFORMED_MESSAGE, error.message ?: "не удалось разобрать кадр")
        }
        if (message.version != PROTOCOL_VERSION) {
            return Decoded.Invalid(
                ErrorCode.UNSUPPORTED_VERSION,
                "поддерживается версия $PROTOCOL_VERSION, получена ${message.version}",
            )
        }
        return validate(message).let { if (it == null) Decoded.Ok(message) else Decoded.Invalid(ErrorCode.BAD_REQUEST, it) }
    }

    fun encode(event: ServerEvent): String = json.encodeToString(ServerEvent.serializer(), event)

    /** Нужен клиентам и тестам: команда в JSON. */
    fun encodeClient(message: ClientMessage): String = json.encodeToString(ClientMessage.serializer(), message)

    /** Нужен клиентам: событие сервера из JSON. */
    fun decodeServer(text: String): ServerEvent = json.decodeFromString(ServerEvent.serializer(), text)

    private fun validate(message: ClientMessage): String? = when (message) {
        is ClientMessage.Hello ->
            if (message.name.isBlank() || message.name.length > Limits.MAX_NAME_LENGTH) {
                "имя должно быть от 1 до ${Limits.MAX_NAME_LENGTH} символов"
            } else {
                message.resumeToken?.let { if (it.length > Limits.MAX_ID_LENGTH) "resumeToken слишком длинный" else null }
                    ?: message.gameId?.let { if (!idOk(it)) "gameId пустой или слишком длинный" else null }
            }

        is ClientMessage.CancelRoom -> idOf(message.roomId)
        is ClientMessage.JoinRoom -> idOf(message.roomId)

        is ClientMessage.Move -> when {
            !idOk(message.gameId) -> "gameId пустой или слишком длинный"
            message.round < 0 -> "round не может быть отрицательным"
            message.expectedRevision < 0 -> "expectedRevision не может быть отрицательным"
            message.ply < 0 -> "ply не может быть отрицательным"
            !idOk(message.commandId) -> "commandId пустой или слишком длинный"
            ChessMove.parse(message.uci) == null -> "uci имеет неверный формат"
            else -> null
        }

        is ClientMessage.Resign -> gameCommand(message.gameId, message.round, message.commandId)
        is ClientMessage.OfferDraw -> gameCommand(message.gameId, message.round, message.commandId)
        is ClientMessage.AnswerDraw -> gameCommand(message.gameId, message.round, message.commandId)
        is ClientMessage.Rematch -> gameCommand(message.gameId, message.round, message.commandId)
        is ClientMessage.CancelDraw -> gameCommand(message.gameId, message.round, message.commandId)
        is ClientMessage.LeaveGame -> gameCommand(message.gameId, message.round, message.commandId)

        is ClientMessage.SyncRequest -> idOf(message.gameId)
        is ClientMessage.CreateRoom, is ClientMessage.ListRooms -> null
    }

    private fun gameCommand(gameId: String, round: Int, commandId: String): String? = when {
        !idOk(gameId) -> "gameId пустой или слишком длинный"
        round < 0 -> "round не может быть отрицательным"
        !idOk(commandId) -> "commandId пустой или слишком длинный"
        else -> null
    }

    private fun idOf(value: String): String? =
        if (!idOk(value)) "идентификатор пустой или длиннее ${Limits.MAX_ID_LENGTH} символов" else null

    private fun idOk(value: String) = value.isNotBlank() && value.length <= Limits.MAX_ID_LENGTH

    companion object {
        /** Предел кадра в символах. Сервер дополнительно ограничивает байты WebSocket-кадра. */
        const val MAX_FRAME_CHARS = 64 * 1024

        val DefaultJson: Json = Json {
            classDiscriminator = "type"
            encodeDefaults = true
            ignoreUnknownKeys = true
            isLenient = false
        }
    }
}

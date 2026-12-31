package com.evglukhov.twobrotherschess.protocol

import com.evglukhov.twobrotherschess.chess.PlayerColor
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Сообщения протокола O2–O8. Формат плоский: поле "type" выбирает конкретный класс,
 * поле "v" содержит версию протокола. Внутренние объекты движка и UI не отправляются.
 */
const val PROTOCOL_VERSION = 1

/** Ограничения формы сообщений. Проверяются и на сервере, и на клиенте. */
object Limits {
    const val MAX_NAME_LENGTH = 32
    const val MAX_ID_LENGTH = 64
    const val MAX_HISTORY = 512
    const val MAX_MINUTES = 180
    const val MAX_INCREMENT_SECONDS = 180
    const val MIN_MINUTES = 1
}

@Serializable
data class TimeControl(val minutes: Int? = null, val incrementSeconds: Int = 0) {
    init {
        require(minutes == null || minutes in Limits.MIN_MINUTES..Limits.MAX_MINUTES) {
            "minutes must be null or in ${Limits.MIN_MINUTES}..${Limits.MAX_MINUTES}"
        }
        require(incrementSeconds in 0..Limits.MAX_INCREMENT_SECONDS) {
            "incrementSeconds must be in 0..${Limits.MAX_INCREMENT_SECONDS}"
        }
    }

    val hasClock: Boolean get() = minutes != null

    companion object {
        val NONE = TimeControl()
    }
}

@Serializable
data class PlayerInfo(val playerId: String, val name: String)

/** Остатки часов в миллисекундах и сторона, чей ход подтверждён сервером. */
@Serializable
data class ClockState(val whiteMs: Long, val blackMs: Long, val turn: PlayerColor)

enum class ResultSide { WHITE, BLACK, DRAW }

enum class EndReason {
    CHECKMATE, STALEMATE, INSUFFICIENT_MATERIAL, REPETITION, FIFTY_MOVES,
    SEVENTY_FIVE_MOVES, RESIGNATION, TIMEOUT, AGREED_DRAW, DISCONNECTION,
}

@Serializable
data class GameResult(val side: ResultSide, val reason: EndReason)

enum class RejectionCode {
    FINISHED, OUT_OF_ORDER, WRONG_TURN, ILLEGAL_MOVE, STALE_REVISION,
    DUPLICATE_COMMAND, NOT_PARTICIPANT, BAD_REQUEST, GAME_NOT_FOUND,
}

enum class ErrorCode {
    UNSUPPORTED_VERSION, MALFORMED_MESSAGE, NOT_AUTHENTICATED, ROOM_NOT_FOUND,
    ROOM_FULL, ROOM_TAKEN, GAME_NOT_FOUND, NOT_PARTICIPANT, BAD_REQUEST, INTERNAL,
}

/** Команды клиента. Сторону, время и результат клиент не назначает себе. */
@Serializable
sealed class ClientMessage {
    @SerialName("v")
    open val version: Int = PROTOCOL_VERSION

    @Serializable
    @SerialName("hello")
    data class Hello(
        val name: String,
        val resumeToken: String? = null,
        val gameId: String? = null,
    ) : ClientMessage()

    @Serializable
    @SerialName("createRoom")
    data class CreateRoom(
        val control: TimeControl = TimeControl.NONE,
        val color: PlayerColor = PlayerColor.WHITE,
    ) : ClientMessage()

    @Serializable
    @SerialName("cancelRoom")
    data class CancelRoom(val roomId: String) : ClientMessage()

    @Serializable
    @SerialName("listRooms")
    data object ListRooms : ClientMessage()

    @Serializable
    @SerialName("joinRoom")
    data class JoinRoom(val roomId: String) : ClientMessage()

    @Serializable
    @SerialName("move")
    data class Move(
        val gameId: String,
        val round: Int,
        val expectedRevision: Int,
        val ply: Int,
        val commandId: String,
        val uci: String,
    ) : ClientMessage()

    @Serializable
    @SerialName("resign")
    data class Resign(val gameId: String, val round: Int, val commandId: String) : ClientMessage()

    @Serializable
    @SerialName("offerDraw")
    data class OfferDraw(val gameId: String, val round: Int, val commandId: String) : ClientMessage()

    @Serializable
    @SerialName("answerDraw")
    data class AnswerDraw(
        val gameId: String,
        val round: Int,
        val commandId: String,
        val accept: Boolean,
    ) : ClientMessage()

    @Serializable
    @SerialName("rematch")
    data class Rematch(val gameId: String, val round: Int, val commandId: String) : ClientMessage()

    @Serializable
    @SerialName("cancelDraw")
    data class CancelDraw(val gameId: String, val round: Int, val commandId: String) : ClientMessage()

    @Serializable
    @SerialName("leaveGame")
    data class LeaveGame(val gameId: String, val round: Int, val commandId: String) : ClientMessage()

    @Serializable
    @SerialName("syncRequest")
    data class SyncRequest(val gameId: String) : ClientMessage()
}

/** События сервера. Все изменения позиции приходят только отсюда. */
@Serializable
sealed class ServerEvent {
    @SerialName("v")
    open val version: Int = PROTOCOL_VERSION

    @Serializable
    @SerialName("welcome")
    data class Welcome(
        val playerId: String,
        val resumeToken: String,
        val protocolVersion: Int = PROTOCOL_VERSION,
    ) : ServerEvent()

    @Serializable
    @SerialName("error")
    data class Failure(
        val code: ErrorCode,
        val reason: String,
        val gameId: String? = null,
        val revision: Int? = null,
    ) : ServerEvent()

    @Serializable
    @SerialName("roomList")
    data class RoomList(val rooms: List<RoomInfo>) : ServerEvent()

    @Serializable
    @SerialName("roomUnavailable")
    data class RoomUnavailable(val roomId: String, val reason: String) : ServerEvent()

    @Serializable
    @SerialName("gameStarted")
    data class GameStarted(
        val gameId: String,
        val round: Int,
        val color: PlayerColor,
        val revision: Int,
        val fen: String,
        val control: TimeControl,
        val opponent: PlayerInfo,
    ) : ServerEvent()

    @Serializable
    @SerialName("moveAccepted")
    data class MoveAccepted(
        val gameId: String,
        val round: Int,
        val revision: Int,
        val ply: Int,
        val commandId: String,
        val uci: String,
        val fen: String,
        val clocks: ClockState,
    ) : ServerEvent()

    @Serializable
    @SerialName("moveRejected")
    data class MoveRejected(
        val gameId: String,
        val round: Int,
        val revision: Int,
        val commandId: String,
        val code: RejectionCode,
        val fen: String,
    ) : ServerEvent()

    @Serializable
    @SerialName("drawOffered")
    data class DrawOffered(val gameId: String, val round: Int, val revision: Int, val from: PlayerColor) : ServerEvent()

    @Serializable
    @SerialName("drawOfferClosed")
    data class DrawOfferClosed(val gameId: String, val round: Int, val revision: Int) : ServerEvent()

    @Serializable
    @SerialName("gameOver")
    data class GameOver(
        val gameId: String,
        val round: Int,
        val revision: Int,
        val result: GameResult,
        val fen: String,
    ) : ServerEvent()

    @Serializable
    @SerialName("clock")
    data class Clock(val gameId: String, val round: Int, val revision: Int, val clocks: ClockState) : ServerEvent()

    @Serializable
    @SerialName("gameLeft")
    data class GameLeft(val gameId: String, val round: Int) : ServerEvent()

    @Serializable
    @SerialName("opponentLeft")
    data class OpponentLeft(val gameId: String, val secondsLeft: Int) : ServerEvent()

    @Serializable
    @SerialName("opponentReturned")
    data class OpponentReturned(val gameId: String, val revision: Int) : ServerEvent()

    @Serializable
    @SerialName("snapshot")
    data class Snapshot(
        val gameId: String,
        val round: Int,
        val revision: Int,
        val fen: String,
        val moves: List<String>,
        val clocks: ClockState,
        val players: Map<PlayerColor, PlayerInfo>,
        val control: TimeControl,
        val offer: DrawOffer? = null,
        val result: GameResult? = null,
    ) : ServerEvent()
}

@Serializable
data class RoomInfo(
    val roomId: String,
    val host: String,
    val hostId: String,
    val control: TimeControl,
    val openPlayers: Int,
)

@Serializable
data class DrawOffer(val from: PlayerColor, val to: PlayerColor)

package com.evglukhov.twobrotherschess.protocol

import com.evglukhov.twobrotherschess.chess.PlayerColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Тесты контракта O2. Фиксированные примеры JSON, неверная версия, отсутствующие поля
 * и неизвестные события должны давать предсказуемый результат без Android и сокетов.
 */
class ProtocolCodecTest {

    private val codec = ProtocolCodec()

    @Test
    fun `пример команды из документа читается`() {
        val json = """{"v":1,"type":"move","gameId":"g42","round":0,"expectedRevision":0,"ply":0,"commandId":"c17","uci":"e2e4"}"""

        val decoded = codec.decode(json)

        assertTrue(decoded is Decoded.Ok)
        val move = (decoded as Decoded.Ok).message as ClientMessage.Move
        assertEquals("g42", move.gameId)
        assertEquals(0, move.expectedRevision)
        assertEquals("e2e4", move.uci)
    }

    @Test
    fun `версия и тип присутствуют в закодированном событии`() {
        val json = codec.encode(
            ServerEvent.MoveAccepted(
                gameId = "g42",
                round = 0,
                revision = 1,
                ply = 1,
                commandId = "c17",
                uci = "e2e4",
                fen = "fen",
                clocks = ClockState(300_000, 300_000, PlayerColor.BLACK),
            ),
        )

        assertTrue(json, json.contains("\"type\":\"moveAccepted\""))
        assertTrue(json, json.contains("\"v\":1"))
    }

    @Test
    fun `событие проходит круг через JSON`() {
        val event: ServerEvent = ServerEvent.Snapshot(
            gameId = "g42",
            round = 0,
            revision = 3,
            fen = "start",
            moves = listOf("e2e4", "e7e5"),
            clocks = ClockState(299_000, 300_000, PlayerColor.WHITE),
            players = mapOf(
                PlayerColor.WHITE to PlayerInfo("p1", "Алекс"),
                PlayerColor.BLACK to PlayerInfo("p2", "Брат"),
            ),
            control = TimeControl(minutes = 5, incrementSeconds = 2),
            offer = DrawOffer(PlayerColor.WHITE, PlayerColor.BLACK),
            result = null,
        )

        val decoded = ProtocolCodec.DefaultJson.decodeFromString(ServerEvent.serializer(), codec.encode(event))

        assertEquals(event, decoded)
    }

    @Test
    fun `неверный JSON даёт MALFORMED_MESSAGE`() {
        val decoded = codec.decode("{не json")

        assertTrue(decoded is Decoded.Invalid)
        assertEquals(ErrorCode.MALFORMED_MESSAGE, (decoded as Decoded.Invalid).code)
    }

    @Test
    fun `отсутствующее обязательное поле даёт ошибку`() {
        val decoded = codec.decode("""{"v":1,"type":"joinRoom"}""")

        assertTrue(decoded is Decoded.Invalid)
        assertEquals(ErrorCode.MALFORMED_MESSAGE, (decoded as Decoded.Invalid).code)
    }

    @Test
    fun `неизвестное событие даёт ошибку`() {
        val decoded = codec.decode("""{"v":1,"type":"launchMissiles"}""")

        assertTrue(decoded is Decoded.Invalid)
        assertEquals(ErrorCode.MALFORMED_MESSAGE, (decoded as Decoded.Invalid).code)
    }

    @Test
    fun `чужая версия отклоняется до разбора полей`() {
        val decoded = codec.decode("""{"v":2,"type":"hello","name":"Алекс"}""")

        assertTrue(decoded is Decoded.Invalid)
        assertEquals(ErrorCode.UNSUPPORTED_VERSION, (decoded as Decoded.Invalid).code)
    }

    @Test
    fun `пустое имя и длинное имя отклоняются`() {
        assertEquals(ErrorCode.BAD_REQUEST, (codec.decode("""{"v":1,"type":"hello","name":"  "}""") as Decoded.Invalid).code)

        val long = codec.decode("""{"v":1,"type":"hello","name":"${"а".repeat(33)}"}""")
        assertEquals(ErrorCode.BAD_REQUEST, (long as Decoded.Invalid).code)
    }

    @Test
    fun `неверный UCI и отрицательный номер отклоняются`() {
        val badUci = codec.decode(
            """{"v":1,"type":"move","gameId":"g42","round":0,"expectedRevision":0,"ply":0,"commandId":"c1","uci":"e9e9"}""",
        )
        assertEquals(ErrorCode.BAD_REQUEST, (badUci as Decoded.Invalid).code)

        val negative = codec.decode(
            """{"v":1,"type":"move","gameId":"g42","round":-1,"expectedRevision":0,"ply":0,"commandId":"c1","uci":"e2e4"}""",
        )
        assertEquals(ErrorCode.BAD_REQUEST, (negative as Decoded.Invalid).code)
    }

    @Test
    fun `unicode в имени сохраняется`() {
        val decoded = codec.decode("""{"v":1,"type":"hello","name":"Алекс — №1"}""")

        val hello = (decoded as Decoded.Ok).message as ClientMessage.Hello
        assertEquals("Алекс — №1", hello.name)
    }

    @Test
    fun `неизвестные поля не мешают разбору`() {
        val decoded = codec.decode(
            """{"v":1,"type":"joinRoom","roomId":"r8","futureField":42}""",
        )

        assertEquals("r8", ((decoded as Decoded.Ok).message as ClientMessage.JoinRoom).roomId)
    }

    @Test
    fun `кадр сверх предела отклоняется`() {
        val decoded = codec.decode("""{"v":1,"type":"hello","name":"${"а".repeat(ProtocolCodec.MAX_FRAME_CHARS)}"}""")

        assertTrue(decoded is Decoded.Invalid)
        assertEquals(ErrorCode.MALFORMED_MESSAGE, (decoded as Decoded.Invalid).code)
    }

    @Test
    fun `параметры времени проверяются при создании`() {
        assertTrue(TimeControl(minutes = 5, incrementSeconds = 2).hasClock)
        assertTrue(!TimeControl.NONE.hasClock)
        assertTrue(runCatching { TimeControl(minutes = 0) }.isFailure)
        assertTrue(runCatching { TimeControl(minutes = 5, incrementSeconds = 999) }.isFailure)
    }
}

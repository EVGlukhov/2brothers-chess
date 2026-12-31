package com.evglukhov.twobrotherschess.multiplayer

import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.protocol.ClientMessage
import com.evglukhov.twobrotherschess.protocol.EndReason
import com.evglukhov.twobrotherschess.protocol.ErrorCode
import com.evglukhov.twobrotherschess.protocol.PlayerInfo
import com.evglukhov.twobrotherschess.protocol.RejectionCode
import com.evglukhov.twobrotherschess.protocol.ResultSide
import com.evglukhov.twobrotherschess.protocol.ServerEvent
import com.evglukhov.twobrotherschess.protocol.TimeControl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Правила матча на JVM: без Android, сокетов и реального ожидания. */
class MatchControllerTest {

    private var now = 0L
    private val clock = MonotonicClock { now }

    private fun controller(control: TimeControl = TimeControl.NONE) = MatchController(
        gameId = "g42",
        players = mapOf(
            PlayerColor.WHITE to PlayerInfo("p1", "Алекс"),
            PlayerColor.BLACK to PlayerInfo("p2", "Брат"),
        ),
        control = control,
        clock = clock,
    )

    private fun move(revision: Int, ply: Int, uci: String, commandId: String = "c$ply", round: Int = 0) =
        ClientMessage.Move("g42", round, revision, ply, commandId, uci)

    private fun List<ServerEvent>.accepted() = filterIsInstance<ServerEvent.MoveAccepted>().singleOrNull()
    private fun List<ServerEvent>.rejected() = filterIsInstance<ServerEvent.MoveRejected>().singleOrNull()
    private fun List<ServerEvent>.over() = filterIsInstance<ServerEvent.GameOver>().singleOrNull()

    @Test
    fun `старт рассылает обоим их цвет и оппонента`() {
        val events = controller().begin(0)

        val started = events.filterIsInstance<ServerEvent.GameStarted>()
        assertEquals(2, started.size)
        assertEquals(PlayerColor.WHITE, started.single { it.color == PlayerColor.WHITE }.color)
        assertEquals("Брат", started.single { it.color == PlayerColor.WHITE }.opponent.name)
        assertEquals("Алекс", started.single { it.color == PlayerColor.BLACK }.opponent.name)
    }

    @Test
    fun `партия до мата с подтверждением позиции`() {
        val match = controller()
        match.begin(0)

        var revision = 0
        for ((ply, uci) in listOf("f2f3", "e7e5", "g2g4", "d8h4").withIndex()) {
            val side = if (ply % 2 == 0) "p1" else "p2"
            val events = match.apply(move(revision, ply, uci), side, now)
            val accepted = events.accepted()
            assertNotNull("ход $uci должен быть принят", accepted)
            assertEquals(revision + 1, accepted!!.revision)
            revision = accepted.revision
        }

        assertTrue(match.finished)
        val over = match.snapshot().result
        assertEquals(ResultSide.BLACK, over?.side)
        assertEquals(EndReason.CHECKMATE, over?.reason)
        assertEquals(4, match.revision)
    }

    @Test
    fun `ход вне очереди отклоняется`() {
        val match = controller()
        match.begin(0)

        val events = match.apply(move(0, 0, "e7e5"), "p2", now)

        assertEquals(RejectionCode.WRONG_TURN, events.rejected()?.code)
        assertEquals(0, match.revision)
    }

    @Test
    fun `чужая партия и неучастник отклоняются`() {
        val match = controller()
        match.begin(0)

        val stranger = match.apply(move(0, 0, "e2e4"), "p9", now)
        assertEquals(ErrorCode.NOT_PARTICIPANT, stranger.filterIsInstance<ServerEvent.Failure>().single().code)

        val otherGame = match.apply(
            ClientMessage.Move("g99", 0, 0, 0, "c1", "e2e4"),
            "p1",
            now,
        )
        assertEquals(ErrorCode.GAME_NOT_FOUND, otherGame.filterIsInstance<ServerEvent.Failure>().single().code)
        assertEquals(0, match.revision)
    }

    @Test
    fun `повтор команды возвращает сохранённый результат и не меняет ревизию`() {
        val match = controller()
        match.begin(0)
        val command = move(0, 0, "e2e4", commandId = "c17")

        val first = match.apply(command, "p1", now)
        val second = match.apply(command, "p1", now)

        assertEquals(first, second)
        assertEquals(1, match.revision)
        assertEquals(first.accepted()?.fen, second.accepted()?.fen)
    }

    @Test
    fun `тот же commandId с другим содержимым отклоняется`() {
        val match = controller()
        match.begin(0)
        match.apply(move(0, 0, "e2e4", commandId = "c17"), "p1", now)

        val other = match.apply(move(1, 0, "d2d4", commandId = "c17"), "p1", now)

        assertEquals(RejectionCode.DUPLICATE_COMMAND, other.rejected()?.code)
        assertEquals(1, match.revision)
    }

    @Test
    fun `устаревшая ревизия и неверный полуход отклоняются`() {
        val match = controller()
        match.begin(0)
        match.apply(move(0, 0, "e2e4"), "p1", now)

        val stale = match.apply(move(0, 1, "e7e5"), "p2", now)
        assertEquals(RejectionCode.STALE_REVISION, stale.rejected()?.code)

        val wrongPly = match.apply(move(1, 5, "e7e5"), "p2", now)
        assertEquals(RejectionCode.OUT_OF_ORDER, wrongPly.rejected()?.code)
        assertEquals(1, match.revision)
    }

    @Test
    fun `нелегальный ход не меняет ревизию и не даёт добавку`() {
        val match = controller(TimeControl(minutes = 5, incrementSeconds = 2))
        match.begin(0)
        now = 8_000

        val illegal = match.apply(move(0, 0, "e2e5"), "p1", now)
        assertEquals(RejectionCode.ILLEGAL_MOVE, illegal.rejected()?.code)
        assertEquals(0, match.revision)
        assertEquals(292_000, match.snapshot().clocks.whiteMs)
    }

    @Test
    fun `ход после завершения отклоняется`() {
        val match = controller()
        match.begin(0)
        var revision = 0
        for ((ply, uci) in listOf("f2f3", "e7e5", "g2g4", "d8h4").withIndex()) {
            revision = match.apply(move(revision, ply, uci), if (ply % 2 == 0) "p1" else "p2", now).accepted()!!.revision
        }

        val after = match.apply(move(revision, 4, "e2e4"), "p1", now)

        assertEquals(RejectionCode.FINISHED, after.rejected()?.code)
    }

    @Test
    fun `часы списываются и добавляют инкремент только за принятый ход`() {
        val match = controller(TimeControl(minutes = 5, incrementSeconds = 2))
        match.begin(0)
        now = 8_000

        val accepted = match.apply(move(0, 0, "e2e4"), "p1", now).accepted()!!

        assertEquals(294_000, accepted.clocks.whiteMs)
        assertEquals(300_000, accepted.clocks.blackMs)
        assertEquals(PlayerColor.BLACK, accepted.clocks.turn)
        assertEquals(PlayerColor.BLACK, match.deadline?.side)
        assertEquals(now + 300_000, match.deadline?.atMs)
    }

    @Test
    fun `истечение времени завершает партию без нового хода`() {
        val match = controller(TimeControl(minutes = 5))
        match.begin(0)
        now = 300_000

        val over = match.tick(now).over()

        assertEquals(EndReason.TIMEOUT, over?.result?.reason)
        assertEquals(ResultSide.BLACK, over?.result?.side)
        assertNull(match.deadline)
        assertEquals(1, match.revision)
    }

    @Test
    fun `ход до срока принимается, при совпадении со сроком выигрывает время`() {
        val before = controller(TimeControl(minutes = 5))
        before.begin(0)
        now = 299_999
        assertNotNull(before.apply(move(0, 0, "e2e4"), "p1", now).accepted())

        now = 0
        val atDeadline = controller(TimeControl(minutes = 5))
        atDeadline.begin(0)
        now = 300_000
        val events = atDeadline.apply(move(0, 0, "e2e4"), "p1", now)
        assertEquals(EndReason.TIMEOUT, events.over()?.result?.reason)
    }

    @Test
    fun `ничья предлагается и принимается только адресатом`() {
        val match = controller()
        match.begin(0)

        val offered = match.apply(ClientMessage.OfferDraw("g42", 0, "c1"), "p1", now)
        assertEquals(PlayerColor.WHITE, offered.filterIsInstance<ServerEvent.DrawOffered>().single().from)
        assertEquals(1, match.revision)

        val wrongAnswer = match.apply(ClientMessage.AnswerDraw("g42", 0, "c2", true), "p1", now)
        assertEquals(ErrorCode.BAD_REQUEST, wrongAnswer.filterIsInstance<ServerEvent.Failure>().single().code)

        val accepted = match.apply(ClientMessage.AnswerDraw("g42", 0, "c3", true), "p2", now)
        assertEquals(EndReason.AGREED_DRAW, accepted.over()?.result?.reason)
        assertEquals(ResultSide.DRAW, accepted.over()?.result?.side)
    }

    @Test
    fun `отказ от ничьей закрывает предложение и сохраняет партию`() {
        val match = controller()
        match.begin(0)
        match.apply(ClientMessage.OfferDraw("g42", 0, "c1"), "p1", now)

        val closed = match.apply(ClientMessage.AnswerDraw("g42", 0, "c2", false), "p2", now)

        assertTrue(closed.any { it is ServerEvent.DrawOfferClosed })
        assertNull(match.snapshot().offer)
        assertTrue(!match.finished)
    }

    @Test
    fun `сдача завершает партию один раз`() {
        val match = controller()
        match.begin(0)

        val first = match.apply(ClientMessage.Resign("g42", 0, "c1"), "p1", now)
        val second = match.apply(ClientMessage.Resign("g42", 0, "c1"), "p1", now)

        assertEquals(EndReason.RESIGNATION, first.over()?.result?.reason)
        assertEquals(ResultSide.BLACK, first.over()?.result?.side)
        assertEquals(first, second)
        assertEquals(1, match.revision)
    }

    @Test
    fun `реванш меняет стороны и увеличивает раунд`() {
        val match = controller()
        match.begin(0)
        match.apply(ClientMessage.Resign("g42", 0, "c1"), "p1", now)

        val firstVote = match.apply(ClientMessage.Rematch("g42", 0, "c2"), "p1", now)
        assertTrue(firstVote.isEmpty())

        val rematch = match.apply(ClientMessage.Rematch("g42", 0, "c3"), "p2", now)
        val started = rematch.filterIsInstance<ServerEvent.GameStarted>()
        assertEquals(2, started.size)
        assertEquals(1, match.round)
        assertEquals(PlayerColor.WHITE, started.single { it.opponent.playerId == "p1" }.color)
        assertEquals(PlayerColor.BLACK, started.single { it.opponent.playerId == "p2" }.color)
        assertTrue(!match.finished)
    }

    @Test
    fun `команда из прошлого раунда отклоняется`() {
        val match = controller()
        match.begin(0)
        match.apply(ClientMessage.Resign("g42", 0, "c1"), "p1", now)
        match.apply(ClientMessage.Rematch("g42", 0, "c2"), "p1", now)
        match.apply(ClientMessage.Rematch("g42", 0, "c3"), "p2", now)

        val stale = match.apply(move(2, 0, "e2e4", commandId = "c9", round = 0), "p1", now)

        assertEquals(RejectionCode.OUT_OF_ORDER, stale.rejected()?.code)
    }

    @Test
    fun `снимок содержит историю, часы и участников`() {
        val match = controller(TimeControl(minutes = 5))
        match.begin(0)
        now = 1_000
        match.apply(move(0, 0, "e2e4"), "p1", now)

        val snapshot = match.snapshot()

        assertEquals(listOf("e2e4"), snapshot.moves)
        assertEquals(1, snapshot.revision)
        assertEquals("p1", snapshot.players.getValue(PlayerColor.WHITE).playerId)
        assertEquals(299_000, snapshot.clocks.whiteMs)
    }

    @Test
    fun `обрыв связи не завершает партию сразу и возврат восстанавливает место`() {
        val match = controller()
        match.begin(0)

        val left = match.disconnected(PlayerColor.WHITE, 1_000)
        assertTrue(left.any { it is ServerEvent.OpponentLeft })
        assertTrue(!match.finished)
        assertTrue(match.resumeWindowExpired(PlayerColor.WHITE, 1_000 + 59_000).isEmpty())

        val back = match.reconnected(PlayerColor.WHITE, 30_000)
        assertTrue(back.any { it is ServerEvent.OpponentReturned })
        assertTrue(!match.isDisconnected(PlayerColor.WHITE))
        assertTrue(match.resumeWindowExpired(PlayerColor.WHITE, 1_000 + 60_000).isEmpty())
    }

    @Test
    fun `срок возврата истёк при отсутствии одного игрока`() {
        val match = controller()
        match.begin(0)
        match.disconnected(PlayerColor.WHITE, 1_000)

        val over = match.resumeWindowExpired(PlayerColor.WHITE, 1_000 + 60_000).over()

        assertEquals(EndReason.DISCONNECTION, over?.result?.reason)
        assertEquals(ResultSide.BLACK, over?.result?.side)
    }

    @Test
    fun `срок возврата отдельный у каждого игрока и не продлевается повторным отключением`() {
        val match = controller()
        match.begin(0)
        match.disconnected(PlayerColor.WHITE, 1_000)
        match.disconnected(PlayerColor.BLACK, 2_000)

        // Повторное отключение того же игрока не сбрасывает срок.
        assertTrue(match.disconnected(PlayerColor.WHITE, 50_000).isEmpty())

        // Белый истёк в 61_000, чёрный в 62_000: к 61_500 проигрывает только белый.
        val events = match.onTimer(MatchTimer(TimerKind.RESUME, 0, PlayerColor.WHITE, 61_000), 61_500)
        assertEquals(EndReason.DISCONNECTION, events.over()?.result?.reason)
        assertTrue(match.isDisconnected(PlayerColor.BLACK))
        assertTrue(match.isDisconnected(PlayerColor.WHITE))

        // Запоздалое срабатывание по чёрному не завершает матч повторно.
        assertTrue(match.onTimer(MatchTimer(TimerKind.RESUME, 0, PlayerColor.BLACK, 62_000), 70_000).isEmpty())
    }

    @Test
    fun `таймер часов раунда не срабатывает в новом раунде`() {
        val match = controller(TimeControl(minutes = 5))
        match.begin(0)
        match.apply(ClientMessage.Resign("g42", 0, "c1"), "p1", now)
        match.apply(ClientMessage.Rematch("g42", 0, "c2"), "p1", now)
        match.apply(ClientMessage.Rematch("g42", 0, "c3"), "p2", now)

        // Часы старого раунда игнорируются, новый раунд не завершается.
        assertTrue(match.onTimer(MatchTimer(TimerKind.CLOCK, 0, PlayerColor.WHITE, 300_000)).isEmpty())
        assertTrue(!match.finished)
        assertEquals(1, match.round)
    }

    @Test
    fun `матч освобождается по сроку реванша и при уходе обоих`() {
        val rematchWindow = controller()
        rematchWindow.begin(0)
        rematchWindow.apply(ClientMessage.Resign("g42", 0, "c1"), "p1", now)
        assertTrue(!rematchWindow.shouldRelease(now))

        now = 2 * 60_000 + 1
        assertTrue(rematchWindow.shouldRelease(now))

        val abandoned = controller()
        abandoned.begin(0)
        abandoned.disconnected(PlayerColor.WHITE, 1_000)
        abandoned.disconnected(PlayerColor.BLACK, 1_100)
        now = 301_000
        assertTrue(!abandoned.shouldRelease(now))
        now = 301_100
        assertTrue(abandoned.shouldRelease(now))
    }

    @Test
    fun `три реванша подряд сохраняют верных адресатов и раунды`() {
        val match = controller()
        match.begin(0)
        for (round in 0..2) {
            match.apply(ClientMessage.Resign("g42", round, "r$round-a"), "p1", now)
            match.apply(ClientMessage.Rematch("g42", round, "r$round-b"), "p1", now)
            val events = match.apply(ClientMessage.Rematch("g42", round, "r$round-c"), "p2", now)
            val started = events.filterIsInstance<ServerEvent.GameStarted>()
            assertEquals(2, started.size)
            assertEquals(round + 1, match.round)
            // После каждого реванша стороны меняются: на раунде 1 p1 играет чёрными.
            val p1Color = if ((round + 1) % 2 == 1) PlayerColor.BLACK else PlayerColor.WHITE
            val p1Event = started.single { it.opponent.playerId == "p1" }
            // Событие p1 относится к белым (p1 — его оппонент), поэтому цвет инвертируем.
            val eventColor = if (p1Event.color == PlayerColor.WHITE) PlayerColor.BLACK else PlayerColor.WHITE
            assertEquals(p1Color, eventColor)
            assertEquals(match.playerId(p1Color), "p1")
        }
        // Команда из старого раунда отклоняется.
        val stale = match.apply(ClientMessage.Rematch("g42", 0, "old"), "p1", now)
        assertTrue(stale.single() is ServerEvent.Failure)
    }

    @Test
    fun `выход из активной партии это сдача и событие GameLeft`() {
        val match = controller()
        match.begin(0)

        val events = match.apply(ClientMessage.LeaveGame("g42", 0, "c1"), "p1", now)

        assertEquals(EndReason.RESIGNATION, events.over()?.result?.reason)
        assertEquals(ResultSide.BLACK, events.over()?.result?.side)
        assertEquals(1, events.filterIsInstance<ServerEvent.GameLeft>().size)
        // Повторный выход не меняет состояние.
        val again = match.apply(ClientMessage.LeaveGame("g42", 0, "c1"), "p1", now)
        assertEquals(events, again)
    }

    @Test
    fun `автор предложения ничьей может отменить его`() {
        val match = controller()
        match.begin(0)
        match.apply(ClientMessage.OfferDraw("g42", 0, "c1"), "p1", now)

        val cancelled = match.apply(ClientMessage.CancelDraw("g42", 0, "c2"), "p1", now)

        assertTrue(cancelled.any { it is ServerEvent.DrawOfferClosed })
        assertNull(match.snapshot().offer)

        // Чужое предложение отменить нельзя.
        match.apply(ClientMessage.OfferDraw("g42", 0, "c3"), "p2", now)
        val wrong = match.apply(ClientMessage.CancelDraw("g42", 0, "c4"), "p1", now)
        assertEquals(ErrorCode.BAD_REQUEST, wrong.filterIsInstance<ServerEvent.Failure>().single().code)
    }

    @Test
    fun `при разрыве у обоих игроков решения не принимаем`() {
        val match = controller()
        match.begin(0)
        match.disconnected(PlayerColor.WHITE, 1_000)
        match.disconnected(PlayerColor.BLACK, 1_100)

        assertTrue(match.resumeWindowExpired(PlayerColor.WHITE, 1_000 + 120_000).isEmpty())
        assertTrue(!match.finished)
    }
}

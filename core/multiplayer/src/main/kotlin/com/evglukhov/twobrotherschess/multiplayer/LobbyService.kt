package com.evglukhov.twobrotherschess.multiplayer

import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.protocol.RoomInfo
import com.evglukhov.twobrotherschess.protocol.TimeControl

/** Открытая комната. Комната живёт, пока автор ждёт второго игрока. */
data class Room(
    val roomId: String,
    val host: GuestSession,
    val control: TimeControl,
    val hostColor: PlayerColor = PlayerColor.WHITE,
)

sealed interface JoinOutcome {
    data class Joined(val room: Room) : JoinOutcome

    /** Комнату уже заняли или отменили. Клиент получает RoomUnavailable и свежий список. */
    data class Taken(val reason: String) : JoinOutcome

    data class NotAllowed(val reason: String) : JoinOutcome
}

/**
 * Открытые игры и подписчики списка. Создание, отмена и занятие места выполняются
 * в одной последовательной операции, поэтому гонка за второе место даёт один матч.
 */
class LobbyService(private val roomIds: IdGenerator = IdGenerator("r")) {
    private val rooms = LinkedHashMap<String, Room>()

    @Synchronized
    fun create(host: GuestSession, control: TimeControl, hostColor: PlayerColor = PlayerColor.WHITE): Room? {
        if (roomsOf(host.playerId).isNotEmpty()) return null
        return Room(roomIds.next(), host, control, hostColor).also { rooms[it.roomId] = it }
    }

    @Synchronized
    fun cancel(roomId: String, by: GuestSession): Boolean {
        val room = rooms[roomId] ?: return false
        if (room.host.playerId != by.playerId) return false
        rooms.remove(roomId)
        return true
    }

    @Synchronized
    fun list(): List<RoomInfo> = rooms.values.map { room ->
        RoomInfo(room.roomId, room.host.name, room.host.playerId, room.control, openPlayers = 1)
    }

    /** Атомарно проверяет обоих игроков и убирает комнату из списка. */
    @Synchronized
    fun join(roomId: String, guest: GuestSession): JoinOutcome {
        val room = rooms[roomId] ?: return JoinOutcome.Taken("игра уже занята или отменена")
        if (room.host.playerId == guest.playerId) return JoinOutcome.NotAllowed("вы уже в этой комнате")
        if (roomsOf(guest.playerId).isNotEmpty()) return JoinOutcome.NotAllowed("вы уже в другой игре")
        rooms.remove(roomId)
        return JoinOutcome.Joined(room)
    }

    /** Возвращает комнату в список, если создание матча не удалось. */
    @Synchronized
    fun restore(room: Room) {
        rooms.putIfAbsent(room.roomId, room)
    }

    /** Убирает свободные комнаты игрока при отключении. */
    @Synchronized
    fun dropHost(playerId: String): List<String> {
        val removed = rooms.values.filter { it.host.playerId == playerId }.map { it.roomId }
        removed.forEach { rooms.remove(it) }
        return removed
    }

    @Synchronized
    fun roomsOf(playerId: String): List<Room> = rooms.values.filter { it.host.playerId == playerId }

    @Synchronized
    fun room(roomId: String): Room? = rooms[roomId]

    @Synchronized
    fun activeCount(): Int = rooms.size
}

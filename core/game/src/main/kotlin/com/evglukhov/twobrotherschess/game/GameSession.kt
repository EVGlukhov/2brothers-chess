package com.evglukhov.twobrotherschess.game

import com.evglukhov.twobrotherschess.chess.*

/** Fixed-camera move animation and clock grace period, shared by both peers. */
const val MOVE_WINDOW_MS = 180

data class GameConfig(
    val white: String,
    val black: String,
    val minutesPerPlayer: Int? = null,
    val drawPolicy: DrawPolicy = DrawPolicy.AUTOMATIC,
) {
    init {
        require(white.isNotBlank() && black.isNotBlank())
        require(minutesPerPlayer == null || minutesPerPlayer > 0)
    }

    fun player(side: PlayerColor): String = if (side == PlayerColor.WHITE) white else black
}

enum class Decision { RESIGNATION, AGREED_DRAW }

data class GameState(
    val position: ChessPosition,
    val moves: List<ChessMove>,
    val claimedDraw: Ending? = null,
    val capturesByPly: List<Char?> = emptyList(),
    val timedOut: PlayerColor? = null,
    val decision: Decision? = null,
    val resigned: PlayerColor? = null,
) {
    val ending: Ending? get() = position.ending ?: claimedDraw
    val isFinished: Boolean get() = ending != null || timedOut != null || decision != null
    val materialBalance: Int = position.pieces.values.sumOf { piece ->
        val value = when (piece.lowercaseChar()) {
            'q' -> 9
            'r' -> 5
            'n', 'b' -> 3
            'p' -> 1
            else -> 0
        }
        if (piece.isUpperCase()) value else -value
    }

    val winner: PlayerColor? get() {
        if (decision == Decision.RESIGNATION) {
            return if ((resigned ?: position.turn) == PlayerColor.WHITE) PlayerColor.BLACK else PlayerColor.WHITE
        }
        val loser = timedOut ?: return position.winner
        val opponent = if (loser == PlayerColor.WHITE) PlayerColor.BLACK else PlayerColor.WHITE
        val pieces = position.pieces.values.filter { it.isUpperCase() == (opponent == PlayerColor.WHITE) }
            .map { it.lowercaseChar() }.filterNot { it == 'k' }
        if (pieces.isEmpty()) return null
        if (pieces.size == 1) {
            val defenders = position.pieces.values.filter { it.isUpperCase() == (loser == PlayerColor.WHITE) }
                .map { it.lowercaseChar() }
            if (pieces.single() == 'n' && defenders.all { it in "kq" }) return null
            if (pieces.single() == 'b' && defenders.all { it in "kqr" }) return null
        }
        return opponent
    }
    val ply: Int get() = moves.size
}

data class MoveRequest(val side: PlayerColor, val ply: Int, val uci: String)
enum class Rejection { FINISHED, OUT_OF_ORDER, WRONG_TURN, ILLEGAL_MOVE }

/** A single writer (local controller or host) serializes requests from all players. */
class GameSession(
    val config: GameConfig,
    private val engine: ChessEngine = ChesslibEngine(draws = config.drawPolicy),
) {
    var state = GameState(engine.position, engine.history)
        private set

    fun submit(request: MoveRequest): Rejection? {
        if (state.isFinished) return Rejection.FINISHED
        if (request.ply != state.ply) return Rejection.OUT_OF_ORDER
        if (request.side != state.position.turn) return Rejection.WRONG_TURN
        if (!engine.play(request.uci)) return Rejection.ILLEGAL_MOVE
        val move = state.position.legalMoves.single { it.uci == request.uci }
        val board = state.position.pieces
        val captured = board[move.to] ?: if (board[move.from]?.lowercaseChar() == 'p' &&
            move.from[0] != move.to[0]) board["${move.to[0]}${move.from[1]}"] else null
        state = GameState(engine.position, state.moves + move, capturesByPly = state.capturesByPly + captured)
        return null
    }

    fun finish(decision: Decision, actor: PlayerColor = state.position.turn): Boolean {
        if (state.isFinished) return false
        state = state.copy(decision = decision, resigned = actor.takeIf { decision == Decision.RESIGNATION })
        return true
    }

    fun expire() {
        if (!state.isFinished) state = state.copy(timedOut = state.position.turn)
    }

    fun claimDraw(side: PlayerColor): Boolean {
        if (state.isFinished || side != state.position.turn) return false
        val reason = state.position.claimableDraw ?: return false
        state = state.copy(claimedDraw = reason)
        return true
    }

    fun undo(): Boolean {
        if (!engine.undo()) return false
        state = GameState(engine.position, engine.history, capturesByPly = state.capturesByPly.dropLast(1))
        return true
    }

    fun pgn(): String {
        fun escape(name: String) = name.replace("\\", "\\\\").replace("\"", "\\\"")
            .replace('\n', ' ').replace('\r', ' ')
        val text = engine.pgn()
            .replace("[White \"?\"]", "[White \"${escape(config.white)}\"]")
            .replace("[Black \"?\"]", "[Black \"${escape(config.black)}\"]")
        if (state.timedOut != null || state.decision != null) {
            val result = when (state.winner) {
                PlayerColor.WHITE -> "1-0"
                PlayerColor.BLACK -> "0-1"
                null -> "1/2-1/2"
            }
            return text.replace("[Result \"*\"]", "[Result \"$result\"]").removeSuffix("*") + result
        }
        if (state.claimedDraw == null) return text
        return text.replace("[Result \"*\"]", "[Result \"1/2-1/2\"]").removeSuffix("*") + "1/2-1/2"
    }

    companion object {
        /** Replay instead of loading only the last FEN, preserving castling and repetitions. */
        fun restore(config: GameConfig, moves: List<String>, claimed: Boolean = false): GameSession {
            val session = GameSession(config)
            for ((ply, uci) in moves.withIndex()) {
                val request = MoveRequest(session.state.position.turn, ply, uci)
                require(session.submit(request) == null) { "Invalid move at ply $ply" }
            }
            if (claimed) require(session.claimDraw(session.state.position.turn))
            return session
        }
    }
}

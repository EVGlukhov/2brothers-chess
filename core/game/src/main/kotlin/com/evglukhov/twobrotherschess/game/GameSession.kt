package com.evglukhov.twobrotherschess.game

import com.evglukhov.twobrotherschess.chess.*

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

data class GameState(
    val position: ChessPosition,
    val moves: List<ChessMove>,
    val claimedDraw: Ending? = null,
) {
    val ending: Ending? get() = position.ending ?: claimedDraw
    val isFinished: Boolean get() = ending != null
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
        state = GameState(engine.position, state.moves + state.position.legalMoves.single { it.uci == request.uci })
        return null
    }

    fun claimDraw(side: PlayerColor): Boolean {
        if (state.isFinished || side != state.position.turn) return false
        val reason = state.position.claimableDraw ?: return false
        state = state.copy(claimedDraw = reason)
        return true
    }

    fun undo(): Boolean {
        if (!engine.undo()) return false
        state = GameState(engine.position, engine.history)
        return true
    }

    fun pgn(): String {
        fun escape(name: String) = name.replace("\\", "\\\\").replace("\"", "\\\"")
            .replace('\n', ' ').replace('\r', ' ')
        val text = engine.pgn()
            .replace("[White \"?\"]", "[White \"${escape(config.white)}\"]")
            .replace("[Black \"?\"]", "[Black \"${escape(config.black)}\"]")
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

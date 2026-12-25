package com.evglukhov.twobrotherschess.chess

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.MoveList

enum class PlayerColor { WHITE, BLACK }
enum class Ending { CHECKMATE, STALEMATE, INSUFFICIENT_MATERIAL, REPETITION, FIFTY_MOVES, SEVENTY_FIVE_MOVES }
enum class DrawPolicy { AUTOMATIC, ON_CLAIM }

data class ChessMove(val from: String, val to: String, val promotion: Char? = null) {
    val uci: String get() = from + to + (promotion ?: "")

    companion object {
        private val pattern = Regex("[a-h][1-8][a-h][1-8][qrbn]?")

        fun parse(uci: String): ChessMove? {
            if (!uci.matches(pattern)) return null
            return ChessMove(uci.take(2), uci.substring(2, 4), uci.getOrNull(4))
        }
    }
}

data class ChessPosition(
    val fen: String,
    val turn: PlayerColor,
    // Algebraic square to FEN symbol. Uppercase pieces are white.
    val pieces: Map<String, Char>,
    val legalMoves: List<ChessMove>,
    val inCheck: Boolean,
    val ending: Ending?,
    val claimableDraw: Ending? = null,
) {
    val winner: PlayerColor? get() = when {
        ending != Ending.CHECKMATE -> null
        turn == PlayerColor.WHITE -> PlayerColor.BLACK
        else -> PlayerColor.WHITE
    }
}

interface ChessEngine {
    val position: ChessPosition
    val history: List<ChessMove>
    fun play(uci: String): Boolean
    fun undo(): Boolean
    fun pgn(): String
}

/** One instance per game. Only the owner of the game session may mutate it. */
class ChesslibEngine(
    initialFen: String? = null,
    private val draws: DrawPolicy = DrawPolicy.AUTOMATIC,
) : ChessEngine {
    private val board = Board().apply { if (initialFen != null) loadFromFen(initialFen) }
    private val start = board.fen
    private val moves = MoveList(start)
    private var candidates = board.legalMoves()

    override var position: ChessPosition = snapshot()
        private set
    override val history: List<ChessMove> get() = moves.map { requireNotNull(ChessMove.parse(it.toString())) }

    fun notation(): List<String> = if (moves.isEmpty()) emptyList() else moves.toSanArray().toList()

    override fun play(uci: String): Boolean {
        if (position.ending != null) return false
        // Never trust a move from a client, including one with a valid source square.
        val move = candidates.firstOrNull { it.toString() == uci } ?: return false
        check(board.doMove(move))
        moves.add(move)
        refresh()
        return true
    }

    override fun undo(): Boolean {
        if (moves.isEmpty()) return false
        board.undoMove()
        moves.removeAt(moves.lastIndex)
        refresh()
        return true
    }

    private fun refresh() {
        candidates = board.legalMoves()
        position = snapshot()
    }

    private fun snapshot(): ChessPosition {
        val check = board.isKingAttacked
        val turn = if (board.sideToMove == Side.WHITE) PlayerColor.WHITE else PlayerColor.BLACK
        val claim = when {
            board.isRepetition -> Ending.REPETITION
            board.halfMoveCounter >= 100 -> Ending.FIFTY_MOVES
            else -> null
        }
        val ending = when {
            candidates.isEmpty() -> if (check) Ending.CHECKMATE else Ending.STALEMATE
            board.isInsufficientMaterial -> Ending.INSUFFICIENT_MATERIAL
            board.isRepetition(5) -> Ending.REPETITION
            board.halfMoveCounter >= 150 -> Ending.SEVENTY_FIVE_MOVES
            draws == DrawPolicy.AUTOMATIC -> claim
            else -> null
        }
        val pieces = buildMap {
            for (square in Square.values()) {
                if (square == Square.NONE) continue
                val piece = board.getPiece(square)
                if (piece != com.github.bhlangonijr.chesslib.Piece.NONE) {
                    put(square.name.lowercase(), piece.fenSymbol.single())
                }
            }
        }
        val legal = if (ending == null) candidates.map { requireNotNull(ChessMove.parse(it.toString())) }
            else emptyList()
        return ChessPosition(board.fen, turn, pieces, legal, check, ending, claim.takeIf { ending == null })
    }

    override fun pgn(): String {
        val result = when (position.winner) {
            PlayerColor.WHITE -> "1-0"
            PlayerColor.BLACK -> "0-1"
            null -> if (position.ending == null) "*" else "1/2-1/2"
        }
        return buildString {
            appendLine("[Event \"Casual Game\"]")
            appendLine("[Site \"?\"]")
            appendLine("[Date \"????.??.??\"]")
            appendLine("[Round \"-\"]")
            appendLine("[White \"?\"]")
            appendLine("[Black \"?\"]")
            appendLine("[Result \"$result\"]")
            if (start != Board().fen) {
                appendLine("[SetUp \"1\"]")
                appendLine("[FEN \"$start\"]")
            }
            appendLine()
            if (moves.isNotEmpty()) append(moves.toSanWithMoveNumbers().trim()).append(' ')
            append(result)
        }
    }
}

package com.example.chess

import kotlin.math.abs

enum class Side(val index: Int) {
    WHITE(0),
    BLACK(1);

    fun opposite(): Side = if (this == WHITE) BLACK else WHITE
}

enum class PieceType(
    val index: Int,
    val letter: Char,
    val materialValue: Int
) {
    PAWN(0, 'P', 1),
    KNIGHT(1, 'N', 3),
    BISHOP(2, 'B', 3),
    ROOK(3, 'R', 5),
    QUEEN(4, 'Q', 9),
    KING(5, 'K', 0);

    companion object {
        fun fromIndex(i: Int): PieceType = entries[i]
        fun fromChar(c: Char): PieceType? = when (c.uppercaseChar()) {
            'P' -> PAWN
            'N' -> KNIGHT
            'B' -> BISHOP
            'R' -> ROOK
            'Q' -> QUEEN
            'K' -> KING
            else -> null
        }
    }
}

/**
 * Compact piece encoding:
 * 0 = empty
 * 1..6 = White P, N, B, R, Q, K
 * 9..14 = Black P, N, B, R, Q, K
 */
object Pieces {
    const val EMPTY = 0
    const val WHITE_PAWN = 1
    const val WHITE_KNIGHT = 2
    const val WHITE_BISHOP = 3
    const val WHITE_ROOK = 4
    const val WHITE_QUEEN = 5
    const val WHITE_KING = 6

    const val BLACK_PAWN = 9
    const val BLACK_KNIGHT = 10
    const val BLACK_BISHOP = 11
    const val BLACK_ROOK = 12
    const val BLACK_QUEEN = 13
    const val BLACK_KING = 14

    fun make(side: Side, type: PieceType): Int =
        (if (side == Side.BLACK) 8 else 0) + (type.index + 1)

    fun isEmpty(piece: Int): Boolean = piece == EMPTY

    fun isWhite(piece: Int): Boolean = piece in 1..6

    fun isBlack(piece: Int): Boolean = piece in 9..14

    fun sideOf(piece: Int): Side? = when {
        piece in 1..6 -> Side.WHITE
        piece in 9..14 -> Side.BLACK
        else -> null
    }

    fun typeOf(piece: Int): PieceType? = when {
        piece == EMPTY -> null
        else -> PieceType.fromIndex((piece and 7) - 1)
    }

    fun typeIndex(piece: Int): Int = (piece and 7) - 1

    fun toFenChar(piece: Int): Char {
        val type = typeOf(piece) ?: return ' '
        return if (isWhite(piece)) type.letter else type.letter.lowercaseChar()
    }

    fun fromFenChar(c: Char): Int {
        val type = PieceType.fromChar(c) ?: return EMPTY
        val side = if (c.isUpperCase()) Side.WHITE else Side.BLACK
        return make(side, type)
    }
}

object Squares {
    // 0 = a1, 7 = h1, 56 = a8, 63 = h8
    fun of(file: Int, rank: Int): Int = rank * 8 + file
    fun fileOf(sq: Int): Int = sq and 7
    fun rankOf(sq: Int): Int = sq ushr 3
    fun name(sq: Int): String = "${('a' + fileOf(sq))}${rankOf(sq) + 1}"

    fun parse(text: String): Int? {
        if (text.length < 2) return null
        val file = text[0] - 'a'
        val rank = text[1] - '1'
        if (file !in 0..7 || rank !in 0..7) return null
        return of(file, rank)
    }
}

object MoveFlags {
    const val NONE = 0
    const val CAPTURE = 1
    const val DOUBLE_PAWN_PUSH = 2
    const val EN_PASSANT = 4
    const val CASTLE_KING = 8
    const val CASTLE_QUEEN = 16
}

data class ChessMove(
    val from: Int,
    val to: Int,
    val promotion: PieceType? = null,
    val flags: Int = MoveFlags.NONE
) {
    val isCapture: Boolean get() = (flags and MoveFlags.CAPTURE) != 0
    val isEnPassant: Boolean get() = (flags and MoveFlags.EN_PASSANT) != 0
    val isCastleKing: Boolean get() = (flags and MoveFlags.CASTLE_KING) != 0
    val isCastleQueen: Boolean get() = (flags and MoveFlags.CASTLE_QUEEN) != 0
    val isCastle: Boolean get() = isCastleKing || isCastleQueen
    val isPromotion: Boolean get() = promotion != null
    val isDoublePush: Boolean get() = (flags and MoveFlags.DOUBLE_PAWN_PUSH) != 0

    fun toUci(): String {
        val promo = when (promotion) {
            PieceType.QUEEN -> "q"
            PieceType.ROOK -> "r"
            PieceType.BISHOP -> "b"
            PieceType.KNIGHT -> "n"
            else -> ""
        }
        return Squares.name(from) + Squares.name(to) + promo
    }

    companion object {
        fun fromUciCoords(uci: String): Triple<Int, Int, PieceType?>? {
            if (uci.length < 4) return null
            val from = Squares.parse(uci.substring(0, 2)) ?: return null
            val to = Squares.parse(uci.substring(2, 4)) ?: return null
            val promo = if (uci.length >= 5) {
                when (uci[4].lowercaseChar()) {
                    'q' -> PieceType.QUEEN
                    'r' -> PieceType.ROOK
                    'b' -> PieceType.BISHOP
                    'n' -> PieceType.KNIGHT
                    else -> null
                }
            } else null
            return Triple(from, to, promo)
        }
    }
}

sealed interface GameResult {
    data object Ongoing : GameResult
    data object WhiteWinsCheckmate : GameResult
    data object BlackWinsCheckmate : GameResult
    data object WhiteWinsTimeout : GameResult
    data object BlackWinsTimeout : GameResult
    data object WhiteResigned : GameResult
    data object BlackResigned : GameResult
    data object DrawStalemate : GameResult
    data object DrawInsufficientMaterial : GameResult
    data object DrawFiftyMove : GameResult
    data object DrawRepetition : GameResult

    val isOver: Boolean get() = this != Ongoing

    val pgnToken: String
        get() = when (this) {
            Ongoing -> "*"
            WhiteWinsCheckmate, WhiteWinsTimeout, BlackResigned -> "1-0"
            BlackWinsCheckmate, BlackWinsTimeout, WhiteResigned -> "0-1"
            DrawStalemate, DrawInsufficientMaterial, DrawFiftyMove, DrawRepetition -> "1/2-1/2"
        }

    val title: String
        get() = when (this) {
            Ongoing -> "In Progress"
            WhiteWinsCheckmate -> "White Wins by Checkmate"
            BlackWinsCheckmate -> "Black Wins by Checkmate"
            WhiteWinsTimeout -> "White Wins on Time"
            BlackWinsTimeout -> "Black Wins on Time"
            WhiteResigned -> "Black Wins by Resignation"
            BlackResigned -> "White Wins by Resignation"
            DrawStalemate -> "Draw by Stalemate"
            DrawInsufficientMaterial -> "Draw — Insufficient Material"
            DrawFiftyMove -> "Draw — 50-Move Rule"
            DrawRepetition -> "Draw — Threefold Repetition"
        }

    val winnerSide: Side?
        get() = when (this) {
            WhiteWinsCheckmate, WhiteWinsTimeout, BlackResigned -> Side.WHITE
            BlackWinsCheckmate, BlackWinsTimeout, WhiteResigned -> Side.BLACK
            else -> null
        }

    companion object {
        fun fromPgnToken(token: String, reason: String): GameResult = when {
            token == "1-0" && reason.contains("time", true) -> WhiteWinsTimeout
            token == "1-0" && reason.contains("resign", true) -> BlackResigned
            token == "1-0" -> WhiteWinsCheckmate
            token == "0-1" && reason.contains("time", true) -> BlackWinsTimeout
            token == "0-1" && reason.contains("resign", true) -> WhiteResigned
            token == "0-1" -> BlackWinsCheckmate
            reason.contains("stalemate", true) -> DrawStalemate
            reason.contains("repetition", true) -> DrawRepetition
            reason.contains("50", true) || reason.contains("fifty", true) -> DrawFiftyMove
            reason.contains("material", true) -> DrawInsufficientMaterial
            else -> DrawStalemate
        }
    }
}

enum class MoveClassification(
    val label: String,
    val badge: String,
    val symbol: String
) {
    BOOK("Book", "B", "📖"),
    BRILLIANT("Brilliant", "!!", "!!"),
    GREAT("Great", "!", "!"),
    BEST("Best", "★", "★"),
    EXCELLENT("Excellent", "✓", "✓"),
    GOOD("Good", "○", "○"),
    INACCURACY("Inaccuracy", "?!", "?!"),
    MISTAKE("Mistake", "?", "?"),
    BLUNDER("Blunder", "??", "??")
}

data class EngineEvaluation(
    val scoreCp: Int,          // From White's perspective (+ = White better)
    val mateIn: Int? = null,   // Positive = White mates in N, Negative = Black mates in N
    val depth: Int = 0,
    val nodes: Long = 0L,
    val pvUci: List<String> = emptyList(),
    val bestMoveUci: String? = null,
    val engineSource: String = "Kotlin Engine"
) {
    fun formatScore(): String {
        val m = mateIn
        if (m != null) {
            return if (m > 0) "M$m" else "-M${abs(m)}"
        }
        val pawns = scoreCp / 100.0
        val rounded = String.format(java.util.Locale.US, "%.1f", abs(pawns))
        return when {
            scoreCp >= 5 -> "+$rounded"
            scoreCp <= -5 -> "-$rounded"
            else -> "0.0"
        }
    }

    /** Normalized [0f..1f] where 1f = completely winning for White, 0f = completely winning for Black. */
    fun winBarFraction(): Float {
        val m = mateIn
        if (m != null) {
            return if (m > 0) 0.98f else 0.02f
        }
        // Smooth sigmoid scaling similar to chess evaluation bars
        val clamped = scoreCp.coerceIn(-1200, 1200).toDouble()
        val exp = kotlin.math.exp(-clamped / 320.0)
        val frac = (1.0 / (1.0 + exp)).toFloat()
        return frac.coerceIn(0.03f, 0.97f)
    }

    /** Convert centipawns into approximate win percentage (Lichess-inspired curve). */
    fun whiteWinPercent(): Double {
        val m = mateIn
        if (m != null) return if (m > 0) 100.0 else 0.0
        val clamped = scoreCp.coerceIn(-2000, 2000)
        return 50.0 + 50.0 * (2.0 / (1.0 + kotlin.math.exp(-0.00368208 * clamped)) - 1.0)
    }
}

data class AnalyzedMove(
    val ply: Int,
    val side: Side,
    val san: String,
    val uci: String,
    val fenBefore: String,
    val fenAfter: String,
    val evalBeforeCp: Int,
    val evalAfterCp: Int,
    val mateAfter: Int?,
    val bestMoveUci: String?,
    val bestMoveSan: String?,
    val cpLoss: Int,
    val winPercentLoss: Double,
    val classification: MoveClassification,
    val pvLineSan: List<String> = emptyList()
)

data class GameReviewSummary(
    val whiteAccuracy: Int,
    val blackAccuracy: Int,
    val analyzedMoves: List<AnalyzedMove>,
    val evalSeriesCp: List<Int> // length = moves.size + 1 (starting from initial position)
)

data class MaterialBreakdown(
    val whiteCaptured: List<PieceType>, // Black pieces captured by White
    val blackCaptured: List<PieceType>, // White pieces captured by Black
    val advantageWhite: Int             // + = White up material, - = Black up material
)

data class AiPreset(
    val level: Int,
    val label: String,
    val ratingLabel: String,
    val maxDepth: Int,
    val maxTimeMs: Int,
    val randomnessCp: Int,
    val stockfishSkill: Int
) {
    companion object {
        val PRESETS = listOf(
            AiPreset(1, "Beginner", "600", maxDepth = 2, maxTimeMs = 150, randomnessCp = 260, stockfishSkill = 1),
            AiPreset(2, "Casual", "1000", maxDepth = 3, maxTimeMs = 300, randomnessCp = 120, stockfishSkill = 4),
            AiPreset(3, "Club", "1400", maxDepth = 4, maxTimeMs = 600, randomnessCp = 45, stockfishSkill = 9),
            AiPreset(4, "Expert", "1800", maxDepth = 5, maxTimeMs = 1100, randomnessCp = 12, stockfishSkill = 15),
            AiPreset(5, "Master", "2100+", maxDepth = 7, maxTimeMs = 1800, randomnessCp = 0, stockfishSkill = 20)
        )

        fun byLevel(level: Int): AiPreset = PRESETS.firstOrNull { it.level == level } ?: PRESETS[2]
    }
}

data class TimeControl(
    val id: String,
    val label: String,
    val baseSeconds: Int,
    val incrementSeconds: Int
) {
    val isUnlimited: Boolean get() = baseSeconds <= 0

    companion object {
        val OPTIONS = listOf(
            TimeControl("unlimited", "No Clock", 0, 0),
            TimeControl("1+0", "1 min", 60, 0),
            TimeControl("3+2", "3 | 2", 180, 2),
            TimeControl("5+0", "5 min", 300, 0),
            TimeControl("10+0", "10 min", 600, 0),
            TimeControl("15+10", "15 | 10", 900, 10)
        )

        fun byId(id: String): TimeControl = OPTIONS.firstOrNull { it.id == id } ?: OPTIONS.first()
    }
}

enum class GameMode(val label: String) {
    VS_ENGINE("vs Engine"),
    PASS_AND_PLAY("Pass & Play")
}

enum class PlaySideChoice(val label: String) {
    WHITE("White"),
    BLACK("Black"),
    RANDOM("Random")
}

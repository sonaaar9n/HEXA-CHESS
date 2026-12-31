package com.example.chess

import kotlin.random.Random

/**
 * Deterministic Zobrist hashing keys for transposition tables & threefold repetition.
 */
object Zobrist {
    val pieceSquare = Array(16) { LongArray(64) }
    val castling = LongArray(16)
    val enPassantFile = LongArray(8)
    val sideToMove: Long

    init {
        val rng = Random(0x5A7B3C9D1E2F4051L)
        for (p in 0 until 16) {
            for (sq in 0 until 64) {
                pieceSquare[p][sq] = rng.nextLong()
            }
        }
        for (c in 0 until 16) castling[c] = rng.nextLong()
        for (f in 0 until 8) enPassantFile[f] = rng.nextLong()
        sideToMove = rng.nextLong()
    }
}

/**
 * Complete, self-contained 100% Kotlin chess rules engine.
 * Supports castling, en passant, promotions, check/checkmate/stalemate,
 * 50-move rule, threefold repetition, insufficient material, FEN, SAN, and PGN.
 */
class ChessBoard {
    val squares = IntArray(64)
    var sideToMove: Side = Side.WHITE
        private set
    var castlingRights: Int = 0 // bit 0=WK, 1=WQ, 2=BK, 3=BQ
        private set
    var enPassantSquare: Int = -1
        private set
    var halfMoveClock: Int = 0
        private set
    var fullMoveNumber: Int = 1
        private set
    var whiteKingSq: Int = 4
        private set
    var blackKingSq: Int = 60
        private set
    var zobristHash: Long = 0L
        private set

    private class UndoRecord(
        val move: ChessMove,
        val movedPiece: Int,
        val capturedPiece: Int,
        val prevCastling: Int,
        val prevEnPassant: Int,
        val prevHalfMove: Int,
        val prevHash: Long
    )

    private val undoStack = ArrayList<UndoRecord>(256)
    val hashHistory = ArrayList<Long>(256)

    companion object {
        const val CASTLE_WK = 1
        const val CASTLE_WQ = 2
        const val CASTLE_BK = 4
        const val CASTLE_BQ = 8
        const val STARTING_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        private val KNIGHT_DELTAS = arrayOf(
            intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, -2), intArrayOf(-1, 2),
            intArrayOf(1, -2), intArrayOf(1, 2), intArrayOf(2, -1), intArrayOf(2, 1)
        )
        private val KING_DELTAS = arrayOf(
            intArrayOf(-1, -1), intArrayOf(-1, 0), intArrayOf(-1, 1),
            intArrayOf(0, -1), intArrayOf(0, 1),
            intArrayOf(1, -1), intArrayOf(1, 0), intArrayOf(1, 1)
        )
        private val BISHOP_DIRS = arrayOf(
            intArrayOf(-1, -1), intArrayOf(-1, 1), intArrayOf(1, -1), intArrayOf(1, 1)
        )
        private val ROOK_DIRS = arrayOf(
            intArrayOf(-1, 0), intArrayOf(1, 0), intArrayOf(0, -1), intArrayOf(0, 1)
        )

        fun fromFen(fen: String): ChessBoard {
            val board = ChessBoard()
            board.loadFen(fen)
            return board
        }
    }

    init {
        loadFen(STARTING_FEN)
    }

    fun copy(): ChessBoard {
        val c = ChessBoard()
        squares.copyInto(c.squares)
        c.sideToMove = sideToMove
        c.castlingRights = castlingRights
        c.enPassantSquare = enPassantSquare
        c.halfMoveClock = halfMoveClock
        c.fullMoveNumber = fullMoveNumber
        c.whiteKingSq = whiteKingSq
        c.blackKingSq = blackKingSq
        c.zobristHash = zobristHash
        c.hashHistory.clear()
        c.hashHistory.addAll(hashHistory)
        c.undoStack.clear()
        return c
    }

    fun reset() {
        loadFen(STARTING_FEN)
    }

    fun loadFen(fen: String) {
        val parts = fen.trim().split(Regex("\\s+"))
        require(parts.size >= 4) { "Invalid FEN string: $fen" }

        squares.fill(Pieces.EMPTY)
        undoStack.clear()
        hashHistory.clear()

        val ranks = parts[0].split('/')
        require(ranks.size == 8) { "Invalid FEN ranks: $fen" }

        whiteKingSq = -1
        blackKingSq = -1

        for (rIdx in 0..7) {
            val rank = 7 - rIdx
            var file = 0
            for (ch in ranks[rIdx]) {
                if (ch.isDigit()) {
                    file += ch - '0'
                } else {
                    val piece = Pieces.fromFenChar(ch)
                    val sq = Squares.of(file, rank)
                    squares[sq] = piece
                    if (piece == Pieces.WHITE_KING) whiteKingSq = sq
                    if (piece == Pieces.BLACK_KING) blackKingSq = sq
                    file++
                }
            }
        }

        sideToMove = if (parts[1] == "b") Side.BLACK else Side.WHITE

        castlingRights = 0
        for (ch in parts[2]) {
            when (ch) {
                'K' -> castlingRights = castlingRights or CASTLE_WK
                'Q' -> castlingRights = castlingRights or CASTLE_WQ
                'k' -> castlingRights = castlingRights or CASTLE_BK
                'q' -> castlingRights = castlingRights or CASTLE_BQ
            }
        }

        enPassantSquare = if (parts[3] == "-") -1 else Squares.parse(parts[3]) ?: -1
        halfMoveClock = parts.getOrNull(4)?.toIntOrNull() ?: 0
        fullMoveNumber = parts.getOrNull(5)?.toIntOrNull() ?: 1

        zobristHash = computeFullHash()
        hashHistory.add(zobristHash)
    }

    fun toFen(): String {
        val sb = StringBuilder(80)
        for (rank in 7 downTo 0) {
            var empty = 0
            for (file in 0..7) {
                val piece = squares[Squares.of(file, rank)]
                if (piece == Pieces.EMPTY) {
                    empty++
                } else {
                    if (empty > 0) {
                        sb.append(empty)
                        empty = 0
                    }
                    sb.append(Pieces.toFenChar(piece))
                }
            }
            if (empty > 0) sb.append(empty)
            if (rank > 0) sb.append('/')
        }
        sb.append(if (sideToMove == Side.WHITE) " w " else " b ")
        if (castlingRights == 0) {
            sb.append('-')
        } else {
            if ((castlingRights and CASTLE_WK) != 0) sb.append('K')
            if ((castlingRights and CASTLE_WQ) != 0) sb.append('Q')
            if ((castlingRights and CASTLE_BK) != 0) sb.append('k')
            if ((castlingRights and CASTLE_BQ) != 0) sb.append('q')
        }
        sb.append(' ')
        sb.append(if (enPassantSquare == -1) "-" else Squares.name(enPassantSquare))
        sb.append(' ')
        sb.append(halfMoveClock)
        sb.append(' ')
        sb.append(fullMoveNumber)
        return sb.toString()
    }

    private fun computeFullHash(): Long {
        var h = 0L
        for (sq in 0 until 64) {
            val p = squares[sq]
            if (p != Pieces.EMPTY) h = h xor Zobrist.pieceSquare[p][sq]
        }
        h = h xor Zobrist.castling[castlingRights]
        if (enPassantSquare != -1) {
            h = h xor Zobrist.enPassantFile[Squares.fileOf(enPassantSquare)]
        }
        if (sideToMove == Side.BLACK) h = h xor Zobrist.sideToMove
        return h
    }

    fun pieceAt(sq: Int): Int = if (sq in 0..63) squares[sq] else Pieces.EMPTY

    fun kingSquare(side: Side): Int = if (side == Side.WHITE) whiteKingSq else blackKingSq

    fun isInCheck(side: Side = sideToMove): Boolean {
        val kSq = kingSquare(side)
        if (kSq !in 0..63) return false
        return isSquareAttacked(kSq, side.opposite())
    }

    fun isSquareAttacked(sq: Int, bySide: Side): Boolean {
        val file = Squares.fileOf(sq)
        val rank = Squares.rankOf(sq)

        // Pawn attacks
        val pawn = Pieces.make(bySide, PieceType.PAWN)
        val pawnRank = if (bySide == Side.WHITE) rank - 1 else rank + 1
        if (pawnRank in 0..7) {
            if (file > 0 && squares[Squares.of(file - 1, pawnRank)] == pawn) return true
            if (file < 7 && squares[Squares.of(file + 1, pawnRank)] == pawn) return true
        }

        // Knight attacks
        val knight = Pieces.make(bySide, PieceType.KNIGHT)
        for (d in KNIGHT_DELTAS) {
            val f = file + d[0]
            val r = rank + d[1]
            if (f in 0..7 && r in 0..7 && squares[Squares.of(f, r)] == knight) return true
        }

        // King attacks
        val king = Pieces.make(bySide, PieceType.KING)
        for (d in KING_DELTAS) {
            val f = file + d[0]
            val r = rank + d[1]
            if (f in 0..7 && r in 0..7 && squares[Squares.of(f, r)] == king) return true
        }

        // Bishop / Queen diagonals
        val bishop = Pieces.make(bySide, PieceType.BISHOP)
        val queen = Pieces.make(bySide, PieceType.QUEEN)
        for (d in BISHOP_DIRS) {
            var f = file + d[0]
            var r = rank + d[1]
            while (f in 0..7 && r in 0..7) {
                val p = squares[Squares.of(f, r)]
                if (p != Pieces.EMPTY) {
                    if (p == bishop || p == queen) return true
                    break
                }
                f += d[0]
                r += d[1]
            }
        }

        // Rook / Queen orthogonals
        val rook = Pieces.make(bySide, PieceType.ROOK)
        for (d in ROOK_DIRS) {
            var f = file + d[0]
            var r = rank + d[1]
            while (f in 0..7 && r in 0..7) {
                val p = squares[Squares.of(f, r)]
                if (p != Pieces.EMPTY) {
                    if (p == rook || p == queen) return true
                    break
                }
                f += d[0]
                r += d[1]
            }
        }

        return false
    }

    fun generateLegalMoves(capturesOnly: Boolean = false): List<ChessMove> {
        val pseudo = generatePseudoLegalMoves(capturesOnly)
        val side = sideToMove
        val legal = ArrayList<ChessMove>(pseudo.size)
        for (move in pseudo) {
            makeMove(move)
            if (!isInCheck(side)) {
                legal.add(move)
            }
            unmakeMove()
        }
        return legal
    }

    fun generatePseudoLegalMoves(capturesOnly: Boolean = false): List<ChessMove> {
        val moves = ArrayList<ChessMove>(48)
        val side = sideToMove
        val enemy = side.opposite()

        for (sq in 0 until 64) {
            val piece = squares[sq]
            if (piece == Pieces.EMPTY || Pieces.sideOf(piece) != side) continue
            val type = Pieces.typeOf(piece) ?: continue
            val file = Squares.fileOf(sq)
            val rank = Squares.rankOf(sq)

            when (type) {
                PieceType.PAWN -> {
                    val dir = if (side == Side.WHITE) 1 else -1
                    val startRank = if (side == Side.WHITE) 1 else 6
                    val promoRank = if (side == Side.WHITE) 7 else 0
                    val nextRank = rank + dir

                    // Forward pushes
                    if (!capturesOnly && nextRank in 0..7) {
                        val oneStep = Squares.of(file, nextRank)
                        if (squares[oneStep] == Pieces.EMPTY) {
                            if (nextRank == promoRank) {
                                moves.add(ChessMove(sq, oneStep, PieceType.QUEEN))
                                moves.add(ChessMove(sq, oneStep, PieceType.ROOK))
                                moves.add(ChessMove(sq, oneStep, PieceType.BISHOP))
                                moves.add(ChessMove(sq, oneStep, PieceType.KNIGHT))
                            } else {
                                moves.add(ChessMove(sq, oneStep))
                                if (rank == startRank) {
                                    val twoStep = Squares.of(file, rank + 2 * dir)
                                    if (squares[twoStep] == Pieces.EMPTY) {
                                        moves.add(ChessMove(sq, twoStep, flags = MoveFlags.DOUBLE_PAWN_PUSH))
                                    }
                                }
                            }
                        }
                    }

                    // Captures & en passant & promotions
                    if (nextRank in 0..7) {
                        for (df in intArrayOf(-1, 1)) {
                            val cf = file + df
                            if (cf !in 0..7) continue
                            val target = Squares.of(cf, nextRank)
                            val targetPiece = squares[target]
                            if (targetPiece != Pieces.EMPTY && Pieces.sideOf(targetPiece) == enemy) {
                                if (nextRank == promoRank) {
                                    moves.add(ChessMove(sq, target, PieceType.QUEEN, MoveFlags.CAPTURE))
                                    moves.add(ChessMove(sq, target, PieceType.ROOK, MoveFlags.CAPTURE))
                                    moves.add(ChessMove(sq, target, PieceType.BISHOP, MoveFlags.CAPTURE))
                                    moves.add(ChessMove(sq, target, PieceType.KNIGHT, MoveFlags.CAPTURE))
                                } else {
                                    moves.add(ChessMove(sq, target, flags = MoveFlags.CAPTURE))
                                }
                            } else if (target == enPassantSquare) {
                                moves.add(ChessMove(sq, target, flags = MoveFlags.CAPTURE or MoveFlags.EN_PASSANT))
                            }
                        }
                    }

                    // Also include quiet queen promotion in quiescence
                    if (capturesOnly && nextRank == promoRank) {
                        val oneStep = Squares.of(file, nextRank)
                        if (squares[oneStep] == Pieces.EMPTY) {
                            moves.add(ChessMove(sq, oneStep, PieceType.QUEEN))
                        }
                    }
                }

                PieceType.KNIGHT -> {
                    for (d in KNIGHT_DELTAS) {
                        val f = file + d[0]
                        val r = rank + d[1]
                        if (f !in 0..7 || r !in 0..7) continue
                        val target = Squares.of(f, r)
                        val tp = squares[target]
                        if (tp == Pieces.EMPTY) {
                            if (!capturesOnly) moves.add(ChessMove(sq, target))
                        } else if (Pieces.sideOf(tp) == enemy) {
                            moves.add(ChessMove(sq, target, flags = MoveFlags.CAPTURE))
                        }
                    }
                }

                PieceType.BISHOP -> addSlidingMoves(moves, sq, file, rank, BISHOP_DIRS, enemy, capturesOnly)
                PieceType.ROOK -> addSlidingMoves(moves, sq, file, rank, ROOK_DIRS, enemy, capturesOnly)
                PieceType.QUEEN -> {
                    addSlidingMoves(moves, sq, file, rank, BISHOP_DIRS, enemy, capturesOnly)
                    addSlidingMoves(moves, sq, file, rank, ROOK_DIRS, enemy, capturesOnly)
                }

                PieceType.KING -> {
                    for (d in KING_DELTAS) {
                        val f = file + d[0]
                        val r = rank + d[1]
                        if (f !in 0..7 || r !in 0..7) continue
                        val target = Squares.of(f, r)
                        val tp = squares[target]
                        if (tp == Pieces.EMPTY) {
                            if (!capturesOnly) moves.add(ChessMove(sq, target))
                        } else if (Pieces.sideOf(tp) == enemy) {
                            moves.add(ChessMove(sq, target, flags = MoveFlags.CAPTURE))
                        }
                    }
                    if (!capturesOnly) {
                        addCastlingMoves(moves, side)
                    }
                }
            }
        }

        return moves
    }

    private fun addSlidingMoves(
        moves: MutableList<ChessMove>,
        from: Int,
        file: Int,
        rank: Int,
        dirs: Array<IntArray>,
        enemy: Side,
        capturesOnly: Boolean
    ) {
        for (d in dirs) {
            var f = file + d[0]
            var r = rank + d[1]
            while (f in 0..7 && r in 0..7) {
                val target = Squares.of(f, r)
                val tp = squares[target]
                if (tp == Pieces.EMPTY) {
                    if (!capturesOnly) moves.add(ChessMove(from, target))
                } else {
                    if (Pieces.sideOf(tp) == enemy) {
                        moves.add(ChessMove(from, target, flags = MoveFlags.CAPTURE))
                    }
                    break
                }
                f += d[0]
                r += d[1]
            }
        }
    }

    private fun addCastlingMoves(moves: MutableList<ChessMove>, side: Side) {
        val enemy = side.opposite()
        if (side == Side.WHITE) {
            if (whiteKingSq != 4 || isSquareAttacked(4, enemy)) return
            if ((castlingRights and CASTLE_WK) != 0 &&
                squares[5] == Pieces.EMPTY &&
                squares[6] == Pieces.EMPTY &&
                squares[7] == Pieces.WHITE_ROOK &&
                !isSquareAttacked(5, enemy) &&
                !isSquareAttacked(6, enemy)
            ) {
                moves.add(ChessMove(4, 6, flags = MoveFlags.CASTLE_KING))
            }
            if ((castlingRights and CASTLE_WQ) != 0 &&
                squares[3] == Pieces.EMPTY &&
                squares[2] == Pieces.EMPTY &&
                squares[1] == Pieces.EMPTY &&
                squares[0] == Pieces.WHITE_ROOK &&
                !isSquareAttacked(3, enemy) &&
                !isSquareAttacked(2, enemy)
            ) {
                moves.add(ChessMove(4, 2, flags = MoveFlags.CASTLE_QUEEN))
            }
        } else {
            if (blackKingSq != 60 || isSquareAttacked(60, enemy)) return
            if ((castlingRights and CASTLE_BK) != 0 &&
                squares[61] == Pieces.EMPTY &&
                squares[62] == Pieces.EMPTY &&
                squares[63] == Pieces.BLACK_ROOK &&
                !isSquareAttacked(61, enemy) &&
                !isSquareAttacked(62, enemy)
            ) {
                moves.add(ChessMove(60, 62, flags = MoveFlags.CASTLE_KING))
            }
            if ((castlingRights and CASTLE_BQ) != 0 &&
                squares[59] == Pieces.EMPTY &&
                squares[58] == Pieces.EMPTY &&
                squares[57] == Pieces.EMPTY &&
                squares[56] == Pieces.BLACK_ROOK &&
                !isSquareAttacked(59, enemy) &&
                !isSquareAttacked(58, enemy)
            ) {
                moves.add(ChessMove(60, 58, flags = MoveFlags.CASTLE_QUEEN))
            }
        }
    }

    fun makeMove(move: ChessMove) {
        val movedPiece = squares[move.from]
        val capturedPiece = if (move.isEnPassant) {
            val capSq = if (sideToMove == Side.WHITE) move.to - 8 else move.to + 8
            squares[capSq]
        } else {
            squares[move.to]
        }

        val prevCastling = castlingRights
        val prevEp = enPassantSquare
        val prevHalf = halfMoveClock
        val prevHash = zobristHash

        undoStack.add(
            UndoRecord(move, movedPiece, capturedPiece, prevCastling, prevEp, prevHalf, prevHash)
        )

        var h = zobristHash
        // Clear old ep hash
        if (enPassantSquare != -1) {
            h = h xor Zobrist.enPassantFile[Squares.fileOf(enPassantSquare)]
        }
        // Clear old castling hash
        h = h xor Zobrist.castling[castlingRights]

        // Remove moving piece from origin
        h = h xor Zobrist.pieceSquare[movedPiece][move.from]
        squares[move.from] = Pieces.EMPTY

        // Remove captured piece
        if (move.isEnPassant) {
            val capSq = if (sideToMove == Side.WHITE) move.to - 8 else move.to + 8
            h = h xor Zobrist.pieceSquare[capturedPiece][capSq]
            squares[capSq] = Pieces.EMPTY
        } else if (capturedPiece != Pieces.EMPTY) {
            h = h xor Zobrist.pieceSquare[capturedPiece][move.to]
        }

        // Place destination piece (possibly promoted)
        val placedPiece = if (move.promotion != null) {
            Pieces.make(sideToMove, move.promotion)
        } else {
            movedPiece
        }
        squares[move.to] = placedPiece
        h = h xor Zobrist.pieceSquare[placedPiece][move.to]

        // Move rook for castling
        if (move.isCastleKing) {
            val rookFrom = if (sideToMove == Side.WHITE) 7 else 63
            val rookTo = if (sideToMove == Side.WHITE) 5 else 61
            val rook = squares[rookFrom]
            squares[rookFrom] = Pieces.EMPTY
            squares[rookTo] = rook
            h = h xor Zobrist.pieceSquare[rook][rookFrom]
            h = h xor Zobrist.pieceSquare[rook][rookTo]
        } else if (move.isCastleQueen) {
            val rookFrom = if (sideToMove == Side.WHITE) 0 else 56
            val rookTo = if (sideToMove == Side.WHITE) 3 else 59
            val rook = squares[rookFrom]
            squares[rookFrom] = Pieces.EMPTY
            squares[rookTo] = rook
            h = h xor Zobrist.pieceSquare[rook][rookFrom]
            h = h xor Zobrist.pieceSquare[rook][rookTo]
        }

        // Update king squares
        if (movedPiece == Pieces.WHITE_KING) whiteKingSq = move.to
        else if (movedPiece == Pieces.BLACK_KING) blackKingSq = move.to

        // Update castling rights
        if (castlingRights != 0) {
            castlingRights = when (move.from) {
                4 -> castlingRights and (CASTLE_WK or CASTLE_WQ).inv()
                60 -> castlingRights and (CASTLE_BK or CASTLE_BQ).inv()
                0 -> castlingRights and CASTLE_WQ.inv()
                7 -> castlingRights and CASTLE_WK.inv()
                56 -> castlingRights and CASTLE_BQ.inv()
                63 -> castlingRights and CASTLE_BK.inv()
                else -> castlingRights
            }
            castlingRights = when (move.to) {
                0 -> castlingRights and CASTLE_WQ.inv()
                7 -> castlingRights and CASTLE_WK.inv()
                56 -> castlingRights and CASTLE_BQ.inv()
                63 -> castlingRights and CASTLE_BK.inv()
                else -> castlingRights
            }
        }

        // Update en passant target
        enPassantSquare = if (move.isDoublePush) {
            if (sideToMove == Side.WHITE) move.from + 8 else move.from - 8
        } else {
            -1
        }

        if (enPassantSquare != -1) {
            h = h xor Zobrist.enPassantFile[Squares.fileOf(enPassantSquare)]
        }
        h = h xor Zobrist.castling[castlingRights]

        // Halfmove & fullmove clocks
        val isPawnMove = movedPiece == Pieces.WHITE_PAWN || movedPiece == Pieces.BLACK_PAWN
        halfMoveClock = if (isPawnMove || capturedPiece != Pieces.EMPTY) 0 else halfMoveClock + 1
        if (sideToMove == Side.BLACK) fullMoveNumber++

        // Toggle side
        sideToMove = sideToMove.opposite()
        h = h xor Zobrist.sideToMove

        zobristHash = h
        hashHistory.add(h)
    }

    fun unmakeMove() {
        val rec = undoStack.removeAt(undoStack.lastIndex)
        hashHistory.removeAt(hashHistory.lastIndex)

        sideToMove = sideToMove.opposite()
        if (sideToMove == Side.BLACK) fullMoveNumber--

        val move = rec.move
        squares[move.from] = rec.movedPiece

        if (move.isEnPassant) {
            squares[move.to] = Pieces.EMPTY
            val capSq = if (sideToMove == Side.WHITE) move.to - 8 else move.to + 8
            squares[capSq] = rec.capturedPiece
        } else {
            squares[move.to] = rec.capturedPiece
        }

        if (move.isCastleKing) {
            val rookFrom = if (sideToMove == Side.WHITE) 7 else 63
            val rookTo = if (sideToMove == Side.WHITE) 5 else 61
            squares[rookFrom] = squares[rookTo]
            squares[rookTo] = Pieces.EMPTY
        } else if (move.isCastleQueen) {
            val rookFrom = if (sideToMove == Side.WHITE) 0 else 56
            val rookTo = if (sideToMove == Side.WHITE) 3 else 59
            squares[rookFrom] = squares[rookTo]
            squares[rookTo] = Pieces.EMPTY
        }

        if (rec.movedPiece == Pieces.WHITE_KING) whiteKingSq = move.from
        else if (rec.movedPiece == Pieces.BLACK_KING) blackKingSq = move.from

        castlingRights = rec.prevCastling
        enPassantSquare = rec.prevEnPassant
        halfMoveClock = rec.prevHalfMove
        zobristHash = rec.prevHash
    }

    /** Null move for pruning inside alpha-beta search. Caller must ensure not in check. */
    fun makeNullMove(): Int {
        val prevEp = enPassantSquare
        if (enPassantSquare != -1) {
            zobristHash = zobristHash xor Zobrist.enPassantFile[Squares.fileOf(enPassantSquare)]
            enPassantSquare = -1
        }
        sideToMove = sideToMove.opposite()
        zobristHash = zobristHash xor Zobrist.sideToMove
        return prevEp
    }

    fun unmakeNullMove(prevEp: Int) {
        sideToMove = sideToMove.opposite()
        zobristHash = zobristHash xor Zobrist.sideToMove
        enPassantSquare = prevEp
        if (prevEp != -1) {
            zobristHash = zobristHash xor Zobrist.enPassantFile[Squares.fileOf(prevEp)]
        }
    }

    fun findLegalMove(from: Int, to: Int, promotion: PieceType? = null): ChessMove? {
        val legal = generateLegalMoves()
        return legal.firstOrNull {
            it.from == from && it.to == to && (promotion == null || it.promotion == promotion)
        }
    }

    fun findLegalMoveByUci(uci: String): ChessMove? {
        val (from, to, promo) = ChessMove.fromUciCoords(uci) ?: return null
        return findLegalMove(from, to, promo)
    }

    fun computeResult(): GameResult {
        val legal = generateLegalMoves()
        if (legal.isEmpty()) {
            return if (isInCheck(sideToMove)) {
                if (sideToMove == Side.WHITE) GameResult.BlackWinsCheckmate else GameResult.WhiteWinsCheckmate
            } else {
                GameResult.DrawStalemate
            }
        }
        if (halfMoveClock >= 100) return GameResult.DrawFiftyMove
        if (isThreefoldRepetition()) return GameResult.DrawRepetition
        if (isInsufficientMaterial()) return GameResult.DrawInsufficientMaterial
        return GameResult.Ongoing
    }

    fun isThreefoldRepetition(): Boolean {
        val current = zobristHash
        var count = 0
        for (i in hashHistory.lastIndex downTo 0) {
            if (hashHistory[i] == current) {
                count++
                if (count >= 3) return true
            }
        }
        return false
    }

    fun isInsufficientMaterial(): Boolean {
        var whiteBishops = 0
        var blackBishops = 0
        var whiteKnights = 0
        var blackKnights = 0
        var whiteBishopColor = -1
        var blackBishopColor = -1

        for (sq in 0 until 64) {
            val p = squares[sq]
            if (p == Pieces.EMPTY) continue
            when (p) {
                Pieces.WHITE_PAWN, Pieces.BLACK_PAWN,
                Pieces.WHITE_ROOK, Pieces.BLACK_ROOK,
                Pieces.WHITE_QUEEN, Pieces.BLACK_QUEEN -> return false
                Pieces.WHITE_KNIGHT -> whiteKnights++
                Pieces.BLACK_KNIGHT -> blackKnights++
                Pieces.WHITE_BISHOP -> {
                    whiteBishops++
                    whiteBishopColor = (Squares.fileOf(sq) + Squares.rankOf(sq)) and 1
                }
                Pieces.BLACK_BISHOP -> {
                    blackBishops++
                    blackBishopColor = (Squares.fileOf(sq) + Squares.rankOf(sq)) and 1
                }
            }
        }

        val totalMinors = whiteBishops + blackBishops + whiteKnights + blackKnights
        if (totalMinors <= 1) return true
        if (totalMinors == 2 && whiteBishops == 1 && blackBishops == 1 && whiteBishopColor == blackBishopColor) {
            return true
        }
        return false
    }

    fun hasNonPawnMaterial(side: Side): Boolean {
        for (sq in 0 until 64) {
            val p = squares[sq]
            if (p == Pieces.EMPTY || Pieces.sideOf(p) != side) continue
            val t = Pieces.typeOf(p)
            if (t == PieceType.KNIGHT || t == PieceType.BISHOP || t == PieceType.ROOK || t == PieceType.QUEEN) {
                return true
            }
        }
        return false
    }

    /** Formats a legal move in Standard Algebraic Notation (SAN) BEFORE making it. */
    fun moveToSan(move: ChessMove): String {
        if (move.isCastleKing) {
            return withCheckSuffix(move, "O-O")
        }
        if (move.isCastleQueen) {
            return withCheckSuffix(move, "O-O-O")
        }

        val piece = squares[move.from]
        val type = Pieces.typeOf(piece) ?: return move.toUci()
        val sb = StringBuilder(8)

        if (type == PieceType.PAWN) {
            if (move.isCapture) {
                sb.append('a' + Squares.fileOf(move.from))
                sb.append('x')
            }
            sb.append(Squares.name(move.to))
            if (move.promotion != null) {
                sb.append('=')
                sb.append(move.promotion.letter)
            }
        } else {
            sb.append(type.letter)
            val legal = generateLegalMoves()
            val ambiguous = legal.filter {
                it.from != move.from && it.to == move.to && squares[it.from] == piece
            }
            if (ambiguous.isNotEmpty()) {
                val sameFile = ambiguous.any { Squares.fileOf(it.from) == Squares.fileOf(move.from) }
                val sameRank = ambiguous.any { Squares.rankOf(it.from) == Squares.rankOf(move.from) }
                if (!sameFile) {
                    sb.append('a' + Squares.fileOf(move.from))
                } else if (!sameRank) {
                    sb.append(Squares.rankOf(move.from) + 1)
                } else {
                    sb.append(Squares.name(move.from))
                }
            }
            if (move.isCapture) sb.append('x')
            sb.append(Squares.name(move.to))
        }

        return withCheckSuffix(move, sb.toString())
    }

    private fun withCheckSuffix(move: ChessMove, base: String): String {
        makeMove(move)
        val inCheck = isInCheck(sideToMove)
        val hasLegal = if (inCheck) generateLegalMoves().isNotEmpty() else true
        unmakeMove()
        return when {
            inCheck && !hasLegal -> "$base#"
            inCheck -> "$base+"
            else -> base
        }
    }

    fun calculateMaterial(): MaterialBreakdown {
        val whiteCounts = IntArray(6)
        val blackCounts = IntArray(6)
        for (sq in 0 until 64) {
            val p = squares[sq]
            if (p == Pieces.EMPTY) continue
            val tIdx = Pieces.typeIndex(p)
            if (Pieces.isWhite(p)) whiteCounts[tIdx]++ else blackCounts[tIdx]++
        }
        val initial = intArrayOf(8, 2, 2, 2, 1, 1)
        val whiteCaptured = mutableListOf<PieceType>()
        val blackCaptured = mutableListOf<PieceType>()

        val displayOrder = listOf(
            PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT, PieceType.PAWN
        )
        for (t in displayOrder) {
            val missingBlack = (initial[t.index] - blackCounts[t.index]).coerceAtLeast(0)
            repeat(missingBlack) { whiteCaptured.add(t) }
            val missingWhite = (initial[t.index] - whiteCounts[t.index]).coerceAtLeast(0)
            repeat(missingWhite) { blackCaptured.add(t) }
        }

        var whiteMat = 0
        var blackMat = 0
        for (t in displayOrder) {
            whiteMat += whiteCounts[t.index] * t.materialValue
            blackMat += blackCounts[t.index] * t.materialValue
        }
        return MaterialBreakdown(
            whiteCaptured = whiteCaptured,
            blackCaptured = blackCaptured,
            advantageWhite = whiteMat - blackMat
        )
    }

    fun buildPgn(
        sanMoves: List<String>,
        result: GameResult,
        whiteName: String = "Player",
        blackName: String = "ChessLab Engine",
        date: String = java.text.SimpleDateFormat("yyyy.MM.dd", java.util.Locale.US)
            .format(java.util.Date())
    ): String {
        val sb = StringBuilder()
        sb.appendLine("[Event \"ChessLab Offline Game\"]")
        sb.appendLine("[Site \"Local Device\"]")
        sb.appendLine("[Date \"$date\"]")
        sb.appendLine("[White \"$whiteName\"]")
        sb.appendLine("[Black \"$blackName\"]")
        sb.appendLine("[Result \"${result.pgnToken}\"]")
        sb.appendLine()
        val movesText = StringBuilder()
        for (i in sanMoves.indices) {
            if (i % 2 == 0) {
                movesText.append("${i / 2 + 1}. ")
            }
            movesText.append(sanMoves[i]).append(' ')
        }
        movesText.append(result.pgnToken)
        sb.append(movesText.toString().trim())
        return sb.toString()
    }
}

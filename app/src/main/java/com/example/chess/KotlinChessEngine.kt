package com.example.chess

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pure 100% Kotlin offline chess engine.
 * Features:
 * - Iterative deepening Negamax with Alpha-Beta & Principal Variation Search (PVS)
 * - Zobrist-keyed Transposition Table (fixed primitive arrays, zero GC churn)
 * - Quiescence search (captures & promotions)
 * - MVV-LVA, Killer move slots, and History heuristic move ordering
 * - Check extension & conservative Null-Move pruning
 * - Built-in Opening Book & Elo-scaled Skill presets
 * - Move-by-move post-game review & accuracy scoring
 */
class KotlinChessEngine {
    companion object {
        private const val INF = 30000
        private const val MATE_SCORE = 29000
        private const val MATE_THRESHOLD = 28000
        private const val MAX_PLY = 64

        // Power-of-two transposition table (~131K entries ~ 3 MB RAM)
        private const val TT_SIZE = 1 shl 17
        private const val TT_MASK = TT_SIZE - 1

        private const val FLAG_NONE = 0
        private const val FLAG_EXACT = 1
        private const val FLAG_LOWER = 2
        private const val FLAG_UPPER = 3

        fun matePliesFromScore(score: Int, sideToMove: Side): Int? {
            if (abs(score) < MATE_THRESHOLD) return null
            val plies = MATE_SCORE - abs(score)
            val fullMoves = ((plies + 1) / 2).coerceAtLeast(1)
            val sideIsMating = score > 0
            val whiteIsMating = if (sideToMove == Side.WHITE) sideIsMating else !sideIsMating
            return if (whiteIsMating) fullMoves else -fullMoves
        }
    }

    private val mutex = Mutex()

    // Primitive transposition table arrays
    private val ttKey = LongArray(TT_SIZE)
    private val ttScore = IntArray(TT_SIZE)
    private val ttDepth = ByteArray(TT_SIZE)
    private val ttFlag = ByteArray(TT_SIZE)
    private val ttMoveFrom = ByteArray(TT_SIZE)
    private val ttMoveTo = ByteArray(TT_SIZE)
    private val ttMovePromo = ByteArray(TT_SIZE)

    private val killerFrom = Array(MAX_PLY) { IntArray(2) { -1 } }
    private val killerTo = Array(MAX_PLY) { IntArray(2) { -1 } }
    private val history = Array(64) { IntArray(64) }

    @Volatile
    private var stopRequested = false
    private var deadlineMs = Long.MAX_VALUE
    private var nodeCount = 0L

    fun requestStop() {
        stopRequested = true
    }

    fun clearTables() {
        ttKey.fill(0L)
        ttFlag.fill(0)
        for (p in 0 until MAX_PLY) {
            killerFrom[p].fill(-1)
            killerTo[p].fill(-1)
        }
        for (sq in 0 until 64) history[sq].fill(0)
    }

    suspend fun analyze(
        fen: String,
        maxDepth: Int = 5,
        timeLimitMs: Int = 700,
        uciHistory: List<String> = emptyList(),
        useOpeningBook: Boolean = false
    ): EngineEvaluation = mutex.withLock {
        withContext(Dispatchers.Default) {
            val board = ChessBoard.fromFen(fen)
            val legalMoves = board.generateLegalMoves()
            if (legalMoves.isEmpty()) {
                val inCheck = board.isInCheck(board.sideToMove)
                val cp = if (inCheck) {
                    if (board.sideToMove == Side.WHITE) -MATE_SCORE else MATE_SCORE
                } else 0
                return@withContext EngineEvaluation(
                    scoreCp = cp,
                    mateIn = if (inCheck) (if (board.sideToMove == Side.WHITE) -1 else 1) else null,
                    depth = 0,
                    nodes = 0,
                    pvUci = emptyList(),
                    bestMoveUci = null,
                    engineSource = "Kotlin Engine"
                )
            }

            if (useOpeningBook) {
                val bookUci = OpeningBook.pickBookMove(uciHistory)
                if (bookUci != null && legalMoves.any { it.toUci() == bookUci }) {
                    val eval = ChessEvaluator.evaluate(board)
                    val whiteCp = if (board.sideToMove == Side.WHITE) eval else -eval
                    return@withContext EngineEvaluation(
                        scoreCp = whiteCp,
                        depth = 1,
                        nodes = 1,
                        pvUci = listOf(bookUci),
                        bestMoveUci = bookUci,
                        engineSource = "Opening Book"
                    )
                }
            }

            searchInternal(board, legalMoves, maxDepth, timeLimitMs, randomnessCp = 0)
        }
    }

    suspend fun chooseAiMove(
        fen: String,
        uciHistory: List<String>,
        preset: AiPreset
    ): Pair<ChessMove?, EngineEvaluation> = mutex.withLock {
        withContext(Dispatchers.Default) {
            val board = ChessBoard.fromFen(fen)
            val legalMoves = board.generateLegalMoves()
            if (legalMoves.isEmpty()) {
                return@withContext null to EngineEvaluation(0, engineSource = "Kotlin Engine")
            }

            // Use opening book for natural varied openings
            if (preset.level >= 2 && uciHistory.size <= 8) {
                val bookUci = OpeningBook.pickBookMove(uciHistory)
                val bookMove = bookUci?.let { u -> legalMoves.firstOrNull { it.toUci() == u } }
                if (bookMove != null) {
                    val eval = ChessEvaluator.evaluate(board)
                    val whiteCp = if (board.sideToMove == Side.WHITE) eval else -eval
                    return@withContext bookMove to EngineEvaluation(
                        scoreCp = whiteCp,
                        depth = 1,
                        nodes = 1,
                        pvUci = listOf(bookMove.toUci()),
                        bestMoveUci = bookMove.toUci(),
                        engineSource = "Kotlin Engine (Book)"
                    )
                }
            }

            val result = searchInternal(
                board = board,
                legalMoves = legalMoves,
                maxDepth = preset.maxDepth,
                timeLimitMs = preset.maxTimeMs,
                randomnessCp = preset.randomnessCp
            )
            val chosen = result.bestMoveUci?.let { uci -> legalMoves.firstOrNull { it.toUci() == uci } }
                ?: legalMoves.first()
            chosen to result
        }
    }

    private fun searchInternal(
        board: ChessBoard,
        legalMoves: List<ChessMove>,
        maxDepth: Int,
        timeLimitMs: Int,
        randomnessCp: Int
    ): EngineEvaluation {
        stopRequested = false
        nodeCount = 0L
        deadlineMs = System.currentTimeMillis() + timeLimitMs.coerceAtLeast(50)

        for (p in 0 until MAX_PLY) {
            killerFrom[p].fill(-1)
            killerTo[p].fill(-1)
        }
        // Decay history instead of hard clearing so iterative knowledge carries over
        for (sq in 0 until 64) {
            val row = history[sq]
            for (t in 0 until 64) row[t] = row[t] ushr 1
        }

        var bestMove = legalMoves.first()
        var bestScoreSide = ChessEvaluator.evaluate(board)
        var completedDepth = 0
        var bestPv = listOf(bestMove.toUci())
        var rootScores: List<Pair<ChessMove, Int>> = emptyList()

        for (depth in 1..maxDepth.coerceIn(1, 10)) {
            val scoredMoves = ArrayList<Pair<ChessMove, Int>>(legalMoves.size)
            val ordered = orderMoves(board, legalMoves, 0, bestMove)

            var alpha = -INF
            val beta = INF
            var localBestMove = ordered.first()
            var localBestScore = -INF

            for (i in ordered.indices) {
                val move = ordered[i]
                board.makeMove(move)
                val score = if (i == 0) {
                    -negamax(board, depth - 1, -beta, -alpha, 1, allowNull = true)
                } else {
                    var s = -negamax(board, depth - 1, -alpha - 1, -alpha, 1, allowNull = true)
                    if (s > alpha && !stopRequested) {
                        s = -negamax(board, depth - 1, -beta, -alpha, 1, allowNull = true)
                    }
                    s
                }
                board.unmakeMove()

                if (stopRequested) break

                scoredMoves.add(move to score)
                if (score > localBestScore) {
                    localBestScore = score
                    localBestMove = move
                }
                if (score > alpha) {
                    alpha = score
                }
            }

            if (stopRequested && depth > 1) break

            bestMove = localBestMove
            bestScoreSide = localBestScore
            completedDepth = depth
            rootScores = scoredMoves.sortedByDescending { it.second }
            storeTT(board.zobristHash, depth, bestScoreSide, FLAG_EXACT, bestMove)
            bestPv = extractPv(board, maxLen = 8).ifEmpty { listOf(bestMove.toUci()) }

            if (abs(bestScoreSide) >= MATE_THRESHOLD) break
            if (System.currentTimeMillis() >= deadlineMs) break
        }

        // Optional controlled Elo randomness for lower AI levels
        var selectedMove = bestMove
        if (randomnessCp > 0 && rootScores.size > 1) {
            val topScore = rootScores.first().second
            val window = rootScores.filter { topScore - it.second <= randomnessCp }
            if (window.size > 1) {
                selectedMove = window[Random.nextInt(window.size)].first
            }
        }

        val whiteCp = if (board.sideToMove == Side.WHITE) bestScoreSide else -bestScoreSide
        val mateIn = matePliesFromScore(bestScoreSide, board.sideToMove)

        return EngineEvaluation(
            scoreCp = whiteCp.coerceIn(-MATE_SCORE, MATE_SCORE),
            mateIn = mateIn,
            depth = completedDepth,
            nodes = nodeCount,
            pvUci = if (selectedMove == bestMove) bestPv else listOf(selectedMove.toUci()),
            bestMoveUci = selectedMove.toUci(),
            engineSource = "Kotlin Engine"
        )
    }

    private fun negamax(
        board: ChessBoard,
        depthInput: Int,
        alphaInput: Int,
        beta: Int,
        ply: Int,
        allowNull: Boolean
    ): Int {
        nodeCount++
        if ((nodeCount and 2047L) == 0L && System.currentTimeMillis() >= deadlineMs) {
            stopRequested = true
            return 0
        }
        if (stopRequested) return 0

        if (ply >= MAX_PLY - 1) return ChessEvaluator.evaluate(board)

        // Draw checks
        if (board.halfMoveClock >= 100 || board.isThreefoldRepetition() || board.isInsufficientMaterial()) {
            return 0
        }

        val inCheck = board.isInCheck(board.sideToMove)
        val depth = if (inCheck) depthInput + 1 else depthInput

        if (depth <= 0) {
            return quiescence(board, alphaInput, beta, ply)
        }

        var alpha = alphaInput
        val origAlpha = alpha
        val hash = board.zobristHash
        val ttIdx = (hash and TT_MASK.toLong()).toInt()
        var ttHint: ChessMove? = null

        if (ttKey[ttIdx] == hash) {
            val savedDepth = ttDepth[ttIdx].toInt()
            val savedFlag = ttFlag[ttIdx].toInt()
            val rawScore = ttScore[ttIdx]
            val adjScore = when {
                rawScore > MATE_THRESHOLD -> rawScore - ply
                rawScore < -MATE_THRESHOLD -> rawScore + ply
                else -> rawScore
            }
            if (savedDepth >= depth) {
                when (savedFlag) {
                    FLAG_EXACT -> return adjScore
                    FLAG_LOWER -> if (adjScore >= beta) return adjScore
                    FLAG_UPPER -> if (adjScore <= alpha) return adjScore
                }
            }
            val mf = ttMoveFrom[ttIdx].toInt() and 0xFF
            val mt = ttMoveTo[ttIdx].toInt() and 0xFF
            val mp = ttMovePromo[ttIdx].toInt()
            if (mf in 0..63 && mt in 0..63 && mf != mt) {
                val promoType = if (mp >= 0) PieceType.fromIndex(mp) else null
                ttHint = ChessMove(mf, mt, promoType)
            }
        }

        // Null-move pruning (skip in check or pawn endgames)
        if (allowNull && !inCheck && depth >= 3 && board.hasNonPawnMaterial(board.sideToMove)) {
            val prevEp = board.makeNullMove()
            val reduction = if (depth >= 6) 3 else 2
            val nullScore = -negamax(board, depth - 1 - reduction, -beta, -beta + 1, ply + 1, allowNull = false)
            board.unmakeNullMove(prevEp)
            if (stopRequested) return 0
            if (nullScore >= beta && nullScore < MATE_THRESHOLD) {
                return beta
            }
        }

        val legalMoves = board.generateLegalMoves()
        if (legalMoves.isEmpty()) {
            return if (inCheck) -MATE_SCORE + ply else 0
        }

        val ordered = orderMoves(board, legalMoves, ply, ttHint)
        var bestScore = -INF
        var bestMove: ChessMove? = null

        for (i in ordered.indices) {
            val move = ordered[i]
            board.makeMove(move)
            val score = if (i == 0) {
                -negamax(board, depth - 1, -beta, -alpha, ply + 1, allowNull = true)
            } else {
                var s = -negamax(board, depth - 1, -alpha - 1, -alpha, ply + 1, allowNull = true)
                if (s > alpha && s < beta && !stopRequested) {
                    s = -negamax(board, depth - 1, -beta, -alpha, ply + 1, allowNull = true)
                }
                s
            }
            board.unmakeMove()

            if (stopRequested) return 0

            if (score > bestScore) {
                bestScore = score
                bestMove = move
            }
            if (score > alpha) {
                alpha = score
            }
            if (alpha >= beta) {
                if (!move.isCapture && !move.isPromotion && ply < MAX_PLY) {
                    if (killerFrom[ply][0] != move.from || killerTo[ply][0] != move.to) {
                        killerFrom[ply][1] = killerFrom[ply][0]
                        killerTo[ply][1] = killerTo[ply][0]
                        killerFrom[ply][0] = move.from
                        killerTo[ply][0] = move.to
                    }
                    history[move.from][move.to] = (history[move.from][move.to] + depth * depth).coerceAtMost(20000)
                }
                break
            }
        }

        val flag = when {
            bestScore <= origAlpha -> FLAG_UPPER
            bestScore >= beta -> FLAG_LOWER
            else -> FLAG_EXACT
        }
        val storedScore = when {
            bestScore > MATE_THRESHOLD -> bestScore + ply
            bestScore < -MATE_THRESHOLD -> bestScore - ply
            else -> bestScore
        }
        storeTT(hash, depth, storedScore, flag, bestMove)
        return bestScore
    }

    private fun quiescence(board: ChessBoard, alphaInput: Int, beta: Int, ply: Int): Int {
        nodeCount++
        if ((nodeCount and 2047L) == 0L && System.currentTimeMillis() >= deadlineMs) {
            stopRequested = true
            return 0
        }
        if (stopRequested) return 0

        val standPat = ChessEvaluator.evaluate(board)
        if (ply >= MAX_PLY - 1) return standPat
        if (standPat >= beta) return beta

        var alpha = if (standPat > alphaInput) standPat else alphaInput
        val tacticalMoves = board.generateLegalMoves(capturesOnly = true)
        if (tacticalMoves.isEmpty()) return standPat

        val ordered = tacticalMoves.sortedByDescending { move ->
            val capScore = if (move.isCapture) ChessEvaluator.mvvLva(board, move) else 0
            val promoBonus = if (move.isPromotion) 8000 else 0
            capScore + promoBonus
        }

        for (move in ordered) {
            board.makeMove(move)
            val score = -quiescence(board, -beta, -alpha, ply + 1)
            board.unmakeMove()
            if (stopRequested) return 0
            if (score >= beta) return beta
            if (score > alpha) alpha = score
        }

        return alpha
    }

    private fun orderMoves(
        board: ChessBoard,
        moves: List<ChessMove>,
        ply: Int,
        ttHint: ChessMove?
    ): List<ChessMove> {
        val k0f = if (ply < MAX_PLY) killerFrom[ply][0] else -1
        val k0t = if (ply < MAX_PLY) killerTo[ply][0] else -1
        val k1f = if (ply < MAX_PLY) killerFrom[ply][1] else -1
        val k1t = if (ply < MAX_PLY) killerTo[ply][1] else -1

        return moves.sortedByDescending { m ->
            when {
                ttHint != null && m.from == ttHint.from && m.to == ttHint.to && m.promotion == ttHint.promotion -> 1000000
                m.isCapture -> 100000 + ChessEvaluator.mvvLva(board, m)
                m.isPromotion -> 90000 + ((m.promotion?.materialValue ?: 0) * 100)
                m.from == k0f && m.to == k0t -> 80000
                m.from == k1f && m.to == k1t -> 70000
                m.isCastle -> 5000
                else -> history[m.from][m.to]
            }
        }
    }

    private fun storeTT(hash: Long, depth: Int, score: Int, flag: Int, bestMove: ChessMove?) {
        val idx = (hash and TT_MASK.toLong()).toInt()
        if (ttKey[idx] == hash && ttDepth[idx].toInt() > depth && flag != FLAG_EXACT) return
        ttKey[idx] = hash
        ttDepth[idx] = depth.coerceIn(0, 127).toByte()
        ttScore[idx] = score
        ttFlag[idx] = flag.toByte()
        if (bestMove != null) {
            ttMoveFrom[idx] = bestMove.from.toByte()
            ttMoveTo[idx] = bestMove.to.toByte()
            ttMovePromo[idx] = (bestMove.promotion?.index ?: -1).toByte()
        } else {
            ttMoveFrom[idx] = -1
            ttMoveTo[idx] = -1
            ttMovePromo[idx] = -1
        }
    }

    private fun extractPv(rootBoard: ChessBoard, maxLen: Int): List<String> {
        val copy = rootBoard.copy()
        val pv = ArrayList<String>(maxLen)
        val seen = HashSet<Long>()
        repeat(maxLen) {
            if (!seen.add(copy.zobristHash)) return pv
            val idx = (copy.zobristHash and TT_MASK.toLong()).toInt()
            if (ttKey[idx] != copy.zobristHash) return pv
            val mf = ttMoveFrom[idx].toInt() and 0xFF
            val mt = ttMoveTo[idx].toInt() and 0xFF
            val mp = ttMovePromo[idx].toInt()
            if (mf !in 0..63 || mt !in 0..63 || mf == mt) return pv
            val promo = if (mp >= 0) PieceType.fromIndex(mp) else null
            val legal = copy.findLegalMove(mf, mt, promo) ?: return pv
            pv.add(legal.toUci())
            copy.makeMove(legal)
        }
        return pv
    }

    /**
     * Runs a complete offline game review over all played moves,
     * computing centipawn loss, move classifications, eval chart series, and accuracy %.
     */
    suspend fun reviewGame(
        uciMoves: List<String>,
        sanMoves: List<String>,
        depth: Int = 3,
        perMoveMs: Int = 120
    ): GameReviewSummary = withContext(Dispatchers.Default) {
        val board = ChessBoard()
        val analyzed = ArrayList<AnalyzedMove>(uciMoves.size)
        val evalSeries = ArrayList<Int>(uciMoves.size + 1)

        var prevEval = analyze(
            fen = board.toFen(),
            maxDepth = depth,
            timeLimitMs = perMoveMs,
            uciHistory = emptyList()
        )
        evalSeries.add(prevEval.scoreCp.coerceIn(-1200, 1200))

        val whiteAccScores = mutableListOf<Double>()
        val blackAccScores = mutableListOf<Double>()
        val historySoFar = mutableListOf<String>()

        for (i in uciMoves.indices) {
            val uci = uciMoves[i]
            val side = board.sideToMove
            val fenBefore = board.toFen()
            val move = board.findLegalMoveByUci(uci) ?: break
            val san = sanMoves.getOrElse(i) { board.moveToSan(move) }

            val bestUciBefore = prevEval.bestMoveUci
            val bestSanBefore = bestUciBefore?.let { b ->
                board.findLegalMoveByUci(b)?.let { bm -> board.moveToSan(bm) }
            }

            board.makeMove(move)
            historySoFar.add(uci)
            val fenAfter = board.toFen()

            val evalAfter = analyze(
                fen = fenAfter,
                maxDepth = depth,
                timeLimitMs = perMoveMs,
                uciHistory = historySoFar
            )
            evalSeries.add(evalAfter.scoreCp.coerceIn(-1200, 1200))

            val beforeWhiteWin = prevEval.whiteWinPercent()
            val afterWhiteWin = evalAfter.whiteWinPercent()

            val winLoss = if (side == Side.WHITE) {
                (beforeWhiteWin - afterWhiteWin).coerceAtLeast(0.0)
            } else {
                (afterWhiteWin - beforeWhiteWin).coerceAtLeast(0.0)
            }

            val cpLoss = if (side == Side.WHITE) {
                (prevEval.scoreCp - evalAfter.scoreCp).coerceAtLeast(0)
            } else {
                (evalAfter.scoreCp - prevEval.scoreCp).coerceAtLeast(0)
            }

            val isBook = OpeningBook.isBookPosition(historySoFar)
            val isPlayedBest = bestUciBefore == uci
            val classification = classifyMove(
                isBook = isBook,
                isPlayedBest = isPlayedBest,
                cpLoss = cpLoss,
                winLoss = winLoss,
                movedIntoMate = (side == Side.WHITE && (evalAfter.mateIn ?: 0) < 0 && (prevEval.mateIn ?: 0) >= 0) ||
                    (side == Side.BLACK && (evalAfter.mateIn ?: 0) > 0 && (prevEval.mateIn ?: 0) <= 0),
                isCaptureOrPromo = move.isCapture || move.isPromotion
            )

            // Lichess-style per-move accuracy curve: 103.1668 * exp(-0.04354 * winLoss) - 3.1669
            val moveAcc = if (isBook || isPlayedBest) {
                100.0
            } else {
                (103.1668 * exp(-0.04354 * winLoss) - 3.1669).coerceIn(0.0, 100.0)
            }
            if (side == Side.WHITE) whiteAccScores.add(moveAcc) else blackAccScores.add(moveAcc)

            val pvSan = uciLineToSan(fenAfter, evalAfter.pvUci.take(4))

            analyzed.add(
                AnalyzedMove(
                    ply = i + 1,
                    side = side,
                    san = san,
                    uci = uci,
                    fenBefore = fenBefore,
                    fenAfter = fenAfter,
                    evalBeforeCp = prevEval.scoreCp,
                    evalAfterCp = evalAfter.scoreCp,
                    mateAfter = evalAfter.mateIn,
                    bestMoveUci = bestUciBefore,
                    bestMoveSan = bestSanBefore,
                    cpLoss = cpLoss,
                    winPercentLoss = winLoss,
                    classification = classification,
                    pvLineSan = pvSan
                )
            )

            prevEval = evalAfter
        }

        val whiteAcc = if (whiteAccScores.isEmpty()) 100 else whiteAccScores.average().roundToInt().coerceIn(0, 100)
        val blackAcc = if (blackAccScores.isEmpty()) 100 else blackAccScores.average().roundToInt().coerceIn(0, 100)

        GameReviewSummary(
            whiteAccuracy = whiteAcc,
            blackAccuracy = blackAcc,
            analyzedMoves = analyzed,
            evalSeriesCp = evalSeries
        )
    }

    private fun classifyMove(
        isBook: Boolean,
        isPlayedBest: Boolean,
        cpLoss: Int,
        winLoss: Double,
        movedIntoMate: Boolean,
        isCaptureOrPromo: Boolean
    ): MoveClassification = when {
        isBook -> MoveClassification.BOOK
        movedIntoMate -> MoveClassification.BLUNDER
        isPlayedBest && isCaptureOrPromo && winLoss <= 0.5 -> MoveClassification.GREAT
        isPlayedBest -> MoveClassification.BEST
        winLoss <= 2.0 && cpLoss <= 25 -> MoveClassification.EXCELLENT
        winLoss <= 5.0 && cpLoss <= 60 -> MoveClassification.GOOD
        winLoss <= 10.0 && cpLoss <= 130 -> MoveClassification.INACCURACY
        winLoss <= 20.0 && cpLoss <= 260 -> MoveClassification.MISTAKE
        else -> MoveClassification.BLUNDER
    }

    fun uciLineToSan(startFen: String, pvUci: List<String>): List<String> {
        val copy = ChessBoard.fromFen(startFen)
        val out = mutableListOf<String>()
        for (uci in pvUci) {
            val move = copy.findLegalMoveByUci(uci) ?: break
            out.add(copy.moveToSan(move))
            copy.makeMove(move)
        }
        return out
    }
}

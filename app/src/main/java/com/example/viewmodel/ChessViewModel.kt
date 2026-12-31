package com.example.viewmodel

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.chess.AiPreset
import com.example.chess.AnalyzedMove
import com.example.chess.ChessBoard
import com.example.chess.ChessMove
import com.example.chess.EngineEvaluation
import com.example.chess.GameMode
import com.example.chess.GameResult
import com.example.chess.GameReviewSummary
import com.example.chess.KotlinChessEngine
import com.example.chess.MaterialBreakdown
import com.example.chess.OpeningBook
import com.example.chess.PieceType
import com.example.chess.Pieces
import com.example.chess.PlaySideChoice
import com.example.chess.Side
import com.example.chess.SoundEffects
import com.example.chess.Squares
import com.example.chess.StockfishUciEngine
import com.example.chess.TimeControl
import com.example.data.ChessDatabase
import com.example.data.ChessRepository
import com.example.data.ChessSettings
import com.example.data.SavedGameEntity
import com.example.data.UserPreferences
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class AppTab(val label: String) {
    PLAY("Play"),
    ANALYZE("Analyze"),
    HISTORY("History"),
    SETTINGS("Settings")
}

data class PendingPromotion(
    val from: Int,
    val to: Int,
    val side: Side
)

data class PlayUiState(
    val squares: IntArray = ChessBoard().squares.copyOf(),
    val sideToMove: Side = Side.WHITE,
    val playerSide: Side = Side.WHITE,
    val boardFlipped: Boolean = false,
    val selectedSquare: Int? = null,
    val legalTargets: Set<Int> = emptySet(),
    val lastMoveFrom: Int? = null,
    val lastMoveTo: Int? = null,
    val checkKingSquare: Int? = null,
    val sanMoves: List<String> = emptyList(),
    val uciMoves: List<String> = emptyList(),
    val openingName: String? = null,
    val material: MaterialBreakdown = MaterialBreakdown(emptyList(), emptyList(), 0),
    val evaluation: EngineEvaluation = EngineEvaluation(0),
    val hintFrom: Int? = null,
    val hintTo: Int? = null,
    val isEngineThinking: Boolean = false,
    val statusText: String = "Your move (White)",
    val gameResult: GameResult = GameResult.Ongoing,
    val showGameOverDialog: Boolean = false,
    val pendingPromotion: PendingPromotion? = null,
    val whiteTimeSec: Int = 600,
    val blackTimeSec: Int = 600,
    val clockEnabled: Boolean = true,
    val savedGameId: Long? = null,
    val activeEngineName: String = "Kotlin Engine",
    val stockfishBinaryDetected: Boolean = false,
    val stockfishPathHint: String = ""
)

data class AnalysisUiState(
    val title: String = "Live Position",
    val openingName: String? = null,
    val uciMoves: List<String> = emptyList(),
    val sanMoves: List<String> = emptyList(),
    val fenHistory: List<String> = listOf(ChessBoard.STARTING_FEN),
    val currentPly: Int = 0,
    val squares: IntArray = ChessBoard().squares.copyOf(),
    val sideToMove: Side = Side.WHITE,
    val lastMoveFrom: Int? = null,
    val lastMoveTo: Int? = null,
    val checkKingSquare: Int? = null,
    val evaluation: EngineEvaluation = EngineEvaluation(0),
    val pvSan: List<String> = emptyList(),
    val isAnalyzingPosition: Boolean = false,
    val isReviewingGame: Boolean = false,
    val reviewSummary: GameReviewSummary? = null,
    val activeAnalyzedMove: AnalyzedMove? = null,
    val isAutoPlaying: Boolean = false,
    val flipped: Boolean = false,
    val sourceSavedGameId: Long? = null,
    val whitePlayer: String = "White",
    val blackPlayer: String = "Black"
)

class ChessViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = UserPreferences(app)
    private val repository = ChessRepository(ChessDatabase.getInstance(app).savedGameDao())
    private val kotlinEngine = KotlinChessEngine()
    private val stockfishEngine = StockfishUciEngine(app)

    val settings: StateFlow<ChessSettings> = prefs.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ChessSettings()
    )

    val savedGames: StateFlow<List<SavedGameEntity>> = repository.savedGames.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _selectedTab = MutableStateFlow(AppTab.PLAY)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // Internal live board state
    private val liveBoard = ChessBoard()
    private val liveUciMoves = mutableListOf<String>()
    private val liveSanMoves = mutableListOf<String>()
    private val liveFenHistory = mutableListOf(ChessBoard.STARTING_FEN)
    private var liveLastMove: ChessMove? = null
    private var currentGameSavedId: Long? = null
    private var currentPlayerSide: Side = Side.WHITE
    private var boardFlipped: Boolean = false

    private var clockJob: Job? = null
    private var engineMoveJob: Job? = null
    private var evalJob: Job? = null
    private var analysisEvalJob: Job? = null
    private var reviewJob: Job? = null
    private var autoPlayJob: Job? = null

    private val _playState = MutableStateFlow(
        PlayUiState(
            stockfishBinaryDetected = stockfishEngine.isBinaryAvailable(),
            stockfishPathHint = stockfishEngine.binaryFile().absolutePath
        )
    )
    val playState: StateFlow<PlayUiState> = _playState.asStateFlow()

    private val _analysisState = MutableStateFlow(AnalysisUiState())
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    init {
        viewModelScope.launch {
            val detected = stockfishEngine.isBinaryAvailable()
            var started = false
            if (detected && settings.value.preferStockfishIfAvailable) {
                started = stockfishEngine.start()
            }
            _playState.update {
                it.copy(
                    stockfishBinaryDetected = detected,
                    activeEngineName = if (started) "Stockfish UCI" else "Kotlin Engine"
                )
            }
            refreshPlaySnapshot(triggerEval = true)
        }
    }

    fun selectTab(tab: AppTab) {
        if (tab == AppTab.ANALYZE && _selectedTab.value != AppTab.ANALYZE) {
            if (_analysisState.value.uciMoves.isEmpty() && liveUciMoves.isNotEmpty()) {
                syncLiveGameToAnalysis(autoReview = false)
            } else {
                evaluateCurrentAnalysisPosition()
            }
        }
        if (tab != AppTab.ANALYZE) {
            autoPlayJob?.cancel()
            _analysisState.update { it.copy(isAutoPlaying = false) }
        }
        _selectedTab.value = tab
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun updateSettings(transform: (ChessSettings) -> ChessSettings) {
        viewModelScope.launch {
            prefs.update(transform)
            val updated = settings.value
            val useSf = updated.preferStockfishIfAvailable && stockfishEngine.isBinaryAvailable()
            val sfReady = if (useSf) stockfishEngine.start() else false
            _playState.update {
                it.copy(
                    activeEngineName = if (sfReady) "Stockfish UCI" else "Kotlin Engine",
                    stockfishBinaryDetected = stockfishEngine.isBinaryAvailable()
                )
            }
        }
    }

    fun startNewGame(customMode: GameMode? = null) {
        engineMoveJob?.cancel()
        evalJob?.cancel()
        clockJob?.cancel()
        kotlinEngine.requestStop()

        val cfg = settings.value
        val mode = customMode ?: cfg.gameMode
        if (customMode != null) {
            updateSettings { it.copy(gameMode = customMode) }
        }

        currentPlayerSide = when (cfg.playSide) {
            PlaySideChoice.WHITE -> Side.WHITE
            PlaySideChoice.BLACK -> Side.BLACK
            PlaySideChoice.RANDOM -> if (Random.nextBoolean()) Side.WHITE else Side.BLACK
        }
        boardFlipped = (mode == GameMode.VS_ENGINE && currentPlayerSide == Side.BLACK)

        liveBoard.reset()
        liveUciMoves.clear()
        liveSanMoves.clear()
        liveFenHistory.clear()
        liveFenHistory.add(ChessBoard.STARTING_FEN)
        liveLastMove = null
        currentGameSavedId = null

        val tc = TimeControl.byId(cfg.timeControlId)
        _playState.update {
            it.copy(
                selectedSquare = null,
                legalTargets = emptySet(),
                hintFrom = null,
                hintTo = null,
                isEngineThinking = false,
                gameResult = GameResult.Ongoing,
                showGameOverDialog = false,
                pendingPromotion = null,
                whiteTimeSec = tc.baseSeconds,
                blackTimeSec = tc.baseSeconds,
                clockEnabled = !tc.isUnlimited,
                savedGameId = null,
                evaluation = EngineEvaluation(0, engineSource = it.activeEngineName)
            )
        }

        refreshPlaySnapshot(triggerEval = true)

        if (mode == GameMode.VS_ENGINE && currentPlayerSide == Side.BLACK) {
            triggerEngineMove()
        }
    }

    fun dismissGameOverDialog() {
        _playState.update { it.copy(showGameOverDialog = false) }
    }

    fun flipBoard() {
        boardFlipped = !boardFlipped
        _playState.update { it.copy(boardFlipped = boardFlipped) }
    }

    fun onPlaySquareClick(sq: Int) {
        val state = _playState.value
        if (state.gameResult.isOver || state.isEngineThinking || state.pendingPromotion != null) return

        val mode = settings.value.gameMode
        if (mode == GameMode.VS_ENGINE && liveBoard.sideToMove != currentPlayerSide) return

        val selected = state.selectedSquare
        val piece = liveBoard.pieceAt(sq)

        // If already selected, try to play move
        if (selected != null && selected != sq) {
            val matchingMoves = liveBoard.generateLegalMoves().filter { it.from == selected && it.to == sq }
            if (matchingMoves.isNotEmpty()) {
                if (matchingMoves.any { it.isPromotion }) {
                    _playState.update {
                        it.copy(
                            pendingPromotion = PendingPromotion(selected, sq, liveBoard.sideToMove)
                        )
                    }
                    return
                }
                applyLiveMove(matchingMoves.first())
                return
            }
        }

        // Select own piece
        if (piece != Pieces.EMPTY && Pieces.sideOf(piece) == liveBoard.sideToMove) {
            val targets = liveBoard.generateLegalMoves()
                .filter { it.from == sq }
                .map { it.to }
                .toSet()
            _playState.update {
                it.copy(selectedSquare = sq, legalTargets = targets)
            }
        } else {
            _playState.update {
                it.copy(selectedSquare = null, legalTargets = emptySet())
            }
        }
    }

    fun confirmPromotion(type: PieceType) {
        val pending = _playState.value.pendingPromotion ?: return
        val move = liveBoard.findLegalMove(pending.from, pending.to, type)
        _playState.update { it.copy(pendingPromotion = null) }
        if (move != null) applyLiveMove(move)
    }

    fun cancelPromotion() {
        _playState.update { it.copy(pendingPromotion = null, selectedSquare = null, legalTargets = emptySet()) }
    }

    private fun applyLiveMove(move: ChessMove) {
        val cfg = settings.value
        val movingSide = liveBoard.sideToMove
        val san = liveBoard.moveToSan(move)
        liveBoard.makeMove(move)
        val uci = move.toUci()
        liveUciMoves.add(uci)
        liveSanMoves.add(san)
        liveFenHistory.add(liveBoard.toFen())
        liveLastMove = move

        // Add time increment to the side that just moved
        val tc = TimeControl.byId(cfg.timeControlId)
        if (!tc.isUnlimited && tc.incrementSeconds > 0) {
            _playState.update {
                if (movingSide == Side.WHITE) it.copy(whiteTimeSec = it.whiteTimeSec + tc.incrementSeconds)
                else it.copy(blackTimeSec = it.blackTimeSec + tc.incrementSeconds)
            }
        }

        val result = liveBoard.computeResult()
        val inCheck = liveBoard.isInCheck(liveBoard.sideToMove)

        if (cfg.soundEnabled) {
            val cue = when {
                result.isOver -> SoundEffects.Cue.GAME_OVER
                inCheck -> SoundEffects.Cue.CHECK
                move.isCastle -> SoundEffects.Cue.CASTLE
                move.isCapture -> SoundEffects.Cue.CAPTURE
                else -> SoundEffects.Cue.MOVE
            }
            SoundEffects.play(cue)
        }

        _playState.update {
            it.copy(
                selectedSquare = null,
                legalTargets = emptySet(),
                hintFrom = null,
                hintTo = null,
                gameResult = result,
                showGameOverDialog = result.isOver
            )
        }

        refreshPlaySnapshot(triggerEval = true)

        if (result.isOver) {
            clockJob?.cancel()
            saveFinishedGame(result)
            return
        }

        ensureClockRunning()

        if (cfg.gameMode == GameMode.VS_ENGINE && liveBoard.sideToMove != currentPlayerSide) {
            triggerEngineMove()
        }
    }

    private fun triggerEngineMove() {
        engineMoveJob?.cancel()
        val cfg = settings.value
        val preset = AiPreset.byLevel(cfg.aiLevel)

        _playState.update { it.copy(isEngineThinking = true, statusText = "${it.activeEngineName} thinking…") }

        engineMoveJob = viewModelScope.launch {
            val fen = liveBoard.toFen()
            val side = liveBoard.sideToMove
            val historyCopy = liveUciMoves.toList()

            var chosenMove: ChessMove? = null
            var eval: EngineEvaluation? = null

            // Prefer native Stockfish UCI if binary present & enabled
            if (cfg.preferStockfishIfAvailable && stockfishEngine.isBinaryAvailable()) {
                val sfReady = stockfishEngine.start()
                if (sfReady) {
                    val sfEval = stockfishEngine.analyze(
                        fen = fen,
                        sideToMove = side,
                        timeMs = preset.maxTimeMs,
                        skillLevel = preset.stockfishSkill
                    )
                    val moveUci = sfEval?.bestMoveUci
                    val legal = moveUci?.let { liveBoard.findLegalMoveByUci(it) }
                    if (legal != null && sfEval != null) {
                        chosenMove = legal
                        eval = sfEval
                    }
                }
            }

            // Fallback to pure Kotlin engine (guaranteed zero-error offline play)
            if (chosenMove == null) {
                val (ktMove, ktEval) = kotlinEngine.chooseAiMove(fen, historyCopy, preset)
                chosenMove = ktMove
                eval = ktEval
            }

            if (eval != null) {
                _playState.update { it.copy(evaluation = eval, activeEngineName = eval.engineSource.substringBefore(" (")) }
            }

            _playState.update { it.copy(isEngineThinking = false) }
            if (chosenMove != null && !_playState.value.gameResult.isOver) {
                // Brief natural cadence on ultra-fast replies
                delay(120)
                if (!_playState.value.gameResult.isOver && liveBoard.sideToMove != currentPlayerSide) {
                    applyLiveMove(chosenMove)
                }
            }
        }
    }

    fun requestHint() {
        val state = _playState.value
        if (state.gameResult.isOver || state.isEngineThinking) return
        viewModelScope.launch {
            _toastMessage.value = "Calculating hint…"
            val fen = liveBoard.toFen()
            val side = liveBoard.sideToMove
            val eval = evaluateBestForPosition(fen, side, liveUciMoves.toList(), timeMs = 450, maxDepth = 5)
            val bestUci = eval.bestMoveUci
            val move = bestUci?.let { liveBoard.findLegalMoveByUci(it) }
            if (move != null) {
                val san = liveBoard.moveToSan(move)
                _playState.update {
                    it.copy(
                        hintFrom = move.from,
                        hintTo = move.to,
                        evaluation = eval
                    )
                }
                _toastMessage.value = "Hint: $san (${eval.formatScore()})"
            } else {
                _toastMessage.value = "No hint available"
            }
        }
    }

    fun undoMove() {
        if (liveUciMoves.isEmpty()) return
        engineMoveJob?.cancel()
        kotlinEngine.requestStop()
        _playState.update { it.copy(isEngineThinking = false, hintFrom = null, hintTo = null) }

        val pliesToUndo = if (settings.value.gameMode == GameMode.VS_ENGINE &&
            liveBoard.sideToMove == currentPlayerSide &&
            liveUciMoves.size >= 2
        ) 2 else 1

        repeat(pliesToUndo.coerceAtMost(liveUciMoves.size)) {
            liveUciMoves.removeAt(liveUciMoves.lastIndex)
            liveSanMoves.removeAt(liveSanMoves.lastIndex)
            if (liveFenHistory.size > 1) liveFenHistory.removeAt(liveFenHistory.lastIndex)
        }

        // Rebuild board cleanly from FEN history to guarantee exact state consistency
        liveBoard.loadFen(liveFenHistory.last())
        liveLastMove = liveUciMoves.lastOrNull()?.let { u ->
            ChessMove.fromUciCoords(u)?.let { (f, t, p) -> ChessMove(f, t, p) }
        }

        _playState.update {
            it.copy(
                selectedSquare = null,
                legalTargets = emptySet(),
                gameResult = GameResult.Ongoing,
                showGameOverDialog = false
            )
        }
        refreshPlaySnapshot(triggerEval = true)
    }

    fun resignGame() {
        if (_playState.value.gameResult.isOver) return
        engineMoveJob?.cancel()
        clockJob?.cancel()
        val result = if (settings.value.gameMode == GameMode.VS_ENGINE) {
            if (currentPlayerSide == Side.WHITE) GameResult.WhiteResigned else GameResult.BlackResigned
        } else {
            if (liveBoard.sideToMove == Side.WHITE) GameResult.WhiteResigned else GameResult.BlackResigned
        }
        if (settings.value.soundEnabled) SoundEffects.play(SoundEffects.Cue.GAME_OVER)
        _playState.update {
            it.copy(
                isEngineThinking = false,
                gameResult = result,
                showGameOverDialog = true,
                statusText = result.title
            )
        }
        saveFinishedGame(result)
    }

    fun openCurrentGameInAnalyze(runReviewNow: Boolean = true) {
        _playState.update { it.copy(showGameOverDialog = false) }
        syncLiveGameToAnalysis(autoReview = runReviewNow)
        _selectedTab.value = AppTab.ANALYZE
    }

    private fun refreshPlaySnapshot(triggerEval: Boolean) {
        val result = _playState.value.gameResult
        val inCheck = liveBoard.isInCheck(liveBoard.sideToMove)
        val checkSq = if (inCheck) liveBoard.kingSquare(liveBoard.sideToMove) else null
        val opening = OpeningBook.detectOpeningName(liveUciMoves)
        val material = liveBoard.calculateMaterial()

        val status = when {
            result.isOver -> result.title
            inCheck -> "${if (liveBoard.sideToMove == Side.WHITE) "White" else "Black"} is in Check!"
            settings.value.gameMode == GameMode.VS_ENGINE && liveBoard.sideToMove != currentPlayerSide ->
                "${_playState.value.activeEngineName} thinking…"
            else -> "Your move (${if (liveBoard.sideToMove == Side.WHITE) "White" else "Black"})"
        }

        _playState.update {
            it.copy(
                squares = liveBoard.squares.copyOf(),
                sideToMove = liveBoard.sideToMove,
                playerSide = currentPlayerSide,
                boardFlipped = boardFlipped,
                lastMoveFrom = liveLastMove?.from,
                lastMoveTo = liveLastMove?.to,
                checkKingSquare = checkSq,
                sanMoves = liveSanMoves.toList(),
                uciMoves = liveUciMoves.toList(),
                openingName = opening,
                material = material,
                statusText = status
            )
        }

        if (triggerEval && !result.isOver) {
            evalJob?.cancel()
            val fen = liveBoard.toFen()
            val side = liveBoard.sideToMove
            val hist = liveUciMoves.toList()
            evalJob = viewModelScope.launch {
                val ev = evaluateBestForPosition(fen, side, hist, timeMs = 300, maxDepth = 4)
                _playState.update { it.copy(evaluation = ev) }
            }
        }
    }

    private suspend fun evaluateBestForPosition(
        fen: String,
        side: Side,
        history: List<String>,
        timeMs: Int,
        maxDepth: Int
    ): EngineEvaluation {
        val cfg = settings.value
        if (cfg.preferStockfishIfAvailable && stockfishEngine.isBinaryAvailable()) {
            if (stockfishEngine.start()) {
                stockfishEngine.analyze(fen, side, timeMs = timeMs, skillLevel = 20)?.let { return it }
            }
        }
        return kotlinEngine.analyze(fen, maxDepth = maxDepth, timeLimitMs = timeMs, uciHistory = history)
    }

    private fun ensureClockRunning() {
        val tc = TimeControl.byId(settings.value.timeControlId)
        if (tc.isUnlimited || liveUciMoves.isEmpty()) return
        if (clockJob?.isActive == true) return
        clockJob = viewModelScope.launch {
            while (isActive && !_playState.value.gameResult.isOver) {
                delay(1000L)
                if (_playState.value.gameResult.isOver) break
                val turn = liveBoard.sideToMove
                var timedOut: GameResult? = null
                _playState.update { s ->
                    if (turn == Side.WHITE) {
                        val next = (s.whiteTimeSec - 1).coerceAtLeast(0)
                        if (next == 0) timedOut = GameResult.BlackWinsTimeout
                        s.copy(whiteTimeSec = next)
                    } else {
                        val next = (s.blackTimeSec - 1).coerceAtLeast(0)
                        if (next == 0) timedOut = GameResult.WhiteWinsTimeout
                        s.copy(blackTimeSec = next)
                    }
                }
                val res = timedOut
                if (res != null) {
                    if (settings.value.soundEnabled) SoundEffects.play(SoundEffects.Cue.GAME_OVER)
                    _playState.update {
                        it.copy(
                            isEngineThinking = false,
                            gameResult = res,
                            showGameOverDialog = true,
                            statusText = res.title
                        )
                    }
                    saveFinishedGame(res)
                    break
                }
            }
        }
    }

    private fun saveFinishedGame(result: GameResult) {
        if (liveUciMoves.isEmpty()) return
        val cfg = settings.value
        val preset = AiPreset.byLevel(cfg.aiLevel)
        val whiteName = when {
            cfg.gameMode == GameMode.PASS_AND_PLAY -> "White"
            currentPlayerSide == Side.WHITE -> "You"
            else -> "${_playState.value.activeEngineName} (${preset.ratingLabel})"
        }
        val blackName = when {
            cfg.gameMode == GameMode.PASS_AND_PLAY -> "Black"
            currentPlayerSide == Side.BLACK -> "You"
            else -> "${_playState.value.activeEngineName} (${preset.ratingLabel})"
        }
        val opening = OpeningBook.detectOpeningName(liveUciMoves) ?: "Custom Opening"
        val pgn = liveBoard.buildPgn(liveSanMoves, result, whiteName, blackName)
        val entity = SavedGameEntity(
            title = "$whiteName vs $blackName",
            openingName = opening,
            whitePlayer = whiteName,
            blackPlayer = blackName,
            resultToken = result.pgnToken,
            resultReason = result.title,
            uciMovesJoined = liveUciMoves.joinToString(" "),
            sanMovesJoined = liveSanMoves.joinToString(" "),
            pgn = pgn,
            moveCount = (liveSanMoves.size + 1) / 2,
            whiteAccuracy = null,
            blackAccuracy = null,
            engineLabel = _playState.value.activeEngineName
        )
        viewModelScope.launch {
            val id = repository.saveGame(entity)
            currentGameSavedId = id
            _playState.update { it.copy(savedGameId = id) }
        }
    }

    // ---------- ANALYSIS & GAME REVIEW ----------

    fun syncLiveGameToAnalysis(autoReview: Boolean) {
        val uci = liveUciMoves.toList()
        val san = liveSanMoves.toList()
        val fens = liveFenHistory.toList()
        val cfg = settings.value
        val preset = AiPreset.byLevel(cfg.aiLevel)
        val wName = if (cfg.gameMode == GameMode.PASS_AND_PLAY) "White" else if (currentPlayerSide == Side.WHITE) "You" else _playState.value.activeEngineName
        val bName = if (cfg.gameMode == GameMode.PASS_AND_PLAY) "Black" else if (currentPlayerSide == Side.BLACK) "You" else "${_playState.value.activeEngineName} (${preset.ratingLabel})"

        _analysisState.update {
            it.copy(
                title = if (uci.isEmpty()) "Starting Position" else "$wName vs $bName",
                openingName = OpeningBook.detectOpeningName(uci),
                uciMoves = uci,
                sanMoves = san,
                fenHistory = fens,
                currentPly = uci.size,
                reviewSummary = null,
                activeAnalyzedMove = null,
                sourceSavedGameId = currentGameSavedId,
                flipped = boardFlipped,
                whitePlayer = wName,
                blackPlayer = bName
            )
        }
        applyAnalysisPly(uci.size, runEval = !autoReview)
        if (autoReview && uci.isNotEmpty()) {
            runFullGameReview()
        }
    }

    fun loadSavedGameForReview(game: SavedGameEntity) {
        val uciList = game.uciMoves
        val sanList = game.sanMoves
        val board = ChessBoard()
        val fens = mutableListOf(ChessBoard.STARTING_FEN)
        for (uci in uciList) {
            val m = board.findLegalMoveByUci(uci) ?: break
            board.makeMove(m)
            fens.add(board.toFen())
        }
        _analysisState.update {
            it.copy(
                title = game.title,
                openingName = game.openingName,
                uciMoves = uciList,
                sanMoves = sanList,
                fenHistory = fens,
                currentPly = 0,
                reviewSummary = null,
                activeAnalyzedMove = null,
                sourceSavedGameId = game.id,
                flipped = false,
                whitePlayer = game.whitePlayer,
                blackPlayer = game.blackPlayer
            )
        }
        _selectedTab.value = AppTab.ANALYZE
        applyAnalysisPly(0, runEval = false)
        if (uciList.isNotEmpty()) {
            runFullGameReview()
        }
    }

    fun setAnalysisPly(ply: Int) {
        autoPlayJob?.cancel()
        _analysisState.update { it.copy(isAutoPlaying = false) }
        applyAnalysisPly(ply, runEval = true)
    }

    fun stepAnalysis(delta: Int) {
        val s = _analysisState.value
        setAnalysisPly((s.currentPly + delta).coerceIn(0, s.uciMoves.size))
    }

    fun toggleAnalysisFlip() {
        _analysisState.update { it.copy(flipped = !it.flipped) }
    }

    fun toggleAutoPlay() {
        val current = _analysisState.value
        if (current.isAutoPlaying) {
            autoPlayJob?.cancel()
            _analysisState.update { it.copy(isAutoPlaying = false) }
            return
        }
        if (current.uciMoves.isEmpty()) return
        if (current.currentPly >= current.uciMoves.size) {
            applyAnalysisPly(0, runEval = false)
        }
        _analysisState.update { it.copy(isAutoPlaying = true) }
        autoPlayJob = viewModelScope.launch {
            while (isActive) {
                delay(900L)
                val s = _analysisState.value
                if (s.currentPly >= s.uciMoves.size) {
                    _analysisState.update { it.copy(isAutoPlaying = false) }
                    break
                }
                applyAnalysisPly(s.currentPly + 1, runEval = false)
            }
        }
    }

    private fun applyAnalysisPly(rawPly: Int, runEval: Boolean) {
        val s = _analysisState.value
        val ply = rawPly.coerceIn(0, s.fenHistory.lastIndex)
        val fen = s.fenHistory.getOrElse(ply) { ChessBoard.STARTING_FEN }
        val board = ChessBoard.fromFen(fen)
        val lastUci = if (ply > 0) s.uciMoves.getOrNull(ply - 1) else null
        val coords = lastUci?.let { ChessMove.fromUciCoords(it) }
        val analyzedMove = if (ply > 0) s.reviewSummary?.analyzedMoves?.getOrNull(ply - 1) else null
        val inCheck = board.isInCheck(board.sideToMove)

        _analysisState.update {
            it.copy(
                currentPly = ply,
                squares = board.squares.copyOf(),
                sideToMove = board.sideToMove,
                lastMoveFrom = coords?.first,
                lastMoveTo = coords?.second,
                checkKingSquare = if (inCheck) board.kingSquare(board.sideToMove) else null,
                openingName = OpeningBook.detectOpeningName(s.uciMoves.take(ply)),
                activeAnalyzedMove = analyzedMove,
                evaluation = if (analyzedMove != null) {
                    EngineEvaluation(
                        scoreCp = analyzedMove.evalAfterCp,
                        mateIn = analyzedMove.mateAfter,
                        depth = 3,
                        bestMoveUci = analyzedMove.bestMoveUci,
                        engineSource = "Game Review"
                    )
                } else it.evaluation,
                pvSan = analyzedMove?.pvLineSan ?: emptyList()
            )
        }

        if (runEval) {
            evaluateCurrentAnalysisPosition()
        }
    }

    private fun evaluateCurrentAnalysisPosition() {
        analysisEvalJob?.cancel()
        val s = _analysisState.value
        val fen = s.fenHistory.getOrElse(s.currentPly) { ChessBoard.STARTING_FEN }
        val board = ChessBoard.fromFen(fen)
        val historySlice = s.uciMoves.take(s.currentPly)
        val timeMs = settings.value.analysisTimeMs

        _analysisState.update { it.copy(isAnalyzingPosition = true) }
        analysisEvalJob = viewModelScope.launch {
            val ev = evaluateBestForPosition(fen, board.sideToMove, historySlice, timeMs = timeMs, maxDepth = 6)
            val pvSan = kotlinEngine.uciLineToSan(fen, ev.pvUci.take(6))
            _analysisState.update {
                it.copy(
                    evaluation = ev,
                    pvSan = pvSan,
                    isAnalyzingPosition = false
                )
            }
        }
    }

    fun runFullGameReview() {
        val s = _analysisState.value
        if (s.uciMoves.isEmpty() || s.isReviewingGame) return
        reviewJob?.cancel()
        _analysisState.update { it.copy(isReviewingGame = true) }
        reviewJob = viewModelScope.launch {
            val summary = kotlinEngine.reviewGame(
                uciMoves = s.uciMoves,
                sanMoves = s.sanMoves,
                depth = 3,
                perMoveMs = 110
            )
            _analysisState.update {
                it.copy(
                    isReviewingGame = false,
                    reviewSummary = summary
                )
            }
            applyAnalysisPly(_analysisState.value.currentPly, runEval = false)

            // Persist accuracy % into Room if linked to a saved game
            val savedId = _analysisState.value.sourceSavedGameId
            if (savedId != null) {
                repository.updateAccuracy(savedId, summary.whiteAccuracy, summary.blackAccuracy)
            }
            _toastMessage.value = "Review complete — W ${summary.whiteAccuracy}% • B ${summary.blackAccuracy}%"
        }
    }

    // ---------- HISTORY & CLIPBOARD ----------

    fun deleteSavedGame(id: Long) {
        viewModelScope.launch {
            repository.deleteGame(id)
            _toastMessage.value = "Game deleted"
        }
    }

    fun copyPgn(pgn: String) {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("ChessLab PGN", pgn))
        _toastMessage.value = "PGN copied to clipboard"
    }

    fun copyCurrentAnalysisPgn() {
        val s = _analysisState.value
        if (s.sanMoves.isEmpty()) {
            _toastMessage.value = "No moves to export yet"
            return
        }
        val b = ChessBoard()
        val pgn = b.buildPgn(s.sanMoves, GameResult.Ongoing, s.whitePlayer, s.blackPlayer)
        copyPgn(pgn)
    }

    fun copyCurrentAnalysisFen() {
        val s = _analysisState.value
        val fen = s.fenHistory.getOrElse(s.currentPly) { ChessBoard.STARTING_FEN }
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("ChessLab FEN", fen))
        _toastMessage.value = "FEN copied to clipboard"
    }

    override fun onCleared() {
        super.onCleared()
        clockJob?.cancel()
        engineMoveJob?.cancel()
        evalJob?.cancel()
        analysisEvalJob?.cancel()
        reviewJob?.cancel()
        autoPlayJob?.cancel()
        kotlinEngine.requestStop()
        stockfishEngine.stop()
    }
}

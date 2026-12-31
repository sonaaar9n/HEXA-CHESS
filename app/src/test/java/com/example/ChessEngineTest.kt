package com.example

import com.example.chess.ChessBoard
import com.example.chess.GameResult
import com.example.chess.KotlinChessEngine
import com.example.chess.OpeningBook
import com.example.chess.PieceType
import com.example.chess.Side
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessEngineTest {

    private fun perft(board: ChessBoard, depth: Int): Long {
        if (depth == 0) return 1L
        val moves = board.generateLegalMoves()
        if (depth == 1) return moves.size.toLong()
        var nodes = 0L
        for (m in moves) {
            board.makeMove(m)
            nodes += perft(board, depth - 1)
            board.unmakeMove()
        }
        return nodes
    }

    @Test
    fun startpos_perft_depths_are_exact() {
        val board = ChessBoard()
        assertEquals(20L, perft(board, 1))
        assertEquals(400L, perft(board, 2))
        assertEquals(8902L, perft(board, 3))
    }

    @Test
    fun kiwipete_perft_depth_2_matches_standard() {
        val fen = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"
        val board = ChessBoard.fromFen(fen)
        assertEquals(48L, perft(board, 1))
        assertEquals(2039L, perft(board, 2))
    }

    @Test
    fun fen_roundtrip_preserves_position() {
        val fen = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"
        val board = ChessBoard.fromFen(fen)
        assertEquals(fen, board.toFen())
    }

    @Test
    fun fools_mate_detected_as_checkmate() {
        val board = ChessBoard()
        listOf("f2f3", "e7e5", "g2g4", "d8h4").forEach { uci ->
            val m = board.findLegalMoveByUci(uci)
            assertNotNull("Expected legal move $uci", m)
            board.makeMove(m!!)
        }
        assertTrue(board.isInCheck(Side.WHITE))
        assertEquals(GameResult.BlackWinsCheckmate, board.computeResult())
    }

    @Test
    fun en_passant_capture_works_and_unmakes_cleanly() {
        val board = ChessBoard.fromFen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1")
        val initialFen = board.toFen()
        val ep = board.findLegalMoveByUci("e5d6")
        assertNotNull(ep)
        assertTrue(ep!!.isEnPassant)
        board.makeMove(ep)
        assertEquals("4k3/8/3P4/8/8/8/8/4K3 b - - 0 1", board.toFen())
        board.unmakeMove()
        assertEquals(initialFen, board.toFen())
    }

    @Test
    fun promotion_and_san_formatting() {
        val board = ChessBoard.fromFen("4k3/P7/8/8/8/8/8/4K3 w - - 0 1")
        val promo = board.findLegalMoveByUci("a7a8q")
        assertNotNull(promo)
        assertEquals(PieceType.QUEEN, promo!!.promotion)
        assertEquals("a8=Q+", board.moveToSan(promo))
    }

    @Test
    fun opening_book_detects_italian_game() {
        val line = listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1c4")
        assertEquals("Italian Game", OpeningBook.detectOpeningName(line))
    }

    @Test
    fun engine_finds_mate_in_one() = runTest {
        // White Q on h5, B on c4, Black King vulnerable on f7 (Scholar's Mate)
        val fen = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"
        val engine = KotlinChessEngine()
        val eval = engine.analyze(fen, maxDepth = 2, timeLimitMs = 500)
        assertEquals("h5f7", eval.bestMoveUci)
        assertEquals(1, eval.mateIn)
    }

    @Test
    fun game_review_computes_accuracy_and_eval_series() = runTest {
        val engine = KotlinChessEngine()
        val moves = listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "f8c5")
        val san = listOf("e4", "e5", "Nf3", "Nc6", "Bc4", "Bc5")
        val summary = engine.reviewGame(moves, san, depth = 2, perMoveMs = 80)
        assertEquals(moves.size, summary.analyzedMoves.size)
        assertEquals(moves.size + 1, summary.evalSeriesCp.size)
        assertTrue(summary.whiteAccuracy in 0..100)
        assertTrue(summary.blackAccuracy in 0..100)
    }
}

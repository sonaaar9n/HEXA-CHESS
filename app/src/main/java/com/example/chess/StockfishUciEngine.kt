package com.example.chess

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File

/**
 * Android 10–14 compatible Stockfish UCI bridge.
 *
 * Looks for an optional compiled ARM64/native binary at:
 *   context.applicationInfo.nativeLibraryDir + "/libstockfish.so"
 * (packaged from app/src/main/jniLibs/<abi>/libstockfish.so with useLegacyPackaging = true).
 *
 * If libstockfish.so is NOT bundled (e.g., emulators or pure-Kotlin builds),
 * it cleanly reports unavailable and the app seamlessly uses KotlinChessEngine.
 */
class StockfishUciEngine(private val context: Context) {
    private var process: Process? = null
    private var reader: BufferedReader? = null
    private val mutex = Mutex()

    @Volatile
    var isStarted: Boolean = false
        private set

    fun binaryFile(): File = File(context.applicationInfo.nativeLibraryDir, "libstockfish.so")

    fun isBinaryAvailable(): Boolean {
        val f = binaryFile()
        return f.exists() && f.canExecute()
    }

    suspend fun start(): Boolean = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (isStarted && process != null) return@withContext true
            val bin = binaryFile()
            if (!bin.exists()) return@withContext false
            try {
                val proc = ProcessBuilder(bin.absolutePath)
                    .redirectErrorStream(true)
                    .start()
                process = proc
                reader = proc.inputStream.bufferedReader()
                sendLine("uci")
                waitForPrefix("uciok")
                sendLine("setoption name Threads value 2")
                sendLine("setoption name Hash value 32")
                sendLine("isready")
                waitForPrefix("readyok")
                isStarted = true
                true
            } catch (_: Throwable) {
                stopLocked()
                false
            }
        }
    }

    suspend fun analyze(
        fen: String,
        sideToMove: Side,
        timeMs: Int = 800,
        skillLevel: Int = 20
    ): EngineEvaluation? = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!isStarted || process == null) return@withContext null
            try {
                sendLine("setoption name Skill Level value ${skillLevel.coerceIn(0, 20)}")
                sendLine("position fen $fen")
                sendLine("go movetime ${timeMs.coerceIn(100, 5000)}")

                var lastDepth = 0
                var lastNodes = 0L
                var lastScoreCp = 0
                var lastMate: Int? = null
                var lastPv: List<String> = emptyList()
                var bestMove: String? = null

                while (true) {
                    val line = reader?.readLine() ?: break
                    if (line.startsWith("info ")) {
                        val tokens = line.split(Regex("\\s+"))
                        val dIdx = tokens.indexOf("depth")
                        if (dIdx != -1 && dIdx + 1 < tokens.size) {
                            lastDepth = tokens[dIdx + 1].toIntOrNull() ?: lastDepth
                        }
                        val nIdx = tokens.indexOf("nodes")
                        if (nIdx != -1 && nIdx + 1 < tokens.size) {
                            lastNodes = tokens[nIdx + 1].toLongOrNull() ?: lastNodes
                        }
                        val sIdx = tokens.indexOf("score")
                        if (sIdx != -1 && sIdx + 2 < tokens.size) {
                            val type = tokens[sIdx + 1]
                            val value = tokens[sIdx + 2].toIntOrNull() ?: 0
                            if (type == "cp") {
                                lastScoreCp = if (sideToMove == Side.WHITE) value else -value
                                lastMate = null
                            } else if (type == "mate") {
                                lastMate = if (sideToMove == Side.WHITE) value else -value
                                lastScoreCp = if ((lastMate ?: 0) >= 0) 29000 else -29000
                            }
                        }
                        val pvIdx = tokens.indexOf("pv")
                        if (pvIdx != -1 && pvIdx + 1 < tokens.size) {
                            lastPv = tokens.subList(pvIdx + 1, tokens.size).take(8)
                        }
                    } else if (line.startsWith("bestmove")) {
                        val parts = line.split(Regex("\\s+"))
                        bestMove = parts.getOrNull(1)?.takeIf { it != "(none)" }
                        break
                    }
                }

                EngineEvaluation(
                    scoreCp = lastScoreCp,
                    mateIn = lastMate,
                    depth = lastDepth,
                    nodes = lastNodes,
                    pvUci = if (lastPv.isNotEmpty()) lastPv else listOfNotNull(bestMove),
                    bestMoveUci = bestMove,
                    engineSource = "Stockfish UCI"
                )
            } catch (_: Throwable) {
                stopLocked()
                null
            }
        }
    }

    fun stop() {
        stopLocked()
    }

    private fun stopLocked() {
        try {
            process?.outputStream?.write("quit\n".toByteArray())
            process?.outputStream?.flush()
        } catch (_: Throwable) {
        }
        try {
            reader?.close()
        } catch (_: Throwable) {
        }
        try {
            process?.destroy()
        } catch (_: Throwable) {
        }
        reader = null
        process = null
        isStarted = false
    }

    private fun sendLine(cmd: String) {
        val out = process?.outputStream ?: error("Engine not running")
        out.write("$cmd\n".toByteArray())
        out.flush()
    }

    private fun waitForPrefix(prefix: String): String {
        while (true) {
            val line = reader?.readLine() ?: error("Stockfish process closed")
            if (line.startsWith(prefix)) return line
        }
    }
}

package com.example.chess

import kotlin.random.Random

data class BookEntry(
    val name: String,
    val replies: List<Pair<String, Int>> // uci to weight
)

/**
 * Curated offline opening book covering major ECO openings.
 * Matches positions by move sequence prefix (UCI) for zero-overhead instant lookup.
 */
object OpeningBook {
    private val LINES: List<Pair<List<String>, String>> = listOf(
        // King's Pawn openings
        listOf("e2e4") to "King's Pawn Opening",
        listOf("e2e4", "e7e5") to "Open Game",
        listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1c4") to "Italian Game",
        listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "f8c5") to "Giuoco Piano",
        listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "g8f6") to "Two Knights Defense",
        listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1b5") to "Ruy Lopez",
        listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1b5", "a7a6") to "Ruy Lopez: Morphy Defense",
        listOf("e2e4", "e7e5", "g1f3", "b8c6", "d2d4") to "Scotch Game",
        listOf("e2e4", "e7e5", "g1f3", "b8c6", "d2d4", "e5d4") to "Scotch Game",
        listOf("e2e4", "e7e5", "g1f3", "g8f6") to "Petrov's Defense",
        listOf("e2e4", "e7e5", "f2f4") to "King's Gambit",
        listOf("e2e4", "e7e5", "b1c3") to "Vienna Game",
        listOf("e2e4", "c7c5") to "Sicilian Defense",
        listOf("e2e4", "c7c5", "g1f3", "d7d6", "d2d4", "c5d4", "f3d4", "g8f6", "b1c3", "a7a6") to "Sicilian: Najdorf",
        listOf("e2e4", "c7c5", "g1f3", "d7d6", "d2d4", "c5d4", "f3d4", "g8f6", "b1c3", "g7g6") to "Sicilian: Dragon",
        listOf("e2e4", "c7c5", "g1f3", "b8c6") to "Sicilian: Old Variation",
        listOf("e2e4", "c7c5", "g1f3", "e7e6") to "Sicilian: Taimanov / Kan",
        listOf("e2e4", "c7c5", "b1c3") to "Closed Sicilian",
        listOf("e2e4", "c7c5", "c2c3") to "Sicilian: Alapin",
        listOf("e2e4", "e7e6") to "French Defense",
        listOf("e2e4", "e7e6", "d2d4", "d7d5") to "French Defense",
        listOf("e2e4", "e7e6", "d2d4", "d7d5", "e4e5") to "French: Advance Variation",
        listOf("e2e4", "e7e6", "d2d4", "d7d5", "b1c3") to "French: Classical / Winawer",
        listOf("e2e4", "c7c6") to "Caro-Kann Defense",
        listOf("e2e4", "c7c6", "d2d4", "d7d5") to "Caro-Kann Defense",
        listOf("e2e4", "c7c6", "d2d4", "d7d5", "e4e5") to "Caro-Kann: Advance",
        listOf("e2e4", "c7c6", "d2d4", "d7d5", "b1c3") to "Caro-Kann: Classical",
        listOf("e2e4", "d7d5") to "Scandinavian Defense",
        listOf("e2e4", "d7d6", "d2d4", "g8f6", "b1c3", "g7g6") to "Pirc Defense",
        listOf("e2e4", "g8f6") to "Alekhine's Defense",

        // Queen's Pawn openings
        listOf("d2d4") to "Queen's Pawn Opening",
        listOf("d2d4", "d7d5") to "Closed Game",
        listOf("d2d4", "d7d5", "c2c4") to "Queen's Gambit",
        listOf("d2d4", "d7d5", "c2c4", "e7e6") to "Queen's Gambit Declined",
        listOf("d2d4", "d7d5", "c2c4", "d5c4") to "Queen's Gambit Accepted",
        listOf("d2d4", "d7d5", "c2c4", "c7c6") to "Slav Defense",
        listOf("d2d4", "d7d5", "c1f4") to "London System",
        listOf("d2d4", "d7d5", "g1f3", "g8f6", "c1f4") to "London System",
        listOf("d2d4", "g8f6") to "Indian Defense",
        listOf("d2d4", "g8f6", "c2c4", "g7g6", "b1c3", "f8g7") to "King's Indian Defense",
        listOf("d2d4", "g8f6", "c2c4", "g7g6", "b1c3", "d7d5") to "Grünfeld Defense",
        listOf("d2d4", "g8f6", "c2c4", "e7e6", "b1c3", "f8b4") to "Nimzo-Indian Defense",
        listOf("d2d4", "g8f6", "c2c4", "e7e6", "g1f3", "b7b6") to "Queen's Indian Defense",
        listOf("d2d4", "g8f6", "c2c4", "c7c5") to "Benoni Defense",
        listOf("d2d4", "f7f5") to "Dutch Defense",

        // Flank openings
        listOf("c2c4") to "English Opening",
        listOf("c2c4", "e7e5") to "English: Reversed Sicilian",
        listOf("c2c4", "c7c5") to "English: Symmetrical",
        listOf("g1f3") to "Réti Opening",
        listOf("g1f3", "d7d5", "c2c4") to "Réti Opening",
        listOf("g2g3") to "King's Fianchetto Opening",
        listOf("b2b3") to "Nimzo-Larsen Attack"
    )

    private val NEXT_MOVE_MAP: Map<List<String>, List<Pair<String, Int>>> = buildMap {
        val raw = mutableMapOf<List<String>, MutableMap<String, Int>>()
        fun add(prefix: List<String>, move: String, weight: Int) {
            val m = raw.getOrPut(prefix) { mutableMapOf() }
            m[move] = (m[move] ?: 0) + weight
        }

        // First moves
        add(emptyList(), "e2e4", 42)
        add(emptyList(), "d2d4", 36)
        add(emptyList(), "c2c4", 12)
        add(emptyList(), "g1f3", 10)

        // Popular responses
        add(listOf("e2e4"), "c7c5", 32)
        add(listOf("e2e4"), "e7e5", 32)
        add(listOf("e2e4"), "e7e6", 16)
        add(listOf("e2e4"), "c7c6", 14)
        add(listOf("e2e4"), "d7d5", 6)

        add(listOf("d2d4"), "d7d5", 38)
        add(listOf("d2d4"), "g8f6", 42)
        add(listOf("d2d4"), "e7e6", 12)
        add(listOf("d2d4"), "f7f5", 8)

        add(listOf("c2c4"), "e7e5", 35)
        add(listOf("c2c4"), "c7c5", 30)
        add(listOf("c2c4"), "g8f6", 35)

        add(listOf("g1f3"), "d7d5", 45)
        add(listOf("g1f3"), "g8f6", 35)
        add(listOf("g1f3"), "c7c5", 20)

        // Also seed all curated lines automatically
        for ((line, _) in LINES) {
            for (i in 0 until line.lastIndex) {
                add(line.subList(0, i + 1), line[i + 1], 18)
            }
        }

        for ((k, v) in raw) {
            put(k, v.entries.map { it.key to it.value })
        }
    }

    fun pickBookMove(uciHistory: List<String>, rng: Random = Random.Default): String? {
        if (uciHistory.size > 10) return null
        val candidates = NEXT_MOVE_MAP[uciHistory] ?: return null
        val total = candidates.sumOf { it.second }
        if (total <= 0) return null
        var pick = rng.nextInt(total)
        for ((move, w) in candidates) {
            pick -= w
            if (pick < 0) return move
        }
        return candidates.first().first
    }

    fun isBookPosition(uciHistory: List<String>): Boolean {
        if (uciHistory.isEmpty() || uciHistory.size > 10) return false
        return NEXT_MOVE_MAP.containsKey(uciHistory.dropLast(1)) &&
            (NEXT_MOVE_MAP[uciHistory.dropLast(1)]?.any { it.first == uciHistory.last() } == true)
    }

    fun detectOpeningName(uciHistory: List<String>): String? {
        if (uciHistory.isEmpty()) return null
        var bestLen = 0
        var bestName: String? = null
        for ((line, name) in LINES) {
            if (line.size <= uciHistory.size && line.size > bestLen) {
                var matches = true
                for (i in line.indices) {
                    if (line[i] != uciHistory[i]) {
                        matches = false
                        break
                    }
                }
                if (matches) {
                    bestLen = line.size
                    bestName = name
                }
            }
        }
        return bestName
    }
}

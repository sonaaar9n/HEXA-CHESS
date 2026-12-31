package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_games")
data class SavedGameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val openingName: String,
    val whitePlayer: String,
    val blackPlayer: String,
    val resultToken: String,
    val resultReason: String,
    val uciMovesJoined: String, // space-separated UCI moves
    val sanMovesJoined: String, // space-separated SAN moves
    val pgn: String,
    val moveCount: Int,
    val whiteAccuracy: Int?,
    val blackAccuracy: Int?,
    val engineLabel: String,
    val playedAtMs: Long = System.currentTimeMillis()
) {
    val uciMoves: List<String>
        get() = if (uciMovesJoined.isBlank()) emptyList() else uciMovesJoined.split(" ")

    val sanMoves: List<String>
        get() = if (sanMovesJoined.isBlank()) emptyList() else sanMovesJoined.split(" ")
}

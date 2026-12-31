package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedGameDao {
    @Query("SELECT * FROM saved_games ORDER BY playedAtMs DESC")
    fun observeAll(): Flow<List<SavedGameEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(game: SavedGameEntity): Long

    @Query("UPDATE saved_games SET whiteAccuracy = :whiteAcc, blackAccuracy = :blackAcc WHERE id = :id")
    suspend fun updateAccuracy(id: Long, whiteAcc: Int, blackAcc: Int)

    @Query("DELETE FROM saved_games WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM saved_games")
    suspend fun deleteAll()
}

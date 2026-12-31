package com.example.data

import kotlinx.coroutines.flow.Flow

class ChessRepository(private val dao: SavedGameDao) {
    val savedGames: Flow<List<SavedGameEntity>> = dao.observeAll()

    suspend fun saveGame(entity: SavedGameEntity): Long = dao.insert(entity)

    suspend fun updateAccuracy(id: Long, whiteAccuracy: Int, blackAccuracy: Int) {
        dao.updateAccuracy(id, whiteAccuracy, blackAccuracy)
    }

    suspend fun deleteGame(id: Long) = dao.deleteById(id)

    suspend fun clearAll() = dao.deleteAll()
}

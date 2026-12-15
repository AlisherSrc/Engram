package com.example.engram.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Room DAO for persistent recall drill history and progress statistics.
 */
@Dao
interface RecallSessionDao {

    @Query("SELECT * FROM recall_sessions ORDER BY timestamp DESC")
    fun observeAllSessions(): Flow<List<RecallSessionEntity>>

    @Query("SELECT * FROM recall_sessions ORDER BY timestamp DESC")
    suspend fun getAllSessionsOnce(): List<RecallSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: RecallSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(sessions: List<RecallSessionEntity>)

    @Query("DELETE FROM recall_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: String)

    @Query("DELETE FROM recall_sessions")
    suspend fun clearAllSessions()
}

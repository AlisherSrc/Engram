package com.example.engram.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Room DAO persisting local-to-cloud synchronization status across restarts.
 */
@Dao
interface SyncStatusDao {

    @Query("SELECT * FROM sync_status WHERE id = 1 LIMIT 1")
    fun observeSyncStatus(): Flow<SyncStatusEntity?>

    @Query("SELECT * FROM sync_status WHERE id = 1 LIMIT 1")
    suspend fun getSyncStatusOnce(): SyncStatusEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSyncStatus(status: SyncStatusEntity)
}

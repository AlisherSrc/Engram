package com.example.engram.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Room DAO caching quotes fetched from the DummyJSON REST API for offline access
 * and staleness-aware refresh on the Discover screen.
 */
@Dao
interface CachedQuoteDao {

    @Query("SELECT * FROM cached_quotes ORDER BY orderIndex ASC")
    fun observeCachedQuotes(): Flow<List<CachedQuoteEntity>>

    @Query("SELECT * FROM cached_quotes ORDER BY orderIndex ASC")
    suspend fun getCachedQuotesOnce(): List<CachedQuoteEntity>

    @Query("SELECT MAX(cachedAt) FROM cached_quotes")
    suspend fun getLastCachedTimestamp(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(quotes: List<CachedQuoteEntity>)

    @Query("DELETE FROM cached_quotes")
    suspend fun clearAll()
}

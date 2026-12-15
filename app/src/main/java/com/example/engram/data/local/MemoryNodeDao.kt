package com.example.engram.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Room DAO providing complete CRUD and reactive Flow observation
 * for Vital Constants and Wordsmith Lexicon memory nodes.
 */
@Dao
interface MemoryNodeDao {

    // --- Vital Constants ---

    @Query("SELECT * FROM constants ORDER BY dateAdded DESC")
    fun observeAllConstants(): Flow<List<ConstantEntity>>

    @Query("SELECT * FROM constants ORDER BY dateAdded DESC")
    suspend fun getAllConstantsOnce(): List<ConstantEntity>

    @Query("SELECT COUNT(*) FROM constants WHERE masteryLevel < 3")
    suspend fun getReviewNeededConstantsCount(): Int

    @Query("DELETE FROM constants")
    suspend fun clearAllConstants()

    @Query("SELECT * FROM constants WHERE id = :id LIMIT 1")
    fun observeConstantById(id: String): Flow<ConstantEntity?>

    @Query("SELECT * FROM constants WHERE id = :id LIMIT 1")
    suspend fun getConstantById(id: String): ConstantEntity?

    @Query("SELECT COUNT(*) FROM constants")
    suspend fun getConstantsCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConstant(entity: ConstantEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConstants(entities: List<ConstantEntity>)

    @Update
    suspend fun updateConstant(entity: ConstantEntity)

    @Query("DELETE FROM constants WHERE id = :id")
    suspend fun deleteConstantById(id: String)

    // --- Wordsmith Lexicon ---

    @Query("SELECT * FROM lexicon_items ORDER BY dateAdded DESC")
    fun observeAllLexicon(): Flow<List<LexiconEntity>>

    @Query("SELECT * FROM lexicon_items ORDER BY dateAdded DESC")
    suspend fun getAllLexiconOnce(): List<LexiconEntity>

    @Query("SELECT COUNT(*) FROM lexicon_items WHERE masteryLevel < 3")
    suspend fun getReviewNeededLexiconCount(): Int

    @Query("DELETE FROM lexicon_items")
    suspend fun clearAllLexicon()

    @Query("SELECT * FROM lexicon_items WHERE id = :id LIMIT 1")
    fun observeLexiconById(id: String): Flow<LexiconEntity?>

    @Query("SELECT * FROM lexicon_items WHERE id = :id LIMIT 1")
    suspend fun getLexiconById(id: String): LexiconEntity?

    @Query("SELECT COUNT(*) FROM lexicon_items")
    suspend fun getLexiconCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLexicon(entity: LexiconEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLexiconItems(entities: List<LexiconEntity>)

    @Update
    suspend fun updateLexicon(entity: LexiconEntity)

    @Query("DELETE FROM lexicon_items WHERE id = :id")
    suspend fun deleteLexiconById(id: String)
}

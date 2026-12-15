package com.example.engram.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ConstantEntity::class,
        LexiconEntity::class,
        PalaceRoomEntity::class,
        PalaceNodeLinkEntity::class,
        RecallSessionEntity::class,
        CachedQuoteEntity::class,
        SyncStatusEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(EngramConverters::class)
abstract class EngramDatabase : RoomDatabase() {

    abstract fun memoryNodeDao(): MemoryNodeDao
    abstract fun palaceDao(): PalaceDao
    abstract fun recallSessionDao(): RecallSessionDao
    abstract fun cachedQuoteDao(): CachedQuoteDao
    abstract fun syncStatusDao(): SyncStatusDao

    companion object {
        /**
         * Explicit non-destructive Room migration from schema v1 to v2.
         * Preserves all existing user Constants, Lexicon items, Memory Palaces, links,
         * and Recall Sessions while adding offline API caching (`cached_quotes`)
         * and synchronization tracking (`sync_status`).
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_quotes` (
                        `id` INTEGER NOT NULL,
                        `quote` TEXT NOT NULL,
                        `author` TEXT NOT NULL,
                        `cachedAt` INTEGER NOT NULL,
                        `orderIndex` INTEGER NOT NULL,
                        `isRandomBatch` INTEGER NOT NULL,
                        `totalAvailable` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_status` (
                        `id` INTEGER NOT NULL,
                        `pendingChangesCount` INTEGER NOT NULL,
                        `lastSyncedAt` INTEGER,
                        `lastSyncMessage` TEXT NOT NULL,
                        `isSyncError` INTEGER NOT NULL,
                        `ownerUserId` TEXT,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: EngramDatabase? = null

        fun getInstance(context: Context): EngramDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EngramDatabase::class.java,
                    "engram_palace.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

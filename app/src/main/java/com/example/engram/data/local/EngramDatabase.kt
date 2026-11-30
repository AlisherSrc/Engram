package com.example.engram.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        ConstantEntity::class,
        LexiconEntity::class,
        PalaceRoomEntity::class,
        PalaceNodeLinkEntity::class,
        RecallSessionEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(EngramConverters::class)
abstract class EngramDatabase : RoomDatabase() {

    abstract fun memoryNodeDao(): MemoryNodeDao
    abstract fun palaceDao(): PalaceDao
    abstract fun recallSessionDao(): RecallSessionDao

    companion object {
        @Volatile
        private var INSTANCE: EngramDatabase? = null

        fun getInstance(context: Context): EngramDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EngramDatabase::class.java,
                    "engram_palace.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

package com.nonogram.logicpuzzle.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [PuzzleProgressEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class NonogramDatabase : RoomDatabase() {
    abstract fun puzzleProgressDao(): PuzzleProgressDao

    companion object {
        @Volatile
        private var INSTANCE: NonogramDatabase? = null

        fun getInstance(context: Context): NonogramDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NonogramDatabase::class.java,
                    "nonogram_offline.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}

package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [PuzzleProgressEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class PicrossDatabase : RoomDatabase() {
    abstract fun puzzleProgressDao(): PuzzleProgressDao

    companion object {
        @Volatile
        private var INSTANCE: PicrossDatabase? = null

        fun getInstance(context: Context): PicrossDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PicrossDatabase::class.java,
                    "picross_offline.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}

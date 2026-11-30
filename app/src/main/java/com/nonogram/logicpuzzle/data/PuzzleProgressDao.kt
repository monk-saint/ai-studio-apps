package com.nonogram.logicpuzzle.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PuzzleProgressDao {

    @Query("SELECT * FROM puzzle_progress ORDER BY lastPlayedEpochMs DESC")
    fun observeAllProgress(): Flow<List<PuzzleProgressEntity>>

    @Query("SELECT * FROM puzzle_progress WHERE puzzleId = :puzzleId LIMIT 1")
    suspend fun getProgressById(puzzleId: String): PuzzleProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(entity: PuzzleProgressEntity)

    @Query("DELETE FROM puzzle_progress WHERE puzzleId = :puzzleId")
    suspend fun deleteById(puzzleId: String)
}

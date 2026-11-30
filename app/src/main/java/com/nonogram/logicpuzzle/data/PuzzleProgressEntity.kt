package com.nonogram.logicpuzzle.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "puzzle_progress")
data class PuzzleProgressEntity(
    @PrimaryKey val puzzleId: String,
    val gridDimension: Int,
    val isProcedural: Boolean,
    val proceduralIndex: Int,
    val cellStatesSerialized: String,
    val elapsedSeconds: Int,
    val mistakesCount: Int,
    val hintsUsed: Int,
    val isCompleted: Boolean,
    val bestTimeSeconds: Int?,
    val bestStars: Int,
    val lastPlayedEpochMs: Long,
)

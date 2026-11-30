package com.nonogram.logicpuzzle.data

import com.nonogram.logicpuzzle.domain.CellState
import com.nonogram.logicpuzzle.domain.CuratedPuzzles
import com.nonogram.logicpuzzle.domain.GridSize
import com.nonogram.logicpuzzle.domain.ProceduralPuzzleGenerator
import com.nonogram.logicpuzzle.domain.PuzzleDefinition
import com.nonogram.logicpuzzle.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class NonogramRepository(
    private val dao: PuzzleProgressDao,
    private val settingsStore: SettingsStore,
) {
    val allProgressMap: Flow<Map<String, PuzzleProgressEntity>> =
        dao.observeAllProgress().map { list -> list.associateBy { it.puzzleId } }

    val settingsFlow: Flow<NonogramSettings> = settingsStore.settingsFlow

    fun resolvePuzzleById(puzzleId: String): PuzzleDefinition? {
        CuratedPuzzles.findById(puzzleId)?.let { return it }
        ProceduralPuzzleGenerator.parseId(puzzleId)?.let { (size, index) ->
            return ProceduralPuzzleGenerator.generate(size, index)
        }
        return null
    }

    fun getCuratedPuzzles(size: GridSize): List<PuzzleDefinition> = CuratedPuzzles.forSize(size)

    fun generateProceduralPuzzle(size: GridSize, levelNumber: Int): PuzzleDefinition =
        ProceduralPuzzleGenerator.generate(size, levelNumber)

    suspend fun loadProgress(puzzleId: String): PuzzleProgressEntity? =
        dao.getProgressById(puzzleId)

    suspend fun saveInProgress(
        puzzle: PuzzleDefinition,
        cells: List<CellState>,
        elapsedSeconds: Int,
        mistakesCount: Int,
        hintsUsed: Int,
        existing: PuzzleProgressEntity?,
    ) {
        val entity = PuzzleProgressEntity(
            puzzleId = puzzle.id,
            gridDimension = puzzle.dimension,
            isProcedural = puzzle.isProcedural,
            proceduralIndex = puzzle.proceduralIndex,
            cellStatesSerialized = CellState.serialize(cells),
            elapsedSeconds = elapsedSeconds,
            mistakesCount = mistakesCount,
            hintsUsed = hintsUsed,
            isCompleted = existing?.isCompleted ?: false,
            bestTimeSeconds = existing?.bestTimeSeconds,
            bestStars = existing?.bestStars ?: 0,
            lastPlayedEpochMs = System.currentTimeMillis(),
        )
        dao.upsertProgress(entity)
    }

    suspend fun saveCompletion(
        puzzle: PuzzleDefinition,
        cells: List<CellState>,
        elapsedSeconds: Int,
        mistakesCount: Int,
        hintsUsed: Int,
        starsEarned: Int,
        existing: PuzzleProgressEntity?,
    ) {
        val prevBestTime = existing?.bestTimeSeconds
        val bestTime = if (prevBestTime == null) elapsedSeconds else minOf(prevBestTime, elapsedSeconds)
        val bestStars = maxOf(existing?.bestStars ?: 0, starsEarned)
        val entity = PuzzleProgressEntity(
            puzzleId = puzzle.id,
            gridDimension = puzzle.dimension,
            isProcedural = puzzle.isProcedural,
            proceduralIndex = puzzle.proceduralIndex,
            cellStatesSerialized = CellState.serialize(cells),
            elapsedSeconds = elapsedSeconds,
            mistakesCount = mistakesCount,
            hintsUsed = hintsUsed,
            isCompleted = true,
            bestTimeSeconds = bestTime,
            bestStars = bestStars,
            lastPlayedEpochMs = System.currentTimeMillis(),
        )
        dao.upsertProgress(entity)
    }

    suspend fun setSoundEnabled(enabled: Boolean) = settingsStore.setSoundEnabled(enabled)
    suspend fun setHapticsEnabled(enabled: Boolean) = settingsStore.setHapticsEnabled(enabled)
    suspend fun setMistakesModeEnabled(enabled: Boolean) = settingsStore.setMistakesModeEnabled(enabled)
    suspend fun setAutoCrossCompletedLines(enabled: Boolean) =
        settingsStore.setAutoCrossCompletedLines(enabled)
    suspend fun setThemePreference(theme: ThemePreference) =
        settingsStore.setThemePreference(theme)

    suspend fun adjustFreeHints(delta: Int, maxCap: Int = 5) =
        settingsStore.adjustFreeHints(delta, maxCap)
}

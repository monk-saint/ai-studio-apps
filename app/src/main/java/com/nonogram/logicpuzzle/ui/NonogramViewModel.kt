package com.nonogram.logicpuzzle.ui

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nonogram.logicpuzzle.ads.AdAvailabilityState
import com.nonogram.logicpuzzle.ads.NonogramAdManager
import com.nonogram.logicpuzzle.audio.NonogramSoundEngine
import com.nonogram.logicpuzzle.data.NonogramDatabase
import com.nonogram.logicpuzzle.data.NonogramRepository
import com.nonogram.logicpuzzle.data.NonogramSettings
import com.nonogram.logicpuzzle.data.PuzzleProgressEntity
import com.nonogram.logicpuzzle.data.SettingsStore
import com.nonogram.logicpuzzle.domain.CellState
import com.nonogram.logicpuzzle.domain.CuratedPuzzles
import com.nonogram.logicpuzzle.domain.GridSize
import com.nonogram.logicpuzzle.domain.InputMode
import com.nonogram.logicpuzzle.domain.LineClueState
import com.nonogram.logicpuzzle.domain.NonogramEngine
import com.nonogram.logicpuzzle.domain.ProceduralPuzzleGenerator
import com.nonogram.logicpuzzle.domain.PuzzleDefinition
import com.nonogram.logicpuzzle.ui.theme.ThemePreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

enum class AppScreen {
    HOME,
    GAME,
}

data class GameUiState(
    val puzzle: PuzzleDefinition,
    val cells: List<CellState>,
    val rowClueStates: List<LineClueState>,
    val colClueStates: List<LineClueState>,
    val inputMode: InputMode = InputMode.FILL,
    val elapsedSeconds: Int = 0,
    val mistakesCount: Int = 0,
    val maxLives: Int = 3,
    val hintsUsed: Int = 0,
    val canUndo: Boolean = false,
    val isSolved: Boolean = false,
    val isGameOver: Boolean = false,
    val showVictoryModal: Boolean = false,
    val showColorReveal: Boolean = true,
    val starsEarned: Int = 3,
    val accuracyPercent: Int = 100,
    val hintHighlightIndex: Int? = null,
    val hintMessage: String? = null,
    val errorFlashIndex: Int? = null,
    val errorFlashSeq: Int = 0,
) {
    val filledCorrectOrTotalProgress: Float
        get() {
            val target = puzzle.totalFilledTarget.coerceAtLeast(1)
            val filled = cells.count { it == CellState.FILLED }
            return (filled.toFloat() / target.toFloat()).coerceIn(0f, 1f)
        }

    val livesRemaining: Int
        get() = (maxLives - mistakesCount).coerceAtLeast(0)
}

class NonogramViewModel(application: Application) : AndroidViewModel(application) {

    private val database = NonogramDatabase.getInstance(application)
    private val settingsStore = SettingsStore(application)
    private val repository = NonogramRepository(database.puzzleProgressDao(), settingsStore)
    private val soundEngine = NonogramSoundEngine()
    private val adManager = NonogramAdManager(application)

    val settings: StateFlow<NonogramSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = NonogramSettings(),
    )

    val allProgress: StateFlow<Map<String, PuzzleProgressEntity>> = repository.allProgressMap.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyMap(),
    )

    val adAvailability: StateFlow<AdAvailabilityState> = adManager.availability

    private val _currentScreen = MutableStateFlow(AppScreen.HOME)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    // 10x10 is the default standard grid size
    private val _selectedSize = MutableStateFlow(GridSize.MEDIUM_10)
    val selectedSize: StateFlow<GridSize> = _selectedSize.asStateFlow()

    private val _extraProceduralCount = MutableStateFlow(
        mapOf(
            GridSize.SMALL_5 to 6,
            GridSize.MEDIUM_10 to 6,
            GridSize.LARGE_15 to 6,
        ),
    )
    val extraProceduralCount: StateFlow<Map<GridSize, Int>> = _extraProceduralCount.asStateFlow()

    private val _gameState = MutableStateFlow<GameUiState?>(null)
    val gameState: StateFlow<GameUiState?> = _gameState.asStateFlow()

    private val _showSettingsSheet = MutableStateFlow(false)
    val showSettingsSheet: StateFlow<Boolean> = _showSettingsSheet.asStateFlow()

    private val _showResetDialog = MutableStateFlow(false)
    val showResetDialog: StateFlow<Boolean> = _showResetDialog.asStateFlow()

    private val _showHintAdDialog = MutableStateFlow(false)
    val showHintAdDialog: StateFlow<Boolean> = _showHintAdDialog.asStateFlow()

    private val _adFeedbackMessage = MutableStateFlow<String?>(null)
    val adFeedbackMessage: StateFlow<String?> = _adFeedbackMessage.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val undoStack = ArrayDeque<List<CellState>>()
    private var strokeStartSnapshot: List<CellState>? = null
    private var strokeMutated = false
    private var timerJob: Job? = null
    private var hintClearJob: Job? = null
    private var errorClearJob: Job? = null
    private var adFeedbackJob: Job? = null
    private var cachedProcedural = mutableMapOf<String, PuzzleDefinition>()

    init {
        adManager.initialize()
        viewModelScope.launch {
            settings.collect { s ->
                soundEngine.enabled = s.soundEnabled
            }
        }
    }

    fun selectGridSize(size: GridSize) {
        _selectedSize.value = size
    }

    /**
     * Switches grid size directly from the GameScreen top bar, saving current progress
     * and launching the next unsolved puzzle of [size].
     */
    fun switchGridSizeInGame(size: GridSize) {
        if (_gameState.value?.puzzle?.size == size) return
        persistCurrentGameSnapshot()
        _selectedSize.value = size
        val progress = allProgress.value
        val curated = CuratedPuzzles.forSize(size)
        val firstUnsolved = curated.firstOrNull { progress[it.id]?.isCompleted != true }
        if (firstUnsolved != null) {
            openPuzzle(firstUnsolved)
        } else {
            var nextProc = 1
            while (progress[ProceduralPuzzleGenerator.puzzleId(size, nextProc)]?.isCompleted == true) {
                nextProc++
            }
            openProceduralPuzzle(size, nextProc)
        }
    }

    fun openSettings() {
        _showSettingsSheet.value = true
    }

    fun closeSettings() {
        _showSettingsSheet.value = false
    }

    fun requestResetDialog() {
        _showResetDialog.value = true
    }

    fun dismissResetDialog() {
        _showResetDialog.value = false
    }

    fun dismissHintAdDialog() {
        _showHintAdDialog.value = false
    }

    fun getProceduralPreview(size: GridSize, levelNumber: Int): PuzzleDefinition {
        val key = ProceduralPuzzleGenerator.puzzleId(size, levelNumber)
        return cachedProcedural.getOrPut(key) {
            repository.generateProceduralPuzzle(size, levelNumber)
        }
    }

    fun expandProceduralList(size: GridSize) {
        _extraProceduralCount.update { current ->
            val next = (current[size] ?: 6) + 6
            current + (size to next)
        }
    }

    fun openPuzzleById(puzzleId: String) {
        viewModelScope.launch {
            _isGenerating.value = true
            val puzzle = withContext(Dispatchers.Default) {
                cachedProcedural[puzzleId] ?: repository.resolvePuzzleById(puzzleId)?.also {
                    if (it.isProcedural) cachedProcedural[puzzleId] = it
                }
            }
            _isGenerating.value = false
            if (puzzle != null) {
                openPuzzle(puzzle)
            }
        }
    }

    fun openProceduralPuzzle(size: GridSize, levelNumber: Int) {
        viewModelScope.launch {
            _isGenerating.value = true
            val key = ProceduralPuzzleGenerator.puzzleId(size, levelNumber)
            val puzzle = withContext(Dispatchers.Default) {
                cachedProcedural.getOrPut(key) {
                    repository.generateProceduralPuzzle(size, levelNumber)
                }
            }
            _isGenerating.value = false
            openPuzzle(puzzle)
        }
    }

    fun openPuzzle(puzzle: PuzzleDefinition) {
        viewModelScope.launch {
            val saved = repository.loadProgress(puzzle.id)
            val totalCells = puzzle.dimension * puzzle.dimension
            val restoredCells = if (saved != null && !saved.isCompleted) {
                CellState.deserialize(saved.cellStatesSerialized, totalCells)
            } else {
                List(totalCells) { CellState.EMPTY }
            }

            val restoredElapsed = if (saved != null && !saved.isCompleted) saved.elapsedSeconds else 0
            val restoredMistakes = if (saved != null && !saved.isCompleted) saved.mistakesCount else 0
            val restoredHints = if (saved != null && !saved.isCompleted) saved.hintsUsed else 0

            undoStack.clear()
            strokeStartSnapshot = null
            strokeMutated = false

            val rowStates = NonogramEngine.evaluateAllRows(puzzle, restoredCells)
            val colStates = NonogramEngine.evaluateAllCols(puzzle, restoredCells)

            _selectedSize.value = puzzle.size
            _gameState.value = GameUiState(
                puzzle = puzzle,
                cells = restoredCells,
                rowClueStates = rowStates,
                colClueStates = colStates,
                inputMode = InputMode.FILL,
                elapsedSeconds = restoredElapsed,
                mistakesCount = restoredMistakes,
                hintsUsed = restoredHints,
                canUndo = false,
                isSolved = false,
                isGameOver = settings.value.mistakesModeEnabled && restoredMistakes >= 3,
                showVictoryModal = false,
                showColorReveal = true,
            )
            _currentScreen.value = AppScreen.GAME
            adManager.preloadAll()
            startTimer()
        }
    }

    fun navigateHome() {
        persistCurrentGameSnapshot()
        stopTimer()
        _currentScreen.value = AppScreen.HOME
    }

    fun setInputMode(mode: InputMode) {
        _gameState.update { state -> state?.copy(inputMode = mode) }
    }

    fun toggleVictoryColorReveal() {
        _gameState.update { state -> state?.copy(showColorReveal = !state.showColorReveal) }
    }

    fun dismissVictoryModal() {
        _gameState.update { state -> state?.copy(showVictoryModal = false) }
    }

    fun reopenVictoryModal() {
        _gameState.update { state ->
            if (state != null && state.isSolved) state.copy(showVictoryModal = true) else state
        }
    }

    fun beginStroke() {
        val state = _gameState.value ?: return
        if (state.isSolved || state.isGameOver) return
        strokeStartSnapshot = state.cells
        strokeMutated = false
    }

    /**
     * Applies [targetState] to cell ([row], [col]) as part of a tap or axis-locked drag stroke.
     * Returns true if a mistake occurred (for haptic feedback).
     */
    fun applyCellTarget(
        row: Int,
        col: Int,
        targetState: CellState,
        stepInStroke: Int,
    ): Boolean {
        val state = _gameState.value ?: return false
        if (state.isSolved || state.isGameOver) return false

        val n = state.puzzle.dimension
        if (row !in 0 until n || col !in 0 until n) return false
        val idx = row * n + col
        val current = state.cells[idx]
        if (current == targetState) return false

        val mistakesEnabled = settings.value.mistakesModeEnabled
        if (mistakesEnabled && targetState == CellState.FILLED && !state.puzzle.solution[idx]) {
            val updatedCells = state.cells.toMutableList()
            updatedCells[idx] = CellState.CROSSED
            val newMistakes = state.mistakesCount + 1
            val isNowGameOver = newMistakes >= state.maxLives
            strokeMutated = true

            val rowStates = NonogramEngine.evaluateAllRows(state.puzzle, updatedCells)
            val colStates = NonogramEngine.evaluateAllCols(state.puzzle, updatedCells)

            soundEngine.playMistake()
            _gameState.value = state.copy(
                cells = updatedCells,
                rowClueStates = rowStates,
                colClueStates = colStates,
                mistakesCount = newMistakes,
                isGameOver = isNowGameOver,
                errorFlashIndex = idx,
                errorFlashSeq = state.errorFlashSeq + 1,
            )
            scheduleClearErrorFlash()
            if (isNowGameOver) {
                adManager.loadReviveRewarded()
                stopTimer()
                persistCurrentGameSnapshot()
            }
            return true
        }

        val mutable = state.cells.toMutableList()
        mutable[idx] = targetState
        strokeMutated = true

        val prevRowComplete = state.rowClueStates[row].isLineComplete
        val prevColComplete = state.colClueStates[col].isLineComplete

        var evaluatedCells: List<CellState> = mutable
        var newRowStates = NonogramEngine.evaluateAllRows(state.puzzle, evaluatedCells)
        var newColStates = NonogramEngine.evaluateAllCols(state.puzzle, evaluatedCells)

        val newlyCompletedLine =
            (!prevRowComplete && newRowStates[row].isLineComplete) ||
                (!prevColComplete && newColStates[col].isLineComplete)

        if (newlyCompletedLine && settings.value.autoCrossCompletedLines) {
            evaluatedCells = NonogramEngine.autoCrossCompletedLines(state.puzzle, evaluatedCells)
            newRowStates = NonogramEngine.evaluateAllRows(state.puzzle, evaluatedCells)
            newColStates = NonogramEngine.evaluateAllCols(state.puzzle, evaluatedCells)
        }

        val solvedNow = NonogramEngine.isPuzzleSolved(state.puzzle, evaluatedCells)
        if (solvedNow) {
            handlePuzzleSolved(
                previousState = state,
                solvedCells = evaluatedCells,
            )
            return false
        }

        when {
            newlyCompletedLine -> soundEngine.playLineComplete()
            targetState == CellState.FILLED -> soundEngine.playFill(stepInStroke)
            targetState == CellState.CROSSED -> soundEngine.playCross()
            else -> soundEngine.playErase()
        }

        _gameState.value = state.copy(
            cells = evaluatedCells,
            rowClueStates = newRowStates,
            colClueStates = newColStates,
            hintHighlightIndex = if (state.hintHighlightIndex == idx) null else state.hintHighlightIndex,
        )
        return false
    }

    fun endStroke() {
        val snapshot = strokeStartSnapshot
        val current = _gameState.value
        if (snapshot != null && strokeMutated && current != null && snapshot != current.cells) {
            undoStack.addLast(snapshot)
            if (undoStack.size > 60) undoStack.removeFirst()
            _gameState.update { it?.copy(canUndo = undoStack.isNotEmpty()) }
            persistCurrentGameSnapshot()
        }
        strokeStartSnapshot = null
        strokeMutated = false
    }

    fun undo() {
        val state = _gameState.value ?: return
        if (state.isSolved || state.isGameOver || undoStack.isEmpty()) return
        val previous = undoStack.removeLast()
        val rowStates = NonogramEngine.evaluateAllRows(state.puzzle, previous)
        val colStates = NonogramEngine.evaluateAllCols(state.puzzle, previous)
        soundEngine.playErase()
        _gameState.value = state.copy(
            cells = previous,
            rowClueStates = rowStates,
            colClueStates = colStates,
            canUndo = undoStack.isNotEmpty(),
            hintHighlightIndex = null,
            hintMessage = null,
        )
        persistCurrentGameSnapshot()
    }

    /**
     * Uses 1 free hint if available; otherwise opens the Rewarded Video Hint dialog
     * so players can watch a short ad for a free hint.
     */
    fun onHintClicked() {
        val state = _gameState.value ?: return
        if (state.isSolved || state.isGameOver) return

        if (settings.value.freeHintsRemaining > 0) {
            viewModelScope.launch { repository.adjustFreeHints(-1) }
            applyHintImmediate()
        } else {
            adManager.loadHintRewarded()
            _showHintAdDialog.value = true
        }
    }

    fun watchHintRewardedAd(activity: Activity?) {
        adManager.showHintRewardedAd(
            activity = activity,
            onRewardEarned = {
                _showHintAdDialog.value = false
                applyHintImmediate()
            },
            onUnavailable = {
                _showHintAdDialog.value = false
                showAdFeedback("No reward ad ready right now. Finish a puzzle to earn a free hint!")
            },
        )
    }

    fun watchReviveRewardedAd(activity: Activity?) {
        adManager.showReviveRewardedAd(
            activity = activity,
            onRewardEarned = {
                reviveWithOneHeart()
            },
            onUnavailable = {
                showAdFeedback("Revive ad unavailable offline — you can Restart or switch to Relaxed Mode.")
            },
        )
    }

    private fun reviveWithOneHeart() {
        val state = _gameState.value ?: return
        soundEngine.playHint()
        _gameState.value = state.copy(
            mistakesCount = (state.maxLives - 1).coerceAtLeast(0),
            isGameOver = false,
            hintMessage = "Revived! +1 Heart restored",
        )
        scheduleClearHintHighlight()
        startTimer()
        persistCurrentGameSnapshot()
    }

    private fun applyHintImmediate() {
        val state = _gameState.value ?: return
        if (state.isSolved || state.isGameOver) return

        val hint = NonogramEngine.findHint(state.puzzle, state.cells) ?: return
        undoStack.addLast(state.cells)
        if (undoStack.size > 60) undoStack.removeFirst()

        val mutable = state.cells.toMutableList()
        mutable[hint.index] = hint.targetState

        var evaluatedCells: List<CellState> = mutable
        if (settings.value.autoCrossCompletedLines) {
            evaluatedCells = NonogramEngine.autoCrossCompletedLines(state.puzzle, evaluatedCells)
        }

        val rowStates = NonogramEngine.evaluateAllRows(state.puzzle, evaluatedCells)
        val colStates = NonogramEngine.evaluateAllCols(state.puzzle, evaluatedCells)
        val newHintsUsed = state.hintsUsed + 1

        val solvedNow = NonogramEngine.isPuzzleSolved(state.puzzle, evaluatedCells)
        if (solvedNow) {
            handlePuzzleSolved(
                previousState = state.copy(hintsUsed = newHintsUsed, canUndo = true),
                solvedCells = evaluatedCells,
            )
            return
        }

        soundEngine.playHint()
        val message = if (hint.wasMistakeFix) {
            "Fixed a misplaced mark at Row ${hint.row + 1}, Col ${hint.col + 1}"
        } else {
            "Revealed a cell at Row ${hint.row + 1}, Col ${hint.col + 1}"
        }
        _gameState.value = state.copy(
            cells = evaluatedCells,
            rowClueStates = rowStates,
            colClueStates = colStates,
            hintsUsed = newHintsUsed,
            canUndo = undoStack.isNotEmpty(),
            hintHighlightIndex = hint.index,
            hintMessage = message,
        )
        scheduleClearHintHighlight()
        persistCurrentGameSnapshot()
    }

    fun resetCurrentPuzzle() {
        val state = _gameState.value ?: return
        val n = state.puzzle.dimension
        val blank = List(n * n) { CellState.EMPTY }
        undoStack.clear()
        strokeStartSnapshot = null
        strokeMutated = false
        _showResetDialog.value = false

        val rowStates = NonogramEngine.evaluateAllRows(state.puzzle, blank)
        val colStates = NonogramEngine.evaluateAllCols(state.puzzle, blank)

        soundEngine.playErase()
        _gameState.value = state.copy(
            cells = blank,
            rowClueStates = rowStates,
            colClueStates = colStates,
            elapsedSeconds = 0,
            mistakesCount = 0,
            hintsUsed = 0,
            canUndo = false,
            isSolved = false,
            isGameOver = false,
            showVictoryModal = false,
            hintHighlightIndex = null,
            hintMessage = null,
            errorFlashIndex = null,
        )
        startTimer()
        persistCurrentGameSnapshot()
    }

    fun continueInRelaxedMode() {
        viewModelScope.launch {
            repository.setMistakesModeEnabled(false)
            _gameState.update { state -> state?.copy(isGameOver = false) }
            startTimer()
        }
    }

    fun openNextPuzzleWithAd(activity: Activity?) {
        _gameState.update { it?.copy(showVictoryModal = false) }
        adManager.showAfterGameInterstitialIfReady(activity) {
            openNextPuzzle()
        }
    }

    fun openNextPuzzle() {
        val current = _gameState.value?.puzzle ?: return
        if (!current.isProcedural) {
            val pack = CuratedPuzzles.forSize(current.size)
            val idx = pack.indexOfFirst { it.id == current.id }
            if (idx >= 0 && idx + 1 < pack.size) {
                openPuzzle(pack[idx + 1])
            } else {
                openProceduralPuzzle(current.size, 1)
            }
        } else {
            openProceduralPuzzle(current.size, current.proceduralIndex + 1)
        }
    }

    // Settings updates
    fun toggleSound() {
        viewModelScope.launch { repository.setSoundEnabled(!settings.value.soundEnabled) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setSoundEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setHapticsEnabled(enabled) }
    }

    fun setMistakesModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setMistakesModeEnabled(enabled)
            if (!enabled) {
                _gameState.update { state -> state?.copy(isGameOver = false) }
                if (_currentScreen.value == AppScreen.GAME) startTimer()
            }
        }
    }

    fun setAutoCrossCompletedLines(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoCrossCompletedLines(enabled) }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch { repository.setThemePreference(theme) }
    }

    private fun handlePuzzleSolved(
        previousState: GameUiState,
        solvedCells: List<CellState>,
    ) {
        stopTimer()
        val finalCells = solvedCells.map { if (it == CellState.EMPTY) CellState.CROSSED else it }
        val rowStates = NonogramEngine.evaluateAllRows(previousState.puzzle, finalCells)
        val colStates = NonogramEngine.evaluateAllCols(previousState.puzzle, finalCells)

        val penalties = previousState.mistakesCount + previousState.hintsUsed
        val stars = when {
            penalties == 0 -> 3
            penalties <= 2 -> 2
            else -> 1
        }
        val denom = (previousState.puzzle.totalFilledTarget + penalties).coerceAtLeast(1)
        val accuracy = ((previousState.puzzle.totalFilledTarget.toFloat() / denom.toFloat()) * 100f)
            .roundToInt()
            .coerceIn(0, 100)

        soundEngine.playWin()

        _gameState.value = previousState.copy(
            cells = finalCells,
            rowClueStates = rowStates,
            colClueStates = colStates,
            isSolved = true,
            isGameOver = false,
            showVictoryModal = true,
            showColorReveal = true,
            starsEarned = stars,
            accuracyPercent = accuracy,
            canUndo = false,
            hintHighlightIndex = null,
            hintMessage = null,
        )

        viewModelScope.launch {
            // Replenish +1 free hint (up to 3) on completion so offline players always earn hints
            if (settings.value.freeHintsRemaining < 3) {
                repository.adjustFreeHints(delta = 1, maxCap = 3)
            }
            val existing = allProgress.value[previousState.puzzle.id]
            repository.saveCompletion(
                puzzle = previousState.puzzle,
                cells = finalCells,
                elapsedSeconds = previousState.elapsedSeconds,
                mistakesCount = previousState.mistakesCount,
                hintsUsed = previousState.hintsUsed,
                starsEarned = stars,
                existing = existing,
            )
        }
    }

    private fun persistCurrentGameSnapshot() {
        val state = _gameState.value ?: return
        if (state.isSolved) return
        viewModelScope.launch {
            val existing = allProgress.value[state.puzzle.id]
            repository.saveInProgress(
                puzzle = state.puzzle,
                cells = state.cells,
                elapsedSeconds = state.elapsedSeconds,
                mistakesCount = state.mistakesCount,
                hintsUsed = state.hintsUsed,
                existing = existing,
            )
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val state = _gameState.value
                val paused = _currentScreen.value != AppScreen.GAME ||
                    state == null ||
                    state.isSolved ||
                    state.isGameOver ||
                    _showSettingsSheet.value ||
                    _showResetDialog.value ||
                    _showHintAdDialog.value
                if (!paused) {
                    _gameState.update { s ->
                        if (s != null && !s.isSolved && !s.isGameOver) {
                            s.copy(elapsedSeconds = s.elapsedSeconds + 1)
                        } else {
                            s
                        }
                    }
                    val elapsed = _gameState.value?.elapsedSeconds ?: 0
                    if (elapsed > 0 && elapsed % 10 == 0) {
                        persistCurrentGameSnapshot()
                    }
                }
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun scheduleClearHintHighlight() {
        hintClearJob?.cancel()
        hintClearJob = viewModelScope.launch {
            delay(2800L)
            _gameState.update { it?.copy(hintHighlightIndex = null, hintMessage = null) }
        }
    }

    private fun scheduleClearErrorFlash() {
        errorClearJob?.cancel()
        errorClearJob = viewModelScope.launch {
            delay(550L)
            _gameState.update { it?.copy(errorFlashIndex = null) }
        }
    }

    private fun showAdFeedback(message: String) {
        _adFeedbackMessage.value = message
        adFeedbackJob?.cancel()
        adFeedbackJob = viewModelScope.launch {
            delay(3600L)
            _adFeedbackMessage.value = null
        }
    }

    override fun onCleared() {
        persistCurrentGameSnapshot()
        stopTimer()
        soundEngine.release()
        super.onCleared()
    }
}

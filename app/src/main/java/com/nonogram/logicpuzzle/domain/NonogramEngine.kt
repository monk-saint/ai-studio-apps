package com.nonogram.logicpuzzle.domain

/**
 * Pure, dependency-free Nonogram logic puzzle rule engine:
 * - Row & column clue calculation
 * - Per-clue and whole-line satisfaction tracking
 * - Win-state verification
 * - Smart hint & mistake finder
 * - Fast line-logic deduction solver for verifying procedural puzzles
 */
object NonogramEngine {

    /** Computes contiguous filled run lengths for a boolean line, or [0] if none. */
    fun computeClues(line: List<Boolean>): List<Int> {
        val runs = mutableListOf<Int>()
        var current = 0
        for (filled in line) {
            if (filled) {
                current++
            } else if (current > 0) {
                runs.add(current)
                current = 0
            }
        }
        if (current > 0) runs.add(current)
        return if (runs.isEmpty()) listOf(0) else runs
    }

    /** Computes contiguous FILLED run lengths from player cell states, or [0] if none. */
    fun computePlayerRuns(line: List<CellState>): List<Int> {
        val runs = mutableListOf<Int>()
        var current = 0
        for (cell in line) {
            if (cell == CellState.FILLED) {
                current++
            } else if (current > 0) {
                runs.add(current)
                current = 0
            }
        }
        if (current > 0) runs.add(current)
        return if (runs.isEmpty()) listOf(0) else runs
    }

    /**
     * Evaluates a single row or column against its target clues.
     * - When the player's filled runs match [targetClues] exactly, all clues are matched
     *   and [LineClueState.isLineComplete] is true.
     * - While solving, completed edge runs bounded by borders or X-marks also dim individually
     *   so players can scan faster.
     */
    fun evaluateLineClues(
        targetClues: List<Int>,
        playerLine: List<CellState>,
    ): LineClueState {
        val playerRuns = computePlayerRuns(playerLine)

        // Special case: empty line clue [0]
        if (targetClues.size == 1 && targetClues[0] == 0) {
            val hasAnyFilled = playerLine.any { it == CellState.FILLED }
            val allCrossed = playerLine.all { it == CellState.CROSSED }
            return LineClueState(
                clues = listOf(ClueNumber(0, isMatched = !hasAnyFilled && allCrossed)),
                isLineComplete = !hasAnyFilled && allCrossed,
                hasError = hasAnyFilled,
            )
        }

        // Exact line completion check
        if (playerRuns == targetClues) {
            return LineClueState(
                clues = targetClues.map { ClueNumber(it, isMatched = true) },
                isLineComplete = true,
                hasError = false,
            )
        }

        val targetTotal = targetClues.sum()
        val playerTotal = playerLine.count { it == CellState.FILLED }
        val maxTarget = targetClues.maxOrNull() ?: 0
        val maxPlayer = playerRuns.maxOrNull() ?: 0
        val hasError = playerTotal > targetTotal || maxPlayer > maxTarget

        val matched = BooleanArray(targetClues.size)

        // Match bounded runs from left edge until first EMPTY cell
        var clueIdxLeft = 0
        var i = 0
        while (i < playerLine.size && clueIdxLeft < targetClues.size) {
            when (playerLine[i]) {
                CellState.CROSSED -> i++
                CellState.EMPTY -> break
                CellState.FILLED -> {
                    var runLen = 0
                    while (i < playerLine.size && playerLine[i] == CellState.FILLED) {
                        runLen++
                        i++
                    }
                    // Only confirm run if terminated by border or X-mark
                    val boundedRight = i >= playerLine.size || playerLine[i] == CellState.CROSSED
                    if (boundedRight && runLen == targetClues[clueIdxLeft]) {
                        matched[clueIdxLeft] = true
                        clueIdxLeft++
                    } else {
                        break
                    }
                }
            }
        }

        // Match bounded runs from right edge until first EMPTY cell
        var clueIdxRight = targetClues.lastIndex
        var j = playerLine.lastIndex
        while (j >= 0 && clueIdxRight >= clueIdxLeft) {
            when (playerLine[j]) {
                CellState.CROSSED -> j--
                CellState.EMPTY -> break
                CellState.FILLED -> {
                    var runLen = 0
                    while (j >= 0 && playerLine[j] == CellState.FILLED) {
                        runLen++
                        j--
                    }
                    val boundedLeft = j < 0 || playerLine[j] == CellState.CROSSED
                    if (boundedLeft && runLen == targetClues[clueIdxRight]) {
                        matched[clueIdxRight] = true
                        clueIdxRight--
                    } else {
                        break
                    }
                }
            }
        }

        return LineClueState(
            clues = targetClues.mapIndexed { idx, value -> ClueNumber(value, matched[idx]) },
            isLineComplete = false,
            hasError = hasError,
        )
    }

    /** Evaluates all rows for the given board. */
    fun evaluateAllRows(
        puzzle: PuzzleDefinition,
        cells: List<CellState>,
    ): List<LineClueState> {
        val n = puzzle.dimension
        return List(n) { r ->
            val rowSlice = cells.subList(r * n, r * n + n)
            evaluateLineClues(puzzle.rowClues[r], rowSlice)
        }
    }

    /** Evaluates all columns for the given board. */
    fun evaluateAllCols(
        puzzle: PuzzleDefinition,
        cells: List<CellState>,
    ): List<LineClueState> {
        val n = puzzle.dimension
        return List(n) { c ->
            val colSlice = List(n) { r -> cells[r * n + c] }
            evaluateLineClues(puzzle.colClues[c], colSlice)
        }
    }

    /**
     * Checks if every single row clue and column clue is satisfied by the player's filled cells.
     * Accepting any clue-valid solution guarantees the player is never blocked on symmetric sub-grids.
     */
    fun isPuzzleSolved(
        puzzle: PuzzleDefinition,
        cells: List<CellState>,
    ): Boolean {
        val n = puzzle.dimension
        for (r in 0 until n) {
            val rowSlice = cells.subList(r * n, r * n + n)
            if (computePlayerRuns(rowSlice) != puzzle.rowClues[r]) return false
        }
        for (c in 0 until n) {
            val colSlice = List(n) { r -> cells[r * n + c] }
            if (computePlayerRuns(colSlice) != puzzle.colClues[c]) return false
        }
        return true
    }

    /**
     * Automatically marks remaining EMPTY cells as CROSSED in any row or column whose
     * filled runs exactly satisfy its target clues.
     */
    fun autoCrossCompletedLines(
        puzzle: PuzzleDefinition,
        cells: List<CellState>,
    ): List<CellState> {
        val n = puzzle.dimension
        val mutable = cells.toMutableList()
        var changed = false

        for (r in 0 until n) {
            val rowSlice = List(n) { c -> mutable[r * n + c] }
            if (computePlayerRuns(rowSlice) == puzzle.rowClues[r]) {
                for (c in 0 until n) {
                    val idx = r * n + c
                    if (mutable[idx] == CellState.EMPTY) {
                        mutable[idx] = CellState.CROSSED
                        changed = true
                    }
                }
            }
        }
        for (c in 0 until n) {
            val colSlice = List(n) { r -> mutable[r * n + c] }
            if (computePlayerRuns(colSlice) == puzzle.colClues[c]) {
                for (r in 0 until n) {
                    val idx = r * n + c
                    if (mutable[idx] == CellState.EMPTY) {
                        mutable[idx] = CellState.CROSSED
                        changed = true
                    }
                }
            }
        }
        return if (changed) mutable else cells
    }

    /**
     * Finds the best hint:
     * 1. First fixes any incorrect player mark (filled empty cell or crossed filled cell).
     * 2. Otherwise reveals an unrevealed filled cell on the line closest to completion.
     */
    fun findHint(
        puzzle: PuzzleDefinition,
        cells: List<CellState>,
    ): HintResult? {
        val n = puzzle.dimension
        val sol = puzzle.solution

        // 1. Check wrongly filled cells first
        for (i in sol.indices) {
            if (!sol[i] && cells[i] == CellState.FILLED) {
                return HintResult(i, i / n, i % n, CellState.CROSSED, wasMistakeFix = true)
            }
        }
        // 2. Check wrongly crossed cells
        for (i in sol.indices) {
            if (sol[i] && cells[i] == CellState.CROSSED) {
                return HintResult(i, i / n, i % n, CellState.FILLED, wasMistakeFix = true)
            }
        }

        // 3. Pick an unrevealed true cell from the row/col closest to finishing
        val remainingRow = IntArray(n)
        val remainingCol = IntArray(n)
        for (r in 0 until n) {
            for (c in 0 until n) {
                val idx = r * n + c
                if (sol[idx] && cells[idx] != CellState.FILLED) {
                    remainingRow[r]++
                    remainingCol[c]++
                }
            }
        }

        var bestIdx = -1
        var bestScore = Int.MAX_VALUE
        for (r in 0 until n) {
            for (c in 0 until n) {
                val idx = r * n + c
                if (sol[idx] && cells[idx] == CellState.EMPTY) {
                    val score = minOf(remainingRow[r], remainingCol[c]) * 100 +
                        (remainingRow[r] + remainingCol[c])
                    if (score < bestScore) {
                        bestScore = score
                        bestIdx = idx
                    }
                }
            }
        }

        if (bestIdx >= 0) {
            return HintResult(
                index = bestIdx,
                row = bestIdx / n,
                col = bestIdx % n,
                targetState = CellState.FILLED,
                wasMistakeFix = false,
            )
        }
        return null
    }

    /**
     * Iterative pure line-logic Nonogram solver.
     * Returns the fraction of cells (0.0..1.0) deterministically deducible by row/column
     * overlap logic alone (1.0 == 100% uniquely line-solvable without guessing).
     */
    fun computeLineSolvabilityRatio(solution: List<Boolean>, n: Int): Float {
        val rowClues = List(n) { r ->
            computeClues(List(n) { c -> solution[r * n + c] })
        }
        val colClues = List(n) { c ->
            computeClues(List(n) { r -> solution[r * n + c] })
        }

        // -1 = unknown, 0 = empty, 1 = filled
        val grid = IntArray(n * n) { -1 }
        val lineBuf = IntArray(n)

        var progress = true
        var iterations = 0
        while (progress && iterations < n * 4) {
            progress = false
            iterations++

            // Deduce rows
            for (r in 0 until n) {
                for (c in 0 until n) lineBuf[c] = grid[r * n + c]
                val deduced = deduceLine(lineBuf, rowClues[r]) ?: return 0f
                for (c in 0 until n) {
                    if (grid[r * n + c] == -1 && deduced[c] != -1) {
                        grid[r * n + c] = deduced[c]
                        progress = true
                    }
                }
            }

            // Deduce columns
            for (c in 0 until n) {
                for (r in 0 until n) lineBuf[r] = grid[r * n + c]
                val deduced = deduceLine(lineBuf, colClues[c]) ?: return 0f
                for (r in 0 until n) {
                    if (grid[r * n + c] == -1 && deduced[r] != -1) {
                        grid[r * n + c] = deduced[r]
                        progress = true
                    }
                }
            }
        }

        val knownCount = grid.count { it != -1 }
        return knownCount.toFloat() / (n * n).toFloat()
    }

    /**
     * Exact O(N * K) dynamic-programming line deducer.
     * Computes which cells MUST be filled (1) or MUST be empty (0) across all valid placements
     * of [clues] consistent with [current] (-1 unknown, 0 empty, 1 filled).
     */
    private fun deduceLine(current: IntArray, rawClues: List<Int>): IntArray? {
        val n = current.size
        val clues = if (rawClues.size == 1 && rawClues[0] == 0) emptyList() else rawClues
        val k = clues.size

        if (k == 0) {
            for (v in current) if (v == 1) return null
            return IntArray(n) { 0 }
        }

        // Prefix sums for fast range checks
        val zeroCount = IntArray(n + 1)
        val oneCount = IntArray(n + 1)
        for (i in 0 until n) {
            zeroCount[i + 1] = zeroCount[i] + if (current[i] == 0) 1 else 0
            oneCount[i + 1] = oneCount[i] + if (current[i] == 1) 1 else 0
        }

        fun canBeFilled(l: Int, rExclusive: Int): Boolean =
            zeroCount[rExclusive] - zeroCount[l] == 0

        fun canBeEmpty(l: Int, rExclusive: Int): Boolean =
            oneCount[rExclusive] - oneCount[l] == 0

        // prefixDp[j][i] = can place first j clues within cells [0, i)
        val prefixDp = Array(k + 1) { BooleanArray(n + 1) }
        for (i in 0..n) {
            prefixDp[0][i] = canBeEmpty(0, i)
        }
        for (j in 1..k) {
            val len = clues[j - 1]
            for (i in 1..n) {
                // Option 1: cell i-1 is empty
                if (current[i - 1] != 1 && prefixDp[j][i - 1]) {
                    prefixDp[j][i] = true
                    continue
                }
                // Option 2: clue j ends at i-1 (occupying [i-len, i))
                val start = i - len
                if (start >= 0 && canBeFilled(start, i)) {
                    if (j == 1) {
                        if (canBeEmpty(0, start)) prefixDp[j][i] = true
                    } else {
                        if (start >= 1 && current[start - 1] != 1 && prefixDp[j - 1][start - 1]) {
                            prefixDp[j][i] = true
                        }
                    }
                }
            }
        }

        if (!prefixDp[k][n]) return null

        // suffixDp[j][i] = can place clues [j..k-1] within cells [i, n)
        val suffixDp = Array(k + 1) { BooleanArray(n + 1) }
        for (i in 0..n) {
            suffixDp[k][i] = canBeEmpty(i, n)
        }
        for (j in k - 1 downTo 0) {
            val len = clues[j]
            for (i in n - 1 downTo 0) {
                // Option 1: cell i is empty
                if (current[i] != 1 && suffixDp[j][i + 1]) {
                    suffixDp[j][i] = true
                    continue
                }
                // Option 2: clue j starts at i (occupying [i, i+len))
                val end = i + len
                if (end <= n && canBeFilled(i, end)) {
                    if (j == k - 1) {
                        if (canBeEmpty(end, n)) suffixDp[j][i] = true
                    } else {
                        if (end < n && current[end] != 1 && suffixDp[j + 1][end + 1]) {
                            suffixDp[j][i] = true
                        }
                    }
                }
            }
        }

        val canFill = BooleanArray(n)
        val canEmpty = BooleanArray(n)

        // Mark cells that can be empty
        for (j in 0..k) {
            for (i in 0 until n) {
                if (current[i] != 1 && prefixDp[j][i] && suffixDp[j][i + 1]) {
                    canEmpty[i] = true
                }
            }
        }

        // Mark cells that can be filled using difference array for O(N*K)
        val fillDiff = IntArray(n + 1)
        for (j in 0 until k) {
            val len = clues[j]
            for (start in 0..n - len) {
                val end = start + len
                if (!canBeFilled(start, end)) continue
                val leftOk = if (j == 0) {
                    canBeEmpty(0, start)
                } else {
                    start >= 1 && current[start - 1] != 1 && prefixDp[j][start - 1]
                }
                if (!leftOk) continue
                val rightOk = if (j == k - 1) {
                    canBeEmpty(end, n)
                } else {
                    end < n && current[end] != 1 && suffixDp[j + 1][end + 1]
                }
                if (rightOk) {
                    fillDiff[start]++
                    fillDiff[end]--
                }
            }
        }

        var active = 0
        for (i in 0 until n) {
            active += fillDiff[i]
            if (active > 0) canFill[i] = true
        }

        val result = IntArray(n) { -1 }
        for (i in 0 until n) {
            result[i] = when {
                canFill[i] && !canEmpty[i] -> 1
                !canFill[i] && canEmpty[i] -> 0
                else -> -1
            }
        }
        return result
    }
}

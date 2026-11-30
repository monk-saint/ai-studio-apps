package com.nonogram.logicpuzzle.domain

enum class GridSize(
    val dimension: Int,
    val label: String,
    val difficultyLabel: String,
) {
    SMALL_5(5, "5×5", "Easy"),
    MEDIUM_10(10, "10×10", "Medium"),
    LARGE_15(15, "15×15", "Hard");

    companion object {
        fun fromDimension(dimension: Int): GridSize =
            entries.firstOrNull { it.dimension == dimension } ?: SMALL_5
    }
}

enum class CellState(val code: Char) {
    EMPTY('0'),
    FILLED('1'),
    CROSSED('2');

    companion object {
        fun fromCode(code: Char): CellState = when (code) {
            '1' -> FILLED
            '2' -> CROSSED
            else -> EMPTY
        }

        fun serialize(cells: List<CellState>): String =
            buildString(cells.size) { cells.forEach { append(it.code) } }

        fun deserialize(encoded: String, expectedSize: Int): List<CellState> {
            if (encoded.length != expectedSize) {
                return List(expectedSize) { EMPTY }
            }
            return encoded.map { fromCode(it) }
        }
    }
}

enum class InputMode {
    FILL,
    MARK_X,
}

data class PuzzleDefinition(
    val id: String,
    val title: String,
    val category: String,
    val size: GridSize,
    val solution: List<Boolean>,
    val colorMap: List<Long>?,
    val isProcedural: Boolean = false,
    val proceduralIndex: Int = 0,
    val packIndex: Int = 0,
) {
    val dimension: Int get() = size.dimension

    val rowClues: List<List<Int>> by lazy {
        List(dimension) { r ->
            val row = List(dimension) { c -> solution[r * dimension + c] }
            NonogramEngine.computeClues(row)
        }
    }

    val colClues: List<List<Int>> by lazy {
        List(dimension) { c ->
            val col = List(dimension) { r -> solution[r * dimension + c] }
            NonogramEngine.computeClues(col)
        }
    }

    val totalFilledTarget: Int by lazy { solution.count { it } }
}

data class ClueNumber(
    val value: Int,
    val isMatched: Boolean,
)

data class LineClueState(
    val clues: List<ClueNumber>,
    val isLineComplete: Boolean,
    val hasError: Boolean,
)

data class HintResult(
    val index: Int,
    val row: Int,
    val col: Int,
    val targetState: CellState,
    val wasMistakeFix: Boolean,
)

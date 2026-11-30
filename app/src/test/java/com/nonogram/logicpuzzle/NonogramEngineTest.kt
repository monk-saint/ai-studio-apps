package com.nonogram.logicpuzzle

import com.nonogram.logicpuzzle.domain.CellState
import com.nonogram.logicpuzzle.domain.CuratedPuzzles
import com.nonogram.logicpuzzle.domain.GridSize
import com.nonogram.logicpuzzle.domain.NonogramEngine
import com.nonogram.logicpuzzle.domain.ProceduralPuzzleGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NonogramEngineTest {

    @Test
    fun curatedPuzzlesHaveValidDimensionsAndColors() {
        assertEquals(10, CuratedPuzzles.small5x5.size)
        assertEquals(8, CuratedPuzzles.medium10x10.size)
        assertEquals(6, CuratedPuzzles.large15x15.size)

        for (puzzle in CuratedPuzzles.allCurated) {
            val expectedCells = puzzle.dimension * puzzle.dimension
            assertEquals("Solution length for ${puzzle.id}", expectedCells, puzzle.solution.size)
            assertEquals("ColorMap length for ${puzzle.id}", expectedCells, puzzle.colorMap?.size)
            assertTrue("Puzzle ${puzzle.id} has filled cells", puzzle.totalFilledTarget > 0)
            assertEquals(puzzle.dimension, puzzle.rowClues.size)
            assertEquals(puzzle.dimension, puzzle.colClues.size)
        }
    }

    @Test
    fun clueComputationAndLineEvaluationMatchAccurately() {
        val line = listOf(false, true, true, false, true, true, true)
        assertEquals(listOf(2, 3), NonogramEngine.computeClues(line))
        assertEquals(listOf(0), NonogramEngine.computeClues(listOf(false, false, false)))

        // Partial line with left bounded run matched
        val partial = listOf(
            CellState.CROSSED,
            CellState.FILLED,
            CellState.FILLED,
            CellState.CROSSED,
            CellState.EMPTY,
            CellState.EMPTY,
            CellState.EMPTY,
        )
        val evalPartial = NonogramEngine.evaluateLineClues(listOf(2, 3), partial)
        assertFalse(evalPartial.isLineComplete)
        assertFalse(evalPartial.hasError)
        assertTrue(evalPartial.clues[0].isMatched)
        assertFalse(evalPartial.clues[1].isMatched)

        // Complete line
        val complete = listOf(
            CellState.EMPTY,
            CellState.FILLED,
            CellState.FILLED,
            CellState.EMPTY,
            CellState.FILLED,
            CellState.FILLED,
            CellState.FILLED,
        )
        val evalComplete = NonogramEngine.evaluateLineClues(listOf(2, 3), complete)
        assertTrue(evalComplete.isLineComplete)
        assertTrue(evalComplete.clues.all { it.isMatched })
    }

    @Test
    fun hintPrioritizesFixingMistakesBeforeRevealingNewCell() {
        val puzzle = CuratedPuzzles.small5x5.first()
        val cells = MutableList(25) { CellState.EMPTY }
        // Place a wrong filled cell at index 0 (which is '.' in Ruby Heart)
        assertFalse(puzzle.solution[0])
        cells[0] = CellState.FILLED

        val mistakeHint = NonogramEngine.findHint(puzzle, cells)
        assertNotNull(mistakeHint)
        assertTrue(mistakeHint!!.wasMistakeFix)
        assertEquals(0, mistakeHint.index)
        assertEquals(CellState.CROSSED, mistakeHint.targetState)

        // Fix it and ask for another hint -> should reveal a valid filled cell
        cells[0] = CellState.CROSSED
        val revealHint = NonogramEngine.findHint(puzzle, cells)
        assertNotNull(revealHint)
        assertFalse(revealHint!!.wasMistakeFix)
        assertEquals(CellState.FILLED, revealHint.targetState)
        assertTrue(puzzle.solution[revealHint.index])
    }

    @Test
    fun proceduralGeneratorIsDeterministicAndSolvable() {
        for (size in GridSize.entries) {
            val first = ProceduralPuzzleGenerator.generate(size, 1)
            val repeat = ProceduralPuzzleGenerator.generate(size, 1)
            val second = ProceduralPuzzleGenerator.generate(size, 2)

            assertEquals(first.solution, repeat.solution)
            assertEquals(first.colorMap, repeat.colorMap)
            assertFalse("Level 1 and 2 should differ for $size", first.solution == second.solution)

            val solvability = NonogramEngine.computeLineSolvabilityRatio(first.solution, size.dimension)
            assertTrue("Expected high solvability for $size, got $solvability", solvability >= 0.75f)
        }
    }
}

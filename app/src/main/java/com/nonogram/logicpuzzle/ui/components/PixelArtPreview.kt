package com.nonogram.logicpuzzle.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nonogram.logicpuzzle.domain.CellState
import com.nonogram.logicpuzzle.domain.PuzzleDefinition
import com.nonogram.logicpuzzle.ui.theme.JetBrainsMonoFontFamily
import com.nonogram.logicpuzzle.ui.theme.LocalNonogramBoardColors

/**
 * Renders either:
 * - Full colored pixel-art reveal (when solved & [useColorArt] == true)
 * - Classic monochrome grid silhouette (when solved & [useColorArt] == false)
 * - Partial progress thumbnail (when in-progress)
 * - Stylized mystery grid tile emblem (when untouched)
 */
@Composable
fun PixelArtPreview(
    puzzle: PuzzleDefinition,
    isSolved: Boolean,
    inProgressCells: List<CellState>? = null,
    useColorArt: Boolean = true,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier,
) {
    val boardColors = LocalNonogramBoardColors.current
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(boardColors.trayBackground)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (!isSolved && (inProgressCells == null || inProgressCells.none { it == CellState.FILLED })) {
            // Subtle architectural dot-grid backdrop with crisp "?" badge
            Canvas(modifier = Modifier.fillMaxSize()) {
                val n = puzzle.dimension.coerceAtMost(7)
                val pad = size.width * 0.14f
                val span = size.width - pad * 2f
                val step = span / n
                val dotColor = boardColors.gridLineMinor.copy(alpha = 0.65f)
                for (r in 0 until n) {
                    for (c in 0 until n) {
                        drawRoundRect(
                            color = dotColor,
                            topLeft = Offset(pad + c * step + step * 0.15f, pad + r * step + step * 0.15f),
                            size = Size(step * 0.7f, step * 0.7f),
                            cornerRadius = CornerRadius(step * 0.18f, step * 0.18f),
                        )
                    }
                }
            }
            Text(
                text = "?",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val n = puzzle.dimension
                val pad = size.width * 0.08f
                val gridSize = size.width - pad * 2f
                val cellSize = gridSize / n
                val gap = if (n >= 15) cellSize * 0.06f else cellSize * 0.08f
                val radius = cellSize * 0.16f

                for (r in 0 until n) {
                    for (c in 0 until n) {
                        val idx = r * n + c
                        val isFilled = if (isSolved) {
                            puzzle.solution[idx]
                        } else {
                            inProgressCells?.getOrNull(idx) == CellState.FILLED
                        }

                        val left = pad + c * cellSize + gap / 2f
                        val top = pad + r * cellSize + gap / 2f
                        val drawDim = (cellSize - gap).coerceAtLeast(1f)

                        if (isFilled) {
                            val cellColor = if (isSolved && useColorArt && puzzle.colorMap != null) {
                                Color(puzzle.colorMap[idx])
                            } else {
                                boardColors.cellFilled
                            }
                            drawRoundRect(
                                color = cellColor,
                                topLeft = Offset(left, top),
                                size = Size(drawDim, drawDim),
                                cornerRadius = CornerRadius(radius, radius),
                            )
                        } else if (!isSolved) {
                            drawRoundRect(
                                color = boardColors.gridLineMinor.copy(alpha = 0.35f),
                                topLeft = Offset(left, top),
                                size = Size(drawDim, drawDim),
                                cornerRadius = CornerRadius(radius, radius),
                            )
                        }
                    }
                }
            }
        }
    }
}

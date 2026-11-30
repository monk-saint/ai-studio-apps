package com.nonogram.logicpuzzle.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nonogram.logicpuzzle.domain.CellState
import com.nonogram.logicpuzzle.domain.InputMode
import com.nonogram.logicpuzzle.domain.LineClueState
import com.nonogram.logicpuzzle.domain.PuzzleDefinition
import com.nonogram.logicpuzzle.ui.theme.JetBrainsMonoFontFamily
import com.nonogram.logicpuzzle.ui.theme.LocalNonogramBoardColors
import com.nonogram.logicpuzzle.ui.theme.NonogramBoardColors
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min

private enum class DragAxis { NONE, HORIZONTAL, VERTICAL }

/**
 * Tactile, custom-designed Nonogram board:
 * - Recessed tray card container with rounded outer corners and subtle inner border depth
 * - Compact dynamically-sized row/column clue gutters so 10×10 and 15×15 cells stay spacious
 * - No duplicate grid size label in the top-left corner (grid selector lives in top bar)
 * - Bold 5×5 block divider lines across 10×10 and 15×15 boards
 * - Subtle 3D bevel depth on filled terracotta/amber tiles
 * - Smoothly dimmed satisfied clue numbers with delicate strikethrough + subtle checkmark on completed lines
 * - Soft row/column crosshair highlighting while touching/dragging
 * - Axis-locked drag painting + long-press (420ms) / right-click for instant opposite mode
 */
@Composable
fun NonogramBoard(
    puzzle: PuzzleDefinition,
    cells: List<CellState>,
    rowClueStates: List<LineClueState>,
    colClueStates: List<LineClueState>,
    inputMode: InputMode,
    isSolved: Boolean,
    showColorArt: Boolean,
    isInteractive: Boolean,
    hapticsEnabled: Boolean,
    hintHighlightIndex: Int?,
    errorFlashIndex: Int?,
    errorFlashSeq: Int,
    onStrokeStart: () -> Unit,
    onApplyCell: (row: Int, col: Int, targetState: CellState, stepInStroke: Int) -> Boolean,
    onStrokeEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val boardColors = LocalNonogramBoardColors.current
    val textMeasurer = rememberTextMeasurer()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val viewConfig = LocalViewConfiguration.current

    val currentCells by rememberUpdatedState(cells)
    val currentInputMode by rememberUpdatedState(inputMode)
    val currentInteractive by rememberUpdatedState(isInteractive)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val currentOnStrokeStart by rememberUpdatedState(onStrokeStart)
    val currentOnApplyCell by rememberUpdatedState(onApplyCell)
    val currentOnStrokeEnd by rememberUpdatedState(onStrokeEnd)

    var activeRow by remember(puzzle.id) { mutableIntStateOf(-1) }
    var activeCol by remember(puzzle.id) { mutableIntStateOf(-1) }

    val infiniteTransition = rememberInfiniteTransition(label = "hintPulse")
    val hintPulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hintAlpha",
    )

    val colorRevealProgress = remember(puzzle.id) { Animatable(0f) }
    LaunchedEffect(isSolved, showColorArt, puzzle.id) {
        val target = if (isSolved && showColorArt) 1f else 0f
        colorRevealProgress.animateTo(target, animationSpec = tween(420, easing = FastOutSlowInEasing))
    }

    val errorFlashAlpha = remember(puzzle.id) { Animatable(0f) }
    LaunchedEffect(errorFlashSeq) {
        if (errorFlashSeq > 0) {
            errorFlashAlpha.snapTo(1f)
            errorFlashAlpha.animateTo(0f, animationSpec = tween(480))
        }
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val availW = with(density) { maxWidth.toPx() }
        val availH = with(density) { maxHeight.toPx() }
        val n = puzzle.dimension

        val maxRowClues = remember(puzzle.id) { puzzle.rowClues.maxOf { it.size }.coerceAtLeast(1) }
        val maxColClues = remember(puzzle.id) { puzzle.colClues.maxOf { it.size }.coerceAtLeast(1) }

        // Dynamic compact asymmetric gutters so 10×10 and 15×15 cells stay as large as possible
        val outerPadPx = with(density) { 7.dp.toPx() }
        val leftGutterRatio = when (n) {
            5 -> (0.17f + maxRowClues * 0.032f).coerceIn(0.20f, 0.25f)
            10 -> (0.135f + maxRowClues * 0.030f).coerceIn(0.18f, 0.25f)
            else -> (0.125f + maxRowClues * 0.026f).coerceIn(0.17f, 0.255f)
        }
        val topGutterRatio = when (n) {
            5 -> (0.17f + maxColClues * 0.032f).coerceIn(0.20f, 0.25f)
            10 -> (0.135f + maxColClues * 0.030f).coerceIn(0.18f, 0.25f)
            else -> (0.125f + maxColClues * 0.026f).coerceIn(0.17f, 0.255f)
        }

        // Solve cellSizePx so both (leftGutter + n*cellSize) <= availW and (topGutter + n*cellSize) <= availH
        val usableW = (availW - outerPadPx * 2f).coerceAtLeast(80f)
        val usableH = (availH - outerPadPx * 2f).coerceAtLeast(80f)
        val maxGridW = usableW * (1f - leftGutterRatio)
        val maxGridH = usableH * (1f - topGutterRatio)
        val gridAreaPx = min(maxGridW, maxGridH)
        val cellSizePx = gridAreaPx / n

        val leftGutterPx = (gridAreaPx * (leftGutterRatio / (1f - leftGutterRatio)))
            .coerceAtMost(usableW - gridAreaPx)
        val topGutterPx = (gridAreaPx * (topGutterRatio / (1f - topGutterRatio)))
            .coerceAtMost(usableH - gridAreaPx)

        val boardWidthPx = outerPadPx * 2f + leftGutterPx + gridAreaPx
        val boardHeightPx = outerPadPx * 2f + topGutterPx + gridAreaPx
        val boardWidthDp = with(density) { boardWidthPx.toDp() }
        val boardHeightDp = with(density) { boardHeightPx.toDp() }

        val gridOriginX = outerPadPx + leftGutterPx
        val gridOriginY = outerPadPx + topGutterPx

        val clueFontSp = when (n) {
            5 -> (cellSizePx / density.density * 0.34f).coerceIn(11.5f, 17f)
            10 -> (cellSizePx / density.density * 0.44f).coerceIn(9.5f, 14f)
            else -> (cellSizePx / density.density * 0.48f).coerceIn(8f, 11.5f)
        }

        val boardShape = RoundedCornerShape(20.dp)

        Box(
            modifier = Modifier
                .size(width = boardWidthDp, height = boardHeightDp)
                .shadow(
                    elevation = 4.dp,
                    shape = boardShape,
                    ambientColor = Color.Black.copy(alpha = 0.14f),
                    spotColor = Color.Black.copy(alpha = 0.16f),
                )
                .clip(boardShape)
                .background(boardColors.trayBackground)
                .border(1.5.dp, boardColors.trayInnerBorder, boardShape)
                .testTag("nonogram_board")
                .pointerInput(puzzle.id, n, gridOriginX, gridOriginY, cellSizePx) {
                    val slopPx = viewConfig.touchSlop * 0.65f
                    val longPressMs = 420L

                    fun posToCell(pos: Offset): Pair<Int, Int>? {
                        val c = floor((pos.x - gridOriginX) / cellSizePx).toInt()
                        val r = floor((pos.y - gridOriginY) / cellSizePx).toInt()
                        return if (r in 0 until n && c in 0 until n) r to c else null
                    }

                    fun computePaintTarget(mode: InputMode, currentState: CellState): CellState {
                        return when (mode) {
                            InputMode.FILL -> {
                                if (currentState == CellState.FILLED) CellState.EMPTY else CellState.FILLED
                            }
                            InputMode.MARK_X -> {
                                if (currentState == CellState.CROSSED) CellState.EMPTY else CellState.CROSSED
                            }
                        }
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (!currentInteractive) return@awaitEachGesture

                        val startCell = posToCell(down.position) ?: return@awaitEachGesture
                        val (startR, startC) = startCell
                        activeRow = startR
                        activeCol = startC

                        val isSecondary = currentEvent.buttons.isSecondaryPressed
                        var activeMode = if (isSecondary) {
                            if (currentInputMode == InputMode.FILL) InputMode.MARK_X else InputMode.FILL
                        } else {
                            currentInputMode
                        }

                        val startPos = down.position
                        val pressStartUptimeMs = SystemClock.uptimeMillis()
                        var strokeActive = false
                        var paintTarget: CellState? = null
                        var lockedAxis = DragAxis.NONE
                        var lastAppliedCell: Pair<Int, Int>? = null
                        var stepInStroke = 0
                        var longPressTriggered = false

                        fun startAndApplyInitial(mode: InputMode, fromLongPress: Boolean) {
                            strokeActive = true
                            currentOnStrokeStart()
                            val idx = startR * n + startC
                            val cellVal = currentCells.getOrElse(idx) { CellState.EMPTY }
                            val target = computePaintTarget(mode, cellVal)
                            paintTarget = target
                            lastAppliedCell = startR to startC
                            val mistake = currentOnApplyCell(startR, startC, target, 0)
                            if (currentHaptics) {
                                haptic.performHapticFeedback(
                                    if (mistake || fromLongPress) {
                                        HapticFeedbackType.LongPress
                                    } else {
                                        HapticFeedbackType.TextHandleMove
                                    },
                                )
                            }
                        }

                        if (isSecondary) {
                            startAndApplyInitial(activeMode, fromLongPress = false)
                        }

                        try {
                            while (true) {
                                val event = if (!strokeActive) {
                                    val elapsed = SystemClock.uptimeMillis() - pressStartUptimeMs
                                    val remaining = (longPressMs - elapsed).coerceAtLeast(1L)
                                    withTimeoutOrNull(remaining) {
                                        awaitPointerEvent(PointerEventPass.Main)
                                    }
                                } else {
                                    awaitPointerEvent(PointerEventPass.Main)
                                }

                                if (event == null) {
                                    if (!strokeActive && !longPressTriggered) {
                                        longPressTriggered = true
                                        activeMode = if (currentInputMode == InputMode.FILL) {
                                            InputMode.MARK_X
                                        } else {
                                            InputMode.FILL
                                        }
                                        startAndApplyInitial(activeMode, fromLongPress = true)
                                    }
                                    continue
                                }

                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                    ?: break

                                if (!change.pressed) {
                                    if (!strokeActive) {
                                        startAndApplyInitial(activeMode, fromLongPress = false)
                                    }
                                    change.consume()
                                    break
                                }

                                val currentPos = change.position
                                val dx = currentPos.x - startPos.x
                                val dy = currentPos.y - startPos.y

                                if (!strokeActive && (abs(dx) > slopPx || abs(dy) > slopPx)) {
                                    startAndApplyInitial(activeMode, fromLongPress = false)
                                }

                                if (strokeActive) {
                                    change.consume()
                                    val rawCell = posToCell(currentPos)
                                    if (rawCell != null) {
                                        val (rawR, rawC) = rawCell
                                        if (lockedAxis == DragAxis.NONE && (rawR != startR || rawC != startC)) {
                                            lockedAxis = if (abs(dx) >= abs(dy)) {
                                                DragAxis.HORIZONTAL
                                            } else {
                                                DragAxis.VERTICAL
                                            }
                                        }

                                        val targetR = when (lockedAxis) {
                                            DragAxis.HORIZONTAL -> startR
                                            else -> rawR
                                        }
                                        val targetC = when (lockedAxis) {
                                            DragAxis.VERTICAL -> startC
                                            else -> rawC
                                        }

                                        activeRow = targetR
                                        activeCol = targetC

                                        val prev = lastAppliedCell
                                        val target = paintTarget
                                        if (target != null && prev != null && (targetR != prev.first || targetC != prev.second)) {
                                            val dr = (targetR - prev.first).coerceIn(-1, 1)
                                            val dc = (targetC - prev.second).coerceIn(-1, 1)
                                            var cr = prev.first
                                            var cc = prev.second
                                            var safety = 0
                                            while ((cr != targetR || cc != targetC) && safety < n) {
                                                cr += dr
                                                cc += dc
                                                safety++
                                                stepInStroke++
                                                val mistake = currentOnApplyCell(cr, cc, target, stepInStroke)
                                                if (currentHaptics && mistake) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                }
                                            }
                                            lastAppliedCell = targetR to targetC
                                        }
                                    }
                                }
                            }
                        } finally {
                            activeRow = -1
                            activeCol = -1
                            if (strokeActive) {
                                currentOnStrokeEnd()
                            }
                        }
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawNonogramBoard(
                    puzzle = puzzle,
                    cells = cells,
                    rowClueStates = rowClueStates,
                    colClueStates = colClueStates,
                    boardColors = boardColors,
                    textMeasurer = textMeasurer,
                    outerPadPx = outerPadPx,
                    leftGutterPx = leftGutterPx,
                    topGutterPx = topGutterPx,
                    gridOriginX = gridOriginX,
                    gridOriginY = gridOriginY,
                    cellSizePx = cellSizePx,
                    clueFontSp = clueFontSp,
                    activeRow = activeRow,
                    activeCol = activeCol,
                    hintHighlightIndex = hintHighlightIndex,
                    hintPulseAlpha = hintPulseAlpha,
                    errorFlashIndex = errorFlashIndex,
                    errorFlashAlpha = errorFlashAlpha.value,
                    colorRevealProgress = colorRevealProgress.value,
                )
            }
        }
    }
}

private fun DrawScope.drawNonogramBoard(
    puzzle: PuzzleDefinition,
    cells: List<CellState>,
    rowClueStates: List<LineClueState>,
    colClueStates: List<LineClueState>,
    boardColors: NonogramBoardColors,
    textMeasurer: TextMeasurer,
    outerPadPx: Float,
    leftGutterPx: Float,
    topGutterPx: Float,
    gridOriginX: Float,
    gridOriginY: Float,
    cellSizePx: Float,
    clueFontSp: Float,
    activeRow: Int,
    activeCol: Int,
    hintHighlightIndex: Int?,
    hintPulseAlpha: Float,
    errorFlashIndex: Int?,
    errorFlashAlpha: Float,
    colorRevealProgress: Float,
) {
    val n = puzzle.dimension
    val gridSizePx = cellSizePx * n
    val tileCorner = CornerRadius(cellSizePx * 0.16f, cellSizePx * 0.16f)

    // 1. Clean recessed corner tile in top-left (no duplicate grid-size label!)
    val cornerSizeW = (leftGutterPx - 5f).coerceAtLeast(4f)
    val cornerSizeH = (topGutterPx - 5f).coerceAtLeast(4f)
    drawRoundRect(
        color = boardColors.clueBackground.copy(alpha = 0.55f),
        topLeft = Offset(outerPadPx + 1.5f, outerPadPx + 1.5f),
        size = Size(cornerSizeW, cornerSizeH),
        cornerRadius = CornerRadius(8f, 8f),
    )
    // Minimalist 2×2 tactile ornament dots in corner
    val cx = outerPadPx + 1.5f + cornerSizeW / 2f
    val cy = outerPadPx + 1.5f + cornerSizeH / 2f
    val dotOffset = (min(cornerSizeW, cornerSizeH) * 0.14f).coerceIn(3f, 7f)
    val dotR = (min(cornerSizeW, cornerSizeH) * 0.055f).coerceIn(1.5f, 3f)
    val dotColor = boardColors.trayInnerBorder.copy(alpha = 0.85f)
    drawCircle(dotColor, dotR, Offset(cx - dotOffset, cy - dotOffset))
    drawCircle(boardColors.cellFilled.copy(alpha = 0.55f), dotR, Offset(cx + dotOffset, cy - dotOffset))
    drawCircle(boardColors.cellFilled.copy(alpha = 0.55f), dotR, Offset(cx - dotOffset, cy + dotOffset))
    drawCircle(dotColor, dotR, Offset(cx + dotOffset, cy + dotOffset))

    // 2. Column clue header strips
    for (c in 0 until n) {
        val colState = colClueStates.getOrNull(c)
        val isActive = c == activeCol
        val isComplete = colState?.isLineComplete == true
        val bg = when {
            isActive -> boardColors.clueBackgroundActive
            isComplete -> boardColors.clueBackgroundComplete
            else -> boardColors.clueBackground
        }
        val left = gridOriginX + c * cellSizePx
        drawRoundRect(
            color = bg,
            topLeft = Offset(left + 1.2f, outerPadPx + 1.2f),
            size = Size((cellSizePx - 2.4f).coerceAtLeast(1f), (topGutterPx - 4f).coerceAtLeast(1f)),
            cornerRadius = CornerRadius(6f, 6f),
        )

        if (isComplete) {
            drawTinyCheckmark(
                center = Offset(left + cellSizePx / 2f, outerPadPx + 6.5f * density),
                sizePx = (3.4f * density).coerceAtMost(cellSizePx * 0.24f),
                color = boardColors.clueCheckColor,
            )
        }

        if (colState != null) {
            val clues = colState.clues
            val topReserve = if (isComplete) 10f * density else 3f * density
            val availH = (topGutterPx - topReserve - 5f).coerceAtLeast(12f)
            val maxSlotH = availH / clues.size.coerceAtLeast(1)
            val lineStep = min(maxSlotH, clueFontSp * density * 1.25f)
            val blockBottom = gridOriginY - 4.5f
            for (k in clues.indices) {
                val clue = clues[k]
                val idxFromBottom = clues.lastIndex - k
                val textColor = when {
                    colState.hasError -> boardColors.clueTextError
                    clue.isMatched -> boardColors.clueTextMatched
                    else -> boardColors.clueTextNormal
                }
                val style = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = if (clue.isMatched) FontWeight.Normal else FontWeight.Bold,
                    fontSize = clueFontSp.sp,
                    color = textColor,
                )
                val measured = textMeasurer.measure(clue.value.toString(), style)
                val x = left + (cellSizePx - measured.size.width) / 2f
                val centerY = blockBottom - idxFromBottom * lineStep - lineStep / 2f
                val y = (centerY - measured.size.height / 2f).coerceAtLeast(outerPadPx + topReserve * 0.6f)
                drawText(textLayoutResult = measured, topLeft = Offset(x, y))

                // Subtle strikethrough on matched clue number
                if (clue.isMatched && !colState.hasError) {
                    val midY = y + measured.size.height * 0.54f
                    drawLine(
                        color = boardColors.clueStrikeColor.copy(alpha = 0.72f),
                        start = Offset(x - 1.5f, midY + 1.5f),
                        end = Offset(x + measured.size.width + 1.5f, midY - 1.5f),
                        strokeWidth = 1.15f * density,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }

    // 3. Row clue left strips
    for (r in 0 until n) {
        val rowState = rowClueStates.getOrNull(r)
        val isActive = r == activeRow
        val isComplete = rowState?.isLineComplete == true
        val bg = when {
            isActive -> boardColors.clueBackgroundActive
            isComplete -> boardColors.clueBackgroundComplete
            else -> boardColors.clueBackground
        }
        val top = gridOriginY + r * cellSizePx
        drawRoundRect(
            color = bg,
            topLeft = Offset(outerPadPx + 1.2f, top + 1.2f),
            size = Size((leftGutterPx - 4f).coerceAtLeast(1f), (cellSizePx - 2.4f).coerceAtLeast(1f)),
            cornerRadius = CornerRadius(6f, 6f),
        )

        if (isComplete) {
            drawTinyCheckmark(
                center = Offset(outerPadPx + 6.5f * density, top + cellSizePx / 2f),
                sizePx = (3.4f * density).coerceAtMost(cellSizePx * 0.24f),
                color = boardColors.clueCheckColor,
            )
        }

        if (rowState != null) {
            val clues = rowState.clues
            val leftReserve = if (isComplete) 10.5f * density else 3.5f * density
            val availW = (leftGutterPx - leftReserve - 6f).coerceAtLeast(12f)
            val maxSlotW = availW / clues.size.coerceAtLeast(1)
            val stepW = min(maxSlotW, clueFontSp * density * 1.30f)
            val blockRight = gridOriginX - 5.5f
            for (k in clues.indices) {
                val clue = clues[k]
                val idxFromRight = clues.lastIndex - k
                val textColor = when {
                    rowState.hasError -> boardColors.clueTextError
                    clue.isMatched -> boardColors.clueTextMatched
                    else -> boardColors.clueTextNormal
                }
                val style = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = if (clue.isMatched) FontWeight.Normal else FontWeight.Bold,
                    fontSize = clueFontSp.sp,
                    color = textColor,
                )
                val measured = textMeasurer.measure(clue.value.toString(), style)
                val centerX = blockRight - idxFromRight * stepW - stepW / 2f
                val x = (centerX - measured.size.width / 2f).coerceAtLeast(outerPadPx + leftReserve * 0.6f)
                val y = top + (cellSizePx - measured.size.height) / 2f
                drawText(textLayoutResult = measured, topLeft = Offset(x, y))

                if (clue.isMatched && !rowState.hasError) {
                    val midY = y + measured.size.height * 0.54f
                    drawLine(
                        color = boardColors.clueStrikeColor.copy(alpha = 0.72f),
                        start = Offset(x - 1.5f, midY + 1.5f),
                        end = Offset(x + measured.size.width + 1.5f, midY - 1.5f),
                        strokeWidth = 1.15f * density,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }

    // 4. Recessed matrix inner bed
    drawRoundRect(
        color = boardColors.cellEmpty,
        topLeft = Offset(gridOriginX, gridOriginY),
        size = Size(gridSizePx, gridSizePx),
        cornerRadius = CornerRadius(4f, 4f),
    )

    // 5. Soft active row & column crosshair highlight while touching/dragging
    if (activeRow in 0 until n) {
        drawRect(
            color = boardColors.activeLineHighlight,
            topLeft = Offset(gridOriginX, gridOriginY + activeRow * cellSizePx),
            size = Size(gridSizePx, cellSizePx),
        )
    }
    if (activeCol in 0 until n) {
        drawRect(
            color = boardColors.activeLineHighlight,
            topLeft = Offset(gridOriginX + activeCol * cellSizePx, gridOriginY),
            size = Size(cellSizePx, gridSizePx),
        )
    }

    // 6. Tactile cells with subtle 3D depth on filled tiles
    val tileInset = (cellSizePx * 0.085f).coerceAtLeast(1.1f)
    val crossInset = (cellSizePx * 0.28f).coerceAtLeast(2.8f)
    val crossStroke = (cellSizePx * 0.105f).coerceIn(1.5f, 3.8f)
    val bevelH = (cellSizePx * 0.11f).coerceIn(1.5f, 3.6f)

    for (r in 0 until n) {
        for (c in 0 until n) {
            val idx = r * n + c
            val cellState = cells.getOrElse(idx) { CellState.EMPTY }
            val cellLeft = gridOriginX + c * cellSizePx
            val cellTop = gridOriginY + r * cellSizePx

            if (cellState == CellState.FILLED) {
                val artColor = puzzle.colorMap?.getOrNull(idx)?.let { Color(it) } ?: boardColors.cellFilled
                val baseColor = if (colorRevealProgress > 0.01f && puzzle.solution[idx]) {
                    lerpColor(boardColors.cellFilled, artColor, colorRevealProgress)
                } else {
                    boardColors.cellFilled
                }
                val inset = tileInset * (1f - colorRevealProgress * 0.55f)
                val drawW = (cellSizePx - inset * 2f).coerceAtLeast(1f)
                val drawH = (cellSizePx - inset * 2f).coerceAtLeast(1f)
                val tl = Offset(cellLeft + inset, cellTop + inset)

                // Bottom tactile bevel shadow (fades cleanly during flat pixel-art reveal)
                val depthAlpha = (1f - colorRevealProgress * 0.75f).coerceIn(0.15f, 1f)
                drawRoundRect(
                    color = boardColors.cellFilledShadow.copy(alpha = depthAlpha),
                    topLeft = tl,
                    size = Size(drawW, drawH),
                    cornerRadius = tileCorner,
                )
                // Main raised tile face
                val faceH = (drawH - bevelH * depthAlpha).coerceAtLeast(drawH * 0.72f)
                drawRoundRect(
                    color = baseColor,
                    topLeft = tl,
                    size = Size(drawW, faceH),
                    cornerRadius = tileCorner,
                )
                // Subtle top specular highlight line
                if (depthAlpha > 0.2f && drawW > 8f) {
                    drawLine(
                        color = boardColors.cellFilledHighlight.copy(alpha = 0.45f * depthAlpha),
                        start = Offset(tl.x + drawW * 0.18f, tl.y + 1.4f),
                        end = Offset(tl.x + drawW * 0.82f, tl.y + 1.4f),
                        strokeWidth = (1.2f * density).coerceAtMost(2.2f),
                        cap = StrokeCap.Round,
                    )
                }
            } else if (cellState == CellState.CROSSED && colorRevealProgress < 0.85f) {
                val crossAlpha = (1f - colorRevealProgress * 1.2f).coerceIn(0f, 1f)
                val xColor = boardColors.cellCross.copy(alpha = 0.72f * crossAlpha)
                drawLine(
                    color = xColor,
                    start = Offset(cellLeft + crossInset, cellTop + crossInset),
                    end = Offset(cellLeft + cellSizePx - crossInset, cellTop + cellSizePx - crossInset),
                    strokeWidth = crossStroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = xColor,
                    start = Offset(cellLeft + cellSizePx - crossInset, cellTop + crossInset),
                    end = Offset(cellLeft + crossInset, cellTop + cellSizePx - crossInset),
                    strokeWidth = crossStroke,
                    cap = StrokeCap.Round,
                )
            }

            if (hintHighlightIndex == idx) {
                drawRoundRect(
                    color = boardColors.cellHintHighlight.copy(alpha = hintPulseAlpha * 0.32f),
                    topLeft = Offset(cellLeft + 1f, cellTop + 1f),
                    size = Size(cellSizePx - 2f, cellSizePx - 2f),
                    cornerRadius = tileCorner,
                )
                drawRoundRect(
                    color = boardColors.cellHintHighlight.copy(alpha = hintPulseAlpha),
                    topLeft = Offset(cellLeft + 1.5f, cellTop + 1.5f),
                    size = Size(cellSizePx - 3f, cellSizePx - 3f),
                    cornerRadius = tileCorner,
                    style = Stroke(width = (cellSizePx * 0.1f).coerceIn(2f, 4f)),
                )
            }

            if (errorFlashIndex == idx && errorFlashAlpha > 0.01f) {
                drawRoundRect(
                    color = boardColors.cellErrorFlash.copy(alpha = errorFlashAlpha * 0.45f),
                    topLeft = Offset(cellLeft + 1f, cellTop + 1f),
                    size = Size(cellSizePx - 2f, cellSizePx - 2f),
                    cornerRadius = tileCorner,
                )
            }
        }
    }

    // 7. Inner grid hairlines + bold 5×5 block dividers
    val gridLineFade = (1f - colorRevealProgress * 0.72f).coerceIn(0.2f, 1f)
    for (i in 1 until n) {
        if (i % 5 == 0) continue
        val x = gridOriginX + i * cellSizePx
        val y = gridOriginY + i * cellSizePx
        val minorColor = boardColors.gridLineMinor.copy(alpha = gridLineFade)
        drawLine(minorColor, Offset(x, gridOriginY), Offset(x, gridOriginY + gridSizePx), 0.9f * density)
        drawLine(minorColor, Offset(gridOriginX, y), Offset(gridOriginX + gridSizePx, y), 0.9f * density)
    }
    // Draw bold 5×5 major block dividers on top so intersections stay crisp
    for (i in 5 until n step 5) {
        val x = gridOriginX + i * cellSizePx
        val y = gridOriginY + i * cellSizePx
        val majorColor = boardColors.gridLineMajor.copy(alpha = gridLineFade)
        val majorWidth = 2.4f * density
        drawLine(majorColor, Offset(x, gridOriginY), Offset(x, gridOriginY + gridSizePx), majorWidth)
        drawLine(majorColor, Offset(gridOriginX, y), Offset(gridOriginX + gridSizePx, y), majorWidth)
    }

    // 8. Crisp recessed outer border around matrix
    drawRoundRect(
        color = boardColors.gridBorderOuter,
        topLeft = Offset(gridOriginX, gridOriginY),
        size = Size(gridSizePx, gridSizePx),
        cornerRadius = CornerRadius(4f, 4f),
        style = Stroke(width = 2.2f * density),
    )
}

private fun DrawScope.drawTinyCheckmark(
    center: Offset,
    sizePx: Float,
    color: Color,
) {
    val path = Path().apply {
        moveTo(center.x - sizePx, center.y)
        lineTo(center.x - sizePx * 0.25f, center.y + sizePx * 0.75f)
        lineTo(center.x + sizePx, center.y - sizePx * 0.75f)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = (1.5f * density).coerceIn(1.3f, 2.5f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        ),
    )
}

private fun lerpColor(start: Color, end: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * f,
        green = start.green + (end.green - start.green) * f,
        blue = start.blue + (end.blue - start.blue) * f,
        alpha = start.alpha + (end.alpha - start.alpha) * f,
    )
}

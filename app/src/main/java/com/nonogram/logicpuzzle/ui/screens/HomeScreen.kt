package com.nonogram.logicpuzzle.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nonogram.logicpuzzle.R
import com.nonogram.logicpuzzle.data.NonogramSettings
import com.nonogram.logicpuzzle.data.PuzzleProgressEntity
import com.nonogram.logicpuzzle.domain.CellState
import com.nonogram.logicpuzzle.domain.CuratedPuzzles
import com.nonogram.logicpuzzle.domain.GridSize
import com.nonogram.logicpuzzle.domain.ProceduralPuzzleGenerator
import com.nonogram.logicpuzzle.domain.PuzzleDefinition
import com.nonogram.logicpuzzle.ui.components.NonogramIcons
import com.nonogram.logicpuzzle.ui.components.PixelArtPreview
import com.nonogram.logicpuzzle.ui.components.formatElapsedTime
import com.nonogram.logicpuzzle.ui.theme.JetBrainsMonoFontFamily
import com.nonogram.logicpuzzle.ui.theme.LocalNonogramBoardColors

@Composable
fun HomeScreen(
    selectedSize: GridSize,
    allProgress: Map<String, PuzzleProgressEntity>,
    settings: NonogramSettings,
    proceduralVisibleCount: Int,
    isGenerating: Boolean,
    resolvePuzzleForPreview: (String) -> PuzzleDefinition?,
    getProceduralPreview: (GridSize, Int) -> PuzzleDefinition,
    onSelectSize: (GridSize) -> Unit,
    onOpenPuzzle: (PuzzleDefinition) -> Unit,
    onOpenPuzzleById: (String) -> Unit,
    onOpenProcedural: (GridSize, Int) -> Unit,
    onExpandProcedural: (GridSize) -> Unit,
    onToggleSound: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val curatedForSize = remember(selectedSize) { CuratedPuzzles.forSize(selectedSize) }

    // Find most recently played in-progress (not yet completed) puzzle for quick resume
    val recentInProgress = remember(allProgress) {
        allProgress.values
            .filter { !it.isCompleted && it.cellStatesSerialized.contains('1') }
            .maxByOrNull { it.lastPlayedEpochMs }
    }
    val recentResumePuzzle = remember(recentInProgress?.puzzleId) {
        recentInProgress?.let { resolvePuzzleForPreview(it.puzzleId) }
    }

    val totalSolved = remember(allProgress) { allProgress.values.count { it.isCompleted } }
    val totalStars = remember(allProgress) { allProgress.values.sumOf { it.bestStars } }

    // Compute how many procedural levels to show (always at least 4 ahead of highest solved)
    val highestProceduralSolved = remember(allProgress, selectedSize) {
        allProgress.values
            .filter { it.isProcedural && it.gridDimension == selectedSize.dimension && it.isCompleted }
            .maxOfOrNull { it.proceduralIndex } ?: 0
    }
    val proceduralIndices = remember(proceduralVisibleCount, highestProceduralSolved) {
        val count = maxOf(proceduralVisibleCount, highestProceduralSolved + 4)
        (1..count).toList()
    }
    val nextUnsolvedProcedural = remember(allProgress, selectedSize) {
        var idx = 1
        while (allProgress[ProceduralPuzzleGenerator.puzzleId(selectedSize, idx)]?.isCompleted == true) {
            idx++
        }
        idx
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 152.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 920.dp),
            ) {
                // 1. Editorial Studio Header
                item(span = { GridItemSpan(maxLineSpan) }) {
                    HomeHeader(
                        totalSolved = totalSolved,
                        totalStars = totalStars,
                        soundEnabled = settings.soundEnabled,
                        onToggleSound = onToggleSound,
                        onOpenSettings = onOpenSettings,
                    )
                }

                // 2. Quick Resume Banner (if user has an active unfinished puzzle)
                if (recentInProgress != null && recentResumePuzzle != null) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        ResumePuzzleBanner(
                            puzzle = recentResumePuzzle,
                            progress = recentInProgress,
                            onResume = { onOpenPuzzleById(recentInProgress.puzzleId) },
                        )
                    }
                }

                // 3. Grid Size Difficulty Selector (5x5, 10x10, 15x15)
                item(span = { GridItemSpan(maxLineSpan) }) {
                    GridSizeSelectorBar(
                        selectedSize = selectedSize,
                        allProgress = allProgress,
                        onSelectSize = onSelectSize,
                    )
                }

                // 4. Curated Section Header
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val solvedInPack = curatedForSize.count { allProgress[it.id]?.isCompleted == true }
                    SectionHeaderRow(
                        title = stringResource(R.string.section_curated),
                        trailingBadge = "$solvedInPack / ${curatedForSize.size}",
                    )
                }

                // 5. Curated Pixel-Art Cards
                items(
                    items = curatedForSize,
                    key = { it.id },
                ) { puzzle ->
                    val progress = allProgress[puzzle.id]
                    PuzzleLevelCard(
                        puzzle = puzzle,
                        progress = progress,
                        displayLabel = if (progress?.isCompleted == true) {
                            puzzle.title
                        } else {
                            "Puzzle #${puzzle.packIndex.toString().padStart(2, '0')}"
                        },
                        subtitle = puzzle.category,
                        onClick = { onOpenPuzzle(puzzle) },
                        testTag = "curated_card_${puzzle.id}",
                    )
                }

                // 6. Endless Offline Procedural Section Header + Instant Next Button
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Spacer(Modifier.height(6.dp))
                    EndlessSectionHeader(
                        size = selectedSize,
                        nextUnsolvedLevel = nextUnsolvedProcedural,
                        onPlayNext = { onOpenProcedural(selectedSize, nextUnsolvedProcedural) },
                    )
                }

                // 7. Procedural Endless Level Cards
                items(
                    items = proceduralIndices,
                    key = { idx -> "proc_${selectedSize.dimension}_$idx" },
                ) { levelNum ->
                    val pid = ProceduralPuzzleGenerator.puzzleId(selectedSize, levelNum)
                    val progress = allProgress[pid]
                    val previewPuzzle = remember(selectedSize, levelNum, progress?.isCompleted) {
                        if (progress?.isCompleted == true || progress?.cellStatesSerialized?.contains('1') == true) {
                            getProceduralPreview(selectedSize, levelNum)
                        } else {
                            null
                        }
                    }
                    ProceduralLevelCard(
                        size = selectedSize,
                        levelNumber = levelNum,
                        previewPuzzle = previewPuzzle,
                        progress = progress,
                        onClick = { onOpenProcedural(selectedSize, levelNum) },
                    )
                }

                // 8. Load More Endless Levels Card
                item(span = { GridItemSpan(maxLineSpan) }) {
                    OutlinedCard(
                        onClick = { onExpandProcedural(selectedSize) },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 16.dp)
                            .testTag("load_more_procedural_button"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp, horizontal = 20.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Generate 6 More ${selectedSize.label} Offline Levels",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            if (isGenerating) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 8.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                            Text(
                                text = "Crafting solvable grid…",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(
    totalSolved: Int,
    totalStars: Int,
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val boardColors = LocalNonogramBoardColors.current
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Signature 2x2 geometric tile emblem
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                                ),
                            ),
                        )
                        .padding(7.dp),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        ) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color(0xFFF4A261)),
                            )
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color(0xFFE05A47)),
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        ) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color(0xFFF6F3EC)),
                            )
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color(0xFFF4A261)),
                            )
                        }
                    }
                }

                Column {
                    Text(
                        text = stringResource(R.string.home_brand_title).uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        letterSpacing = 1.5.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.subtitle_atelier),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleSound,
                    modifier = Modifier.testTag("home_sound_toggle"),
                ) {
                    Icon(
                        imageVector = if (soundEnabled) {
                            NonogramIcons.VolumeUp
                        } else {
                            NonogramIcons.VolumeOff
                        },
                        contentDescription = stringResource(
                            if (soundEnabled) R.string.action_sound_on else R.string.action_sound_off,
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("home_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.action_settings),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Compact Stats Ribbon
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.tertiaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "$totalSolved Solved",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = boardColors.starGold,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "$totalStars Stars",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ResumePuzzleBanner(
    puzzle: PuzzleDefinition,
    progress: PuzzleProgressEntity,
    onResume: () -> Unit,
) {
    val restoredCells = remember(progress.cellStatesSerialized, puzzle.dimension) {
        CellState.deserialize(progress.cellStatesSerialized, puzzle.dimension * puzzle.dimension)
    }
    Card(
        onClick = onResume,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("resume_puzzle_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PixelArtPreview(
                puzzle = puzzle,
                isSolved = false,
                inProgressCells = restoredCells,
                cornerRadius = 12.dp,
                modifier = Modifier.size(58.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "CONTINUE PUZZLE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (puzzle.isProcedural) {
                        "${puzzle.size.label} Endless #${puzzle.proceduralIndex}"
                    } else {
                        "${puzzle.size.label} Puzzle #${puzzle.packIndex.toString().padStart(2, '0')}"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = "Elapsed ${formatElapsedTime(progress.elapsedSeconds)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                )
            }
            Button(
                onClick = onResume,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier.testTag("resume_puzzle_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.action_continue))
            }
        }
    }
}

@Composable
private fun GridSizeSelectorBar(
    selectedSize: GridSize,
    allProgress: Map<String, PuzzleProgressEntity>,
    onSelectSize: (GridSize) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GridSize.entries.forEach { size ->
            val selected = size == selectedSize
            val pack = CuratedPuzzles.forSize(size)
            val solvedCount = pack.count { allProgress[it.id]?.isCompleted == true }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                shadowElevation = if (selected) 2.dp else 0.dp,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectSize(size) }
                    .testTag("size_tab_${size.dimension}"),
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = size.label,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Text(
                        text = "${size.difficultyLabel} · $solvedCount/${pack.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    trailingBadge: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = trailingBadge,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EndlessSectionHeader(
    size: GridSize,
    nextUnsolvedLevel: Int,
    onPlayNext: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = NonogramIcons.AllInclusive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(22.dp),
            )
            Column {
                Text(
                    text = stringResource(R.string.section_endless),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Deterministic ${size.label} offline puzzles",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Surface(
            onClick = onPlayNext,
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.testTag("play_next_endless_button"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "#$nextUnsolvedLevel",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

@Composable
private fun PuzzleLevelCard(
    puzzle: PuzzleDefinition,
    progress: PuzzleProgressEntity?,
    displayLabel: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val boardColors = LocalNonogramBoardColors.current
    val isSolved = progress?.isCompleted == true
    val inProgressCells = remember(progress?.cellStatesSerialized, puzzle.dimension, isSolved) {
        if (!isSolved && progress != null && progress.cellStatesSerialized.contains('1')) {
            CellState.deserialize(progress.cellStatesSerialized, puzzle.dimension * puzzle.dimension)
        } else {
            null
        }
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (isSolved) {
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = RoundedCornerShape(18.dp),
            )
            .testTag(testTag),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(modifier = Modifier.fillMaxWidth()) {
                PixelArtPreview(
                    puzzle = puzzle,
                    isSolved = isSolved,
                    inProgressCells = inProgressCells,
                    useColorArt = true,
                    cornerRadius = 12.dp,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (isSolved) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Solved",
                            tint = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else if (inProgressCells != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                    ) {
                        Text(
                            text = "WIP",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondary,
                            fontSize = 9.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = displayLabel,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isSolved && progress != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (s in 1..3) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = if (s <= progress.bestStars) {
                                    boardColors.starGold
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    Text(
                        text = formatElapsedTime(progress.bestTimeSeconds ?: progress.elapsedSeconds),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProceduralLevelCard(
    size: GridSize,
    levelNumber: Int,
    previewPuzzle: PuzzleDefinition?,
    progress: PuzzleProgressEntity?,
    onClick: () -> Unit,
) {
    val boardColors = LocalNonogramBoardColors.current
    val isSolved = progress?.isCompleted == true
    val placeholderPuzzle = remember(size, levelNumber) {
        PuzzleDefinition(
            id = ProceduralPuzzleGenerator.puzzleId(size, levelNumber),
            title = "Endless #$levelNumber",
            category = "Endless",
            size = size,
            solution = List(size.dimension * size.dimension) { false },
            colorMap = null,
            isProcedural = true,
            proceduralIndex = levelNumber,
        )
    }
    val displayPuzzle = previewPuzzle ?: placeholderPuzzle
    val inProgressCells = remember(progress?.cellStatesSerialized, size.dimension, isSolved) {
        if (!isSolved && progress != null && progress.cellStatesSerialized.contains('1')) {
            CellState.deserialize(progress.cellStatesSerialized, size.dimension * size.dimension)
        } else {
            null
        }
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (isSolved) {
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = RoundedCornerShape(18.dp),
            )
            .testTag("procedural_card_${size.dimension}_$levelNumber"),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(modifier = Modifier.fillMaxWidth()) {
                PixelArtPreview(
                    puzzle = displayPuzzle,
                    isSolved = isSolved,
                    inProgressCells = inProgressCells,
                    useColorArt = true,
                    cornerRadius = 12.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                ) {
                    Text(
                        text = "#$levelNumber",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                if (isSolved) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Solved",
                            tint = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = if (isSolved) displayPuzzle.title else "Endless #$levelNumber",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isSolved && progress != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (s in 1..3) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = if (s <= progress.bestStars) {
                                    boardColors.starGold
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    Text(
                        text = formatElapsedTime(progress.bestTimeSeconds ?: progress.elapsedSeconds),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = "${size.label} Seeded",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

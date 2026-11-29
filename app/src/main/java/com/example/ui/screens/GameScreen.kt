package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Square
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.PicrossSettings
import com.example.domain.CellState
import com.example.domain.GridSize
import com.example.domain.InputMode
import com.example.ui.GameUiState
import com.example.ui.components.PicrossBoard
import com.example.ui.components.formatElapsedTime
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPicrossBoardColors
import kotlin.math.roundToInt

@Composable
fun GameScreen(
    state: GameUiState,
    settings: PicrossSettings,
    adFeedbackMessage: String?,
    onBack: () -> Unit,
    onSwitchGridSize: (GridSize) -> Unit,
    onToggleSound: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectMode: (InputMode) -> Unit,
    onStrokeStart: () -> Unit,
    onApplyCell: (row: Int, col: Int, targetState: CellState, stepInStroke: Int) -> Boolean,
    onStrokeEnd: () -> Unit,
    onUndo: () -> Unit,
    onHint: () -> Unit,
    onRequestReset: () -> Unit,
    onReopenVictory: () -> Unit,
) {
    BackHandler { onBack() }

    val displayTitle = when {
        state.isSolved -> state.puzzle.title
        state.puzzle.isProcedural -> "Endless #${state.puzzle.proceduralIndex}"
        else -> "Puzzle #${state.puzzle.packIndex.toString().padStart(2, '0')}"
    }
    val bannerText = adFeedbackMessage ?: state.hintMessage

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val isWideLandscape = maxWidth > maxHeight && maxWidth >= 600.dp

            if (isWideLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1.38f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        PicrossBoard(
                            puzzle = state.puzzle,
                            cells = state.cells,
                            rowClueStates = state.rowClueStates,
                            colClueStates = state.colClueStates,
                            inputMode = state.inputMode,
                            isSolved = state.isSolved,
                            showColorArt = state.showColorReveal,
                            isInteractive = !state.isSolved && !state.isGameOver,
                            hapticsEnabled = settings.hapticsEnabled,
                            hintHighlightIndex = state.hintHighlightIndex,
                            errorFlashIndex = state.errorFlashIndex,
                            errorFlashSeq = state.errorFlashSeq,
                            onStrokeStart = onStrokeStart,
                            onApplyCell = onApplyCell,
                            onStrokeEnd = onStrokeEnd,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.86f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            GameTopBar(
                                title = displayTitle,
                                activeSize = state.puzzle.size,
                                soundEnabled = settings.soundEnabled,
                                onBack = onBack,
                                onSwitchGridSize = onSwitchGridSize,
                                onToggleSound = onToggleSound,
                                onOpenSettings = onOpenSettings,
                            )
                            GameStatusStrip(
                                state = state,
                                mistakesModeEnabled = settings.mistakesModeEnabled,
                            )
                            HintStatusBanner(message = bannerText)
                        }

                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (state.isSolved) {
                                Button(
                                    onClick = onReopenVictory,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("reopen_victory_button"),
                                    shape = RoundedCornerShape(16.dp),
                                ) {
                                    Icon(Icons.Filled.EmojiEvents, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("View Completion Summary")
                                }
                            } else {
                                TactileModeSwitch(
                                    currentMode = state.inputMode,
                                    hapticsEnabled = settings.hapticsEnabled,
                                    onSelectMode = onSelectMode,
                                )
                                ActionToolbarRow(
                                    canUndo = state.canUndo,
                                    freeHintsRemaining = settings.freeHintsRemaining,
                                    onUndo = onUndo,
                                    onHint = onHint,
                                    onReset = onRequestReset,
                                )
                            }
                        }

                        Text(
                            text = "Drag straight to lock axis · Long-press for opposite tool",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    GameTopBar(
                        title = displayTitle,
                        activeSize = state.puzzle.size,
                        soundEnabled = settings.soundEnabled,
                        onBack = onBack,
                        onSwitchGridSize = onSwitchGridSize,
                        onToggleSound = onToggleSound,
                        onOpenSettings = onOpenSettings,
                    )

                    Spacer(Modifier.height(4.dp))

                    GameStatusStrip(
                        state = state,
                        mistakesModeEnabled = settings.mistakesModeEnabled,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )

                    if (bannerText != null) {
                        Spacer(Modifier.height(6.dp))
                        HintStatusBanner(
                            message = bannerText,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        PicrossBoard(
                            puzzle = state.puzzle,
                            cells = state.cells,
                            rowClueStates = state.rowClueStates,
                            colClueStates = state.colClueStates,
                            inputMode = state.inputMode,
                            isSolved = state.isSolved,
                            showColorArt = state.showColorReveal,
                            isInteractive = !state.isSolved && !state.isGameOver,
                            hapticsEnabled = settings.hapticsEnabled,
                            hintHighlightIndex = state.hintHighlightIndex,
                            errorFlashIndex = state.errorFlashIndex,
                            errorFlashSeq = state.errorFlashSeq,
                            onStrokeStart = onStrokeStart,
                            onApplyCell = onApplyCell,
                            onStrokeEnd = onStrokeEnd,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    // Tactile Bottom Controls Dock
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .navigationBarsPadding()
                            .padding(bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (state.isSolved) {
                            Button(
                                onClick = onReopenVictory,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("reopen_victory_button"),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("View Completion Summary")
                            }
                        } else {
                            TactileModeSwitch(
                                currentMode = state.inputMode,
                                hapticsEnabled = settings.hapticsEnabled,
                                onSelectMode = onSelectMode,
                            )
                            ActionToolbarRow(
                                canUndo = state.canUndo,
                                freeHintsRemaining = settings.freeHintsRemaining,
                                onUndo = onUndo,
                                onHint = onHint,
                                onReset = onRequestReset,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GameTopBar(
    title: String,
    activeSize: GridSize,
    soundEnabled: Boolean,
    onBack: () -> Unit,
    onSwitchGridSize: (GridSize) -> Unit,
    onToggleSound: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("game_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.nav_back),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleSound,
                    modifier = Modifier.testTag("game_sound_toggle"),
                ) {
                    Icon(
                        imageVector = if (soundEnabled) {
                            Icons.AutoMirrored.Filled.VolumeUp
                        } else {
                            Icons.AutoMirrored.Filled.VolumeOff
                        },
                        contentDescription = stringResource(
                            if (soundEnabled) R.string.action_sound_on else R.string.action_sound_off,
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("game_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.action_settings),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Top Bar Compact Grid Size Selector (5×5 · 10×10 · 15×15)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            GridSize.entries.forEach { size ->
                val isSelected = size == activeSize
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shadowElevation = if (isSelected) 1.5.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { onSwitchGridSize(size) }
                        .testTag("topbar_size_${size.dimension}"),
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = size.label,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = size.difficultyLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GameStatusStrip(
    state: GameUiState,
    mistakesModeEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val boardColors = LocalPicrossBoardColors.current
    val percent = (state.filledCorrectOrTotalProgress * 100f).roundToInt().coerceIn(0, 100)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (mistakesModeEnabled) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.testTag("lives_indicator"),
                ) {
                    for (i in 1..state.maxLives) {
                        val alive = i <= state.livesRemaining
                        Icon(
                            imageVector = if (alive) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = if (alive) "Life remaining" else "Life lost",
                            tint = if (alive) boardColors.heartRed else boardColors.heartEmpty,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.testTag("relaxed_mode_indicator"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Spa,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = "Relaxed",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.testTag("timer_display"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Timer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = formatElapsedTime(state.elapsedSeconds),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Text(
                    text = "$percent%",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun HintStatusBanner(
    message: String?,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        if (message != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lightbulb,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

/**
 * Chunky, tactile 3D segmented switch for "Fill" vs "Mark X" with raised keycap styling
 * and crisp haptic feedback on tap.
 */
@Composable
private fun TactileModeSwitch(
    currentMode: InputMode,
    hapticsEnabled: Boolean,
    onSelectMode: (InputMode) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val boardColors = LocalPicrossBoardColors.current
    val fillSelected = currentMode == InputMode.FILL

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(boardColors.trayBackground)
            .border(1.5.dp, boardColors.trayInnerBorder, RoundedCornerShape(18.dp))
            .padding(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TactileSwitchCap(
                selected = fillSelected,
                activeContainer = MaterialTheme.colorScheme.primary,
                activeLip = boardColors.cellFilledShadow,
                activeContent = MaterialTheme.colorScheme.onPrimary,
                inactiveContent = MaterialTheme.colorScheme.onSurfaceVariant,
                icon = Icons.Filled.Square,
                label = stringResource(R.string.mode_fill),
                onClick = {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onSelectMode(InputMode.FILL)
                },
                testTag = "mode_fill_button",
                modifier = Modifier.weight(1f),
            )

            TactileSwitchCap(
                selected = !fillSelected,
                activeContainer = MaterialTheme.colorScheme.secondary,
                activeLip = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f),
                activeContent = MaterialTheme.colorScheme.onSecondary,
                inactiveContent = MaterialTheme.colorScheme.onSurfaceVariant,
                icon = Icons.Filled.Close,
                label = stringResource(R.string.mode_mark_x),
                onClick = {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onSelectMode(InputMode.MARK_X)
                },
                testTag = "mode_mark_x_button",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TactileSwitchCap(
    selected: Boolean,
    activeContainer: Color,
    activeLip: Color,
    activeContent: Color,
    inactiveContent: Color,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) activeContainer else Color.Transparent,
        label = "capBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) activeContent else inactiveContent,
        label = "capFg",
    )
    val capShape = RoundedCornerShape(13.dp)

    Box(
        modifier = modifier
            .fillMaxHeight()
            .then(
                if (selected) {
                    Modifier
                        .shadow(3.dp, capShape)
                        .clip(capShape)
                        .background(activeLip)
                        .padding(bottom = 3.dp)
                        .clip(capShape)
                        .background(bg)
                } else {
                    Modifier.clip(capShape)
                },
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(19.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun ActionToolbarRow(
    canUndo: Boolean,
    freeHintsRemaining: Int,
    onUndo: () -> Unit,
    onHint: () -> Unit,
    onReset: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActionDockButton(
            icon = Icons.AutoMirrored.Filled.Undo,
            label = stringResource(R.string.action_undo),
            enabled = canUndo,
            onClick = onUndo,
            testTag = "undo_button",
            modifier = Modifier.weight(1f),
        )

        // Hint button with tabular free-hint count or Rewarded AD badge
        HintDockButton(
            freeHintsRemaining = freeHintsRemaining,
            onClick = onHint,
            modifier = Modifier.weight(1.15f),
        )

        ActionDockButton(
            icon = Icons.Filled.Refresh,
            label = stringResource(R.string.action_reset),
            enabled = true,
            onClick = onReset,
            testTag = "reset_button",
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun HintDockButton(
    freeHintsRemaining: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRewardAdMode = freeHintsRemaining <= 0
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = modifier
            .height(48.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .testTag("hint_button"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isRewardAdMode) Icons.Filled.PlayCircle else Icons.Filled.Lightbulb,
                contentDescription = stringResource(R.string.action_hint),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.action_hint),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Spacer(Modifier.width(6.dp))
            Surface(
                shape = RoundedCornerShape(7.dp),
                color = if (isRewardAdMode) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
            ) {
                Text(
                    text = if (isRewardAdMode) "AD" else freeHintsRemaining.toString(),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = if (isRewardAdMode) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun ActionDockButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = if (enabled) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        shadowElevation = if (enabled) 1.dp else 0.dp,
        modifier = modifier
            .height(48.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val tint = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            }
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = tint,
                maxLines = 1,
            )
        }
    }
}

package com.nonogram.logicpuzzle

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nonogram.logicpuzzle.domain.CuratedPuzzles
import com.nonogram.logicpuzzle.domain.ProceduralPuzzleGenerator
import com.nonogram.logicpuzzle.ui.AppScreen
import com.nonogram.logicpuzzle.ui.NonogramViewModel
import com.nonogram.logicpuzzle.ui.components.GameOverDialog
import com.nonogram.logicpuzzle.ui.components.HintRewardDialog
import com.nonogram.logicpuzzle.ui.components.ResetConfirmDialog
import com.nonogram.logicpuzzle.ui.components.SettingsBottomSheet
import com.nonogram.logicpuzzle.ui.components.VictoryModal
import com.nonogram.logicpuzzle.ui.screens.GameScreen
import com.nonogram.logicpuzzle.ui.screens.HomeScreen
import com.nonogram.logicpuzzle.ui.theme.NonogramTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NonogramApp()
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun NonogramApp(viewModel: NonogramViewModel = viewModel()) {
    val context = LocalContext.current
    val activity = context.findActivity()

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val allProgress by viewModel.allProgress.collectAsStateWithLifecycle()
    val adAvailability by viewModel.adAvailability.collectAsStateWithLifecycle()
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val selectedSize by viewModel.selectedSize.collectAsStateWithLifecycle()
    val extraProceduralCount by viewModel.extraProceduralCount.collectAsStateWithLifecycle()
    val gameState by viewModel.gameState.collectAsStateWithLifecycle()
    val showSettings by viewModel.showSettingsSheet.collectAsStateWithLifecycle()
    val showResetDialog by viewModel.showResetDialog.collectAsStateWithLifecycle()
    val showHintAdDialog by viewModel.showHintAdDialog.collectAsStateWithLifecycle()
    val adFeedbackMessage by viewModel.adFeedbackMessage.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()

    NonogramTheme(themePreference = settings.themePreference) {
        Crossfade(
            targetState = currentScreen,
            animationSpec = tween(durationMillis = 220),
            label = "screenTransition",
        ) { screen ->
            when (screen) {
                AppScreen.HOME -> {
                    HomeScreen(
                        selectedSize = selectedSize,
                        allProgress = allProgress,
                        settings = settings,
                        proceduralVisibleCount = extraProceduralCount[selectedSize] ?: 6,
                        isGenerating = isGenerating,
                        resolvePuzzleForPreview = { id ->
                            CuratedPuzzles.findById(id)
                                ?: ProceduralPuzzleGenerator.parseId(id)?.let { (sz, idx) ->
                                    viewModel.getProceduralPreview(sz, idx)
                                }
                        },
                        getProceduralPreview = { sz, idx -> viewModel.getProceduralPreview(sz, idx) },
                        onSelectSize = viewModel::selectGridSize,
                        onOpenPuzzle = viewModel::openPuzzle,
                        onOpenPuzzleById = viewModel::openPuzzleById,
                        onOpenProcedural = viewModel::openProceduralPuzzle,
                        onExpandProcedural = viewModel::expandProceduralList,
                        onToggleSound = viewModel::toggleSound,
                        onOpenSettings = viewModel::openSettings,
                    )
                }

                AppScreen.GAME -> {
                    val activeGame = gameState
                    if (activeGame != null) {
                        GameScreen(
                            state = activeGame,
                            settings = settings,
                            adFeedbackMessage = adFeedbackMessage,
                            onBack = viewModel::navigateHome,
                            onSwitchGridSize = viewModel::switchGridSizeInGame,
                            onToggleSound = viewModel::toggleSound,
                            onOpenSettings = viewModel::openSettings,
                            onSelectMode = viewModel::setInputMode,
                            onStrokeStart = viewModel::beginStroke,
                            onApplyCell = viewModel::applyCellTarget,
                            onStrokeEnd = viewModel::endStroke,
                            onUndo = viewModel::undo,
                            onHint = viewModel::onHintClicked,
                            onRequestReset = viewModel::requestResetDialog,
                            onReopenVictory = viewModel::reopenVictoryModal,
                        )
                    }
                }
            }
        }

        // Victory Celebration Modal (Next Puzzle triggers pacing-capped after-game interstitial)
        val activeGame = gameState
        if (currentScreen == AppScreen.GAME && activeGame != null && activeGame.showVictoryModal) {
            VictoryModal(
                state = activeGame,
                onToggleColorArt = viewModel::toggleVictoryColorReveal,
                onNextPuzzle = { viewModel.openNextPuzzleWithAd(activity) },
                onLevelSelect = {
                    viewModel.dismissVictoryModal()
                    viewModel.navigateHome()
                },
                onDismiss = viewModel::dismissVictoryModal,
            )
        }

        // Game Over Dialog with Rewarded Video Revive (+1 Heart)
        if (currentScreen == AppScreen.GAME && activeGame != null && activeGame.isGameOver) {
            GameOverDialog(
                adAvailability = adAvailability,
                onWatchReviveAd = { viewModel.watchReviveRewardedAd(activity) },
                onRestart = viewModel::resetCurrentPuzzle,
                onContinueRelaxed = viewModel::continueInRelaxedMode,
            )
        }

        // Rewarded Hint Ad Dialog (when free hints reach 0)
        if (currentScreen == AppScreen.GAME && showHintAdDialog) {
            HintRewardDialog(
                adAvailability = adAvailability,
                onWatchHintAd = { viewModel.watchHintRewardedAd(activity) },
                onDismiss = viewModel::dismissHintAdDialog,
            )
        }

        // Reset Confirmation Dialog
        if (showResetDialog) {
            ResetConfirmDialog(
                onConfirm = viewModel::resetCurrentPuzzle,
                onDismiss = viewModel::dismissResetDialog,
            )
        }

        // Settings & Theme Switcher Sheet
        if (showSettings) {
            SettingsBottomSheet(
                settings = settings,
                onSoundChange = viewModel::setSoundEnabled,
                onHapticsChange = viewModel::setHapticsEnabled,
                onMistakesModeChange = viewModel::setMistakesModeEnabled,
                onAutoCrossChange = viewModel::setAutoCrossCompletedLines,
                onThemeChange = viewModel::setThemePreference,
                onDismiss = viewModel::closeSettings,
            )
        }
    }
}

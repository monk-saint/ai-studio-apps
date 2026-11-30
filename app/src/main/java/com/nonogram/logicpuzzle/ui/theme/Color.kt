package com.nonogram.logicpuzzle.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// "Warm Paper" Custom Tactile Light Palette (Default)
val WarmPaperBackground = Color(0xFFF6F1E7)       // Soft cream background
val WarmPaperSurface = Color(0xFFFFFCF6)          // Warm ivory card
val WarmPaperSand = Color(0xFFEAE2D3)             // Warm sand clue headers & recessed controls
val WarmPaperInk = Color(0xFF23201D)              // Crisp charcoal ink
val WarmPaperMuted = Color(0xFF6B6257)            // Warm taupe secondary text
val TerracottaAccent = Color(0xFFD96B43)          // Terracotta/amber filled tiles & active buttons
val TerracottaContainer = Color(0xFFFBE5DB)
val TerracottaDeep = Color(0xFF9C4222)
val PaperSage = Color(0xFF2D8659)                 // Completed clue emerald
val PaperSageContainer = Color(0xFFDCF1E5)
val WarmAmberGold = Color(0xFFE09A34)
val PaperOutline = Color(0xFFD6CBB8)
val PaperOutlineSubtle = Color(0xFFE5DCCB)

// "Midnight Slate" Custom Tactile Dark Palette
val MidnightBackground = Color(0xFF16181D)        // Deep charcoal background
val MidnightSurface = Color(0xFF1F222A)           // Elevated slate surface
val MidnightHeader = Color(0xFF272B35)            // Slate clue headers & docks
val MidnightInk = Color(0xFFF4F1EA)               // High-contrast warm ivory text
val MidnightMuted = Color(0xFF9AA3B5)             // Cool muted text
val MidnightAmber = Color(0xFFF59E0B)             // Warm amber filled tiles & primary accent
val MidnightAmberContainer = Color(0xFF3E2D10)
val MidnightSky = Color(0xFF38BDF8)               // Luminous sky accent for highlights & secondary
val MidnightSkyContainer = Color(0xFF133244)
val MidnightEmerald = Color(0xFF34D399)
val MidnightEmeraldContainer = Color(0xFF133629)
val MidnightCoral = Color(0xFFF87171)
val MidnightOutline = Color(0xFF3A404F)
val MidnightOutlineSubtle = Color(0xFF2B303D)

@Immutable
data class NonogramBoardColors(
    val trayBackground: Color,
    val trayInnerBorder: Color,
    val cellEmpty: Color,
    val cellFilled: Color,
    val cellFilledHighlight: Color,
    val cellFilledShadow: Color,
    val cellCross: Color,
    val cellHintHighlight: Color,
    val cellErrorFlash: Color,
    val gridLineMinor: Color,
    val gridLineMajor: Color,
    val gridBorderOuter: Color,
    val activeLineHighlight: Color,
    val clueBackground: Color,
    val clueBackgroundActive: Color,
    val clueBackgroundComplete: Color,
    val clueTextNormal: Color,
    val clueTextMatched: Color,
    val clueStrikeColor: Color,
    val clueCheckColor: Color,
    val clueTextError: Color,
    val starGold: Color,
    val heartRed: Color,
    val heartEmpty: Color,
)

val WarmPaperBoardColors = NonogramBoardColors(
    trayBackground = Color(0xFFEDE5D6),
    trayInnerBorder = Color(0xFFD2C6B1),
    cellEmpty = Color(0xFFFFFDF8),
    cellFilled = Color(0xFFD96B43),
    cellFilledHighlight = Color(0xFFEC8E6A),
    cellFilledShadow = Color(0xFFA94A27),
    cellCross = Color(0xFF23201D),
    cellHintHighlight = Color(0xFFE09A34),
    cellErrorFlash = Color(0xFFD63E3E),
    gridLineMinor = Color(0xFFDDD3C2),
    gridLineMajor = Color(0xFF5D5348),
    gridBorderOuter = Color(0xFF23201D),
    activeLineHighlight = Color(0x1FD96B43),
    clueBackground = Color(0xFFEAE2D3),
    clueBackgroundActive = Color(0xFFF6D9CB),
    clueBackgroundComplete = Color(0xFFDCEEE4),
    clueTextNormal = Color(0xFF23201D),
    clueTextMatched = Color(0xFF9C9184),
    clueStrikeColor = Color(0xFF9C9184),
    clueCheckColor = Color(0xFF2D8659),
    clueTextError = Color(0xFFC93B2B),
    starGold = Color(0xFFE09A34),
    heartRed = Color(0xFFD94A38),
    heartEmpty = Color(0xFFD5CBB8),
)

val MidnightSlateBoardColors = NonogramBoardColors(
    trayBackground = Color(0xFF1D2028),
    trayInnerBorder = Color(0xFF343A48),
    cellEmpty = Color(0xFF232732),
    cellFilled = Color(0xFFF59E0B),
    cellFilledHighlight = Color(0xFFFBBF24),
    cellFilledShadow = Color(0xFFB46906),
    cellCross = Color(0xFF38BDF8),
    cellHintHighlight = Color(0xFF38BDF8),
    cellErrorFlash = Color(0xFFF87171),
    gridLineMinor = Color(0xFF323847),
    gridLineMajor = Color(0xFF8B95AA),
    gridBorderOuter = Color(0xFFC4CCD9),
    activeLineHighlight = Color(0x2438BDF8),
    clueBackground = Color(0xFF262A35),
    clueBackgroundActive = Color(0xFF1B3A4E),
    clueBackgroundComplete = Color(0xFF173529),
    clueTextNormal = Color(0xFFF4F1EA),
    clueTextMatched = Color(0xFF636B7C),
    clueStrikeColor = Color(0xFF6D7689),
    clueCheckColor = Color(0xFF34D399),
    clueTextError = Color(0xFFF87171),
    starGold = Color(0xFFF59E0B),
    heartRed = Color(0xFFF87171),
    heartEmpty = Color(0xFF353B4A),
)

val LocalNonogramBoardColors = staticCompositionLocalOf { WarmPaperBoardColors }

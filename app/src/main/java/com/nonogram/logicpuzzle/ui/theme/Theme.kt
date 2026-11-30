package com.nonogram.logicpuzzle.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

private val WarmPaperColorScheme = lightColorScheme(
    primary = TerracottaAccent,
    onPrimary = Color.White,
    primaryContainer = TerracottaContainer,
    onPrimaryContainer = TerracottaDeep,
    secondary = WarmPaperInk,
    onSecondary = WarmPaperSurface,
    secondaryContainer = WarmPaperSand,
    onSecondaryContainer = WarmPaperInk,
    tertiary = PaperSage,
    onTertiary = Color.White,
    tertiaryContainer = PaperSageContainer,
    onTertiaryContainer = Color(0xFF14432C),
    background = WarmPaperBackground,
    onBackground = WarmPaperInk,
    surface = WarmPaperSurface,
    onSurface = WarmPaperInk,
    surfaceVariant = WarmPaperSand,
    onSurfaceVariant = WarmPaperMuted,
    outline = PaperOutline,
    outlineVariant = PaperOutlineSubtle,
    error = Color(0xFFC93B2B),
    onError = Color.White,
    errorContainer = Color(0xFFFCE3DF),
    onErrorContainer = Color(0xFF5D1D14),
)

private val MidnightSlateColorScheme = darkColorScheme(
    primary = MidnightAmber,
    onPrimary = Color(0xFF1B1304),
    primaryContainer = MidnightAmberContainer,
    onPrimaryContainer = Color(0xFFFDE6B8),
    secondary = MidnightSky,
    onSecondary = Color(0xFF061E2B),
    secondaryContainer = MidnightSkyContainer,
    onSecondaryContainer = Color(0xFFCAEFFF),
    tertiary = MidnightEmerald,
    onTertiary = Color(0xFF05291C),
    tertiaryContainer = MidnightEmeraldContainer,
    onTertiaryContainer = Color(0xFFBBF2DC),
    background = MidnightBackground,
    onBackground = MidnightInk,
    surface = MidnightSurface,
    onSurface = MidnightInk,
    surfaceVariant = MidnightHeader,
    onSurfaceVariant = MidnightMuted,
    outline = MidnightOutline,
    outlineVariant = MidnightOutlineSubtle,
    error = MidnightCoral,
    onError = Color(0xFF330F0A),
    errorContainer = Color(0xFF471F1D),
    onErrorContainer = Color(0xFFFFD8D5),
)

enum class ThemePreference(val value: Int) {
    LIGHT(1),   // Warm Paper (Default)
    DARK(2),    // Midnight Slate
    SYSTEM(0);

    companion object {
        fun fromInt(value: Int): ThemePreference = entries.firstOrNull { it.value == value } ?: LIGHT
    }
}

@Composable
fun NonogramTheme(
    themePreference: ThemePreference = ThemePreference.LIGHT,
    content: @Composable () -> Unit,
) {
    val useDarkTheme = when (themePreference) {
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDarkTheme) MidnightSlateColorScheme else WarmPaperColorScheme
    val boardColors = if (useDarkTheme) MidnightSlateBoardColors else WarmPaperBoardColors

    CompositionLocalProvider(LocalNonogramBoardColors provides boardColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NonogramTypography,
            content = content,
        )
    }
}

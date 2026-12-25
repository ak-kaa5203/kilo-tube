package com.kilotube.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.kilotube.app.data.AppColorPalette
import com.kilotube.app.data.AppThemeMode

private data class AccentTokens(
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkContainer: Color,
    val darkOnContainer: Color,
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightContainer: Color,
    val lightOnContainer: Color,
    val darkBgTint: Color,
    val darkCardTint: Color,
    val lightBgTint: Color,
    val lightCardTint: Color
)

private fun accentTokensFor(palette: AppColorPalette): AccentTokens = when (palette) {
    AppColorPalette.COFFEE -> AccentTokens(
        darkPrimary = Color(0xFFD9A066),
        darkOnPrimary = Color(0xFF1A1008),
        darkContainer = Color(0xFF3A2518),
        darkOnContainer = Color(0xFFF5DFC8),
        lightPrimary = Color(0xFF7B4B2A),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightContainer = Color(0xFFF0DFCD),
        lightOnContainer = Color(0xFF2D190C),
        darkBgTint = Color(0xFF120D0A),
        darkCardTint = Color(0xFF211812),
        lightBgTint = Color(0xFFFAF6F1),
        lightCardTint = Color(0xFFEEE5DA)
    )
    AppColorPalette.VIOLET -> AccentTokens(
        darkPrimary = Color(0xFF9F7AEA),
        darkOnPrimary = Color(0xFF110A24),
        darkContainer = Color(0xFF2A1D4A),
        darkOnContainer = Color(0xFFE7DEFF),
        lightPrimary = Color(0xFF6D28D9),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightContainer = Color(0xFFEDE9FE),
        lightOnContainer = Color(0xFF2E1065),
        darkBgTint = Color(0xFF0D0C18),
        darkCardTint = Color(0xFF19172B),
        lightBgTint = Color(0xFFF9F8FF),
        lightCardTint = Color(0xFFEDEBF8)
    )
    AppColorPalette.EMERALD -> AccentTokens(
        darkPrimary = Color(0xFF34D399),
        darkOnPrimary = Color(0xFF042117),
        darkContainer = Color(0xFF0F3528),
        darkOnContainer = Color(0xFFCFFAEA),
        lightPrimary = Color(0xFF059669),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightContainer = Color(0xFFD1FAE5),
        lightOnContainer = Color(0xFF064E3B),
        darkBgTint = Color(0xFF0A1210),
        darkCardTint = Color(0xFF14211D),
        lightBgTint = Color(0xFFF6FBF9),
        lightCardTint = Color(0xFFE5F2ED)
    )
    AppColorPalette.AMBER -> AccentTokens(
        darkPrimary = Color(0xFFF59E0B),
        darkOnPrimary = Color(0xFF1C1102),
        darkContainer = Color(0xFF3D2807),
        darkOnContainer = Color(0xFFFDEBC4),
        lightPrimary = Color(0xFFD97706),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightContainer = Color(0xFFFEF3C7),
        lightOnContainer = Color(0xFF451A03),
        darkBgTint = Color(0xFF110F0B),
        darkCardTint = Color(0xFF1F1A12),
        lightBgTint = Color(0xFFFDFBF6),
        lightCardTint = Color(0xFFF3ECE0)
    )
    else -> AccentTokens(
        darkPrimary = Color(0xFFFF3B4E),
        darkOnPrimary = Color(0xFFFFFFFF),
        darkContainer = Color(0xFF471219),
        darkOnContainer = Color(0xFFFFDADE),
        lightPrimary = Color(0xFFE51D36),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightContainer = Color(0xFFFFDCE0),
        lightOnContainer = Color(0xFF3E000A),
        darkBgTint = Color(0xFF0E0E12),
        darkCardTint = Color(0xFF1A1A22),
        lightBgTint = Color(0xFFFAFAFC),
        lightCardTint = Color(0xFFEEEFF4)
    )
}

private fun buildDarkScheme(tokens: AccentTokens, oled: Boolean): ColorScheme = darkColorScheme(
    primary = tokens.darkPrimary,
    onPrimary = tokens.darkOnPrimary,
    primaryContainer = tokens.darkContainer,
    onPrimaryContainer = tokens.darkOnContainer,
    secondary = tokens.darkPrimary.copy(alpha = 0.85f),
    background = if (oled) Color(0xFF000000) else tokens.darkBgTint,
    surface = if (oled) Color(0xFF000000) else tokens.darkBgTint,
    surfaceVariant = if (oled) Color(0xFF121216) else tokens.darkCardTint,
    onBackground = Color(0xFFF5F5F8),
    onSurface = Color(0xFFF5F5F8),
    onSurfaceVariant = Color(0xFFA8A8B2)
)

private fun buildLightScheme(tokens: AccentTokens): ColorScheme = lightColorScheme(
    primary = tokens.lightPrimary,
    onPrimary = tokens.lightOnPrimary,
    primaryContainer = tokens.lightContainer,
    onPrimaryContainer = tokens.lightOnContainer,
    secondary = tokens.lightPrimary.copy(alpha = 0.82f),
    background = tokens.lightBgTint,
    surface = tokens.lightBgTint,
    surfaceVariant = tokens.lightCardTint,
    onBackground = Color(0xFF16161A),
    onSurface = Color(0xFF16161A),
    onSurfaceVariant = Color(0xFF5D5F68)
)

@Composable
fun KiloTubeTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    colorPalette: AppColorPalette = AppColorPalette.DEFAULT,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val context = LocalContext.current
    val tokens = accentTokensFor(colorPalette)
    val useDynamic = colorPalette == AppColorPalette.DYNAMIC &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val colorScheme = when (themeMode) {
        AppThemeMode.OLED -> {
            if (useDynamic) {
                dynamicDarkColorScheme(context).copy(
                    background = Color(0xFF000000),
                    surface = Color(0xFF000000),
                    surfaceVariant = Color(0xFF121216)
                )
            } else buildDarkScheme(tokens, oled = true)
        }
        AppThemeMode.DARK -> {
            if (useDynamic) dynamicDarkColorScheme(context)
            else buildDarkScheme(tokens, oled = false)
        }
        AppThemeMode.LIGHT -> {
            if (useDynamic) dynamicLightColorScheme(context)
            else buildLightScheme(tokens)
        }
        AppThemeMode.SYSTEM -> {
            if (useDynamic) {
                if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (systemDark) buildDarkScheme(tokens, oled = false) else buildLightScheme(tokens)
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}

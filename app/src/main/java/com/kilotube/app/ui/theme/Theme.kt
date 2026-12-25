package com.kilotube.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.kilotube.app.data.AppThemeMode

/**
 * FekaTube Coffee / Espresso signature brand palette.
 * Warm crema caramel accents over deep roasted espresso & oat-milk light surfaces.
 */
private val FekaDarkColorScheme = darkColorScheme(
    primary = Color(0xFFD9A066),           // Warm crema / caramel
    onPrimary = Color(0xFF1A1008),         // Deep espresso ink
    primaryContainer = Color(0xFF3A2518),  // Roasted mocha
    onPrimaryContainer = Color(0xFFF5DFC8),
    secondary = Color(0xFFC49A74),         // Warm latte
    onSecondary = Color(0xFF1A1008),
    background = Color(0xFF120D0A),        // Deep espresso
    surface = Color(0xFF120D0A),
    surfaceVariant = Color(0xFF211812),    // Dark cocoa card
    onBackground = Color(0xFFF5ECE3),      // Soft oat cream
    onSurface = Color(0xFFF5ECE3),
    onSurfaceVariant = Color(0xFFB5A394)   // Warm taupe
)

private val FekaOledColorScheme = darkColorScheme(
    primary = Color(0xFFD9A066),
    onPrimary = Color(0xFF1A1008),
    primaryContainer = Color(0xFF2E1D13),
    onPrimaryContainer = Color(0xFFF5DFC8),
    secondary = Color(0xFFC49A74),
    onSecondary = Color(0xFF1A1008),
    background = Color(0xFF000000),        // True OLED black
    surface = Color(0xFF000000),
    surfaceVariant = Color(0xFF16100C),    // Subtle espresso tint
    onBackground = Color(0xFFF7EFE6),
    onSurface = Color(0xFFF7EFE6),
    onSurfaceVariant = Color(0xFFA89687)
)

private val FekaLightColorScheme = lightColorScheme(
    primary = Color(0xFF7B4B2A),           // Rich roasted coffee
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF0DFCD),  // Warm latte foam
    onPrimaryContainer = Color(0xFF2D190C),
    secondary = Color(0xFFA6754F),
    background = Color(0xFFFAF6F1),        // Oat milk off-white
    surface = Color(0xFFFAF6F1),
    surfaceVariant = Color(0xFFEEE5DA),    // Soft cream card
    onBackground = Color(0xFF1E140E),      // Espresso ink
    onSurface = Color(0xFF1E140E),
    onSurfaceVariant = Color(0xFF6B5849)
)

@Composable
fun KiloTubeTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val colorScheme = when (themeMode) {
        AppThemeMode.OLED -> FekaOledColorScheme
        AppThemeMode.DARK -> FekaDarkColorScheme
        AppThemeMode.LIGHT -> FekaLightColorScheme
        AppThemeMode.SYSTEM -> if (systemDark) FekaDarkColorScheme else FekaLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}

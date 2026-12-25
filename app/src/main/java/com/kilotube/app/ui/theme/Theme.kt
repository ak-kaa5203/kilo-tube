package com.kilotube.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.kilotube.app.data.AppThemeMode

private val KiloDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFF4D5E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF4A151B),
    onPrimaryContainer = Color(0xFFFFDADE),
    secondary = Color(0xFFE5B8BE),
    background = Color(0xFF0E0E12),
    surface = Color(0xFF0E0E12),
    surfaceVariant = Color(0xFF1A1A22),
    onBackground = Color(0xFFF3F3F7),
    onSurface = Color(0xFFF3F3F7),
    onSurfaceVariant = Color(0xFFAAAAAE)
)

private val KiloOledColorScheme = darkColorScheme(
    primary = Color(0xFFFF4D5E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF3E1015),
    onPrimaryContainer = Color(0xFFFFDADE),
    secondary = Color(0xFFE5B8BE),
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceVariant = Color(0xFF121216),
    onBackground = Color(0xFFF7F7FA),
    onSurface = Color(0xFFF7F7FA),
    onSurfaceVariant = Color(0xFF9C9CA4)
)

private val KiloLightColorScheme = lightColorScheme(
    primary = Color(0xFFD92638),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDAD9),
    onPrimaryContainer = Color(0xFF410006),
    background = Color(0xFFFAFAFC),
    surface = Color(0xFFFAFAFC),
    surfaceVariant = Color(0xFFEEEFF4),
    onBackground = Color(0xFF17171B),
    onSurface = Color(0xFF17171B),
    onSurfaceVariant = Color(0xFF5D5D66)
)

@Composable
fun KiloTubeTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val colorScheme = when (themeMode) {
        AppThemeMode.OLED -> KiloOledColorScheme
        AppThemeMode.DARK -> {
            if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                dynamicDarkColorScheme(LocalContext.current)
            } else KiloDarkColorScheme
        }
        AppThemeMode.LIGHT -> {
            if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                dynamicLightColorScheme(LocalContext.current)
            } else KiloLightColorScheme
        }
        AppThemeMode.SYSTEM -> {
            if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val context = LocalContext.current
                if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else if (systemDark) KiloDarkColorScheme else KiloLightColorScheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}

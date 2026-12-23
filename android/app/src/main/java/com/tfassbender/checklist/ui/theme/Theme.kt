package com.tfassbender.checklist.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// The colors of the web app (Tailwind's gray, blue, red and green, see frontend/src/index.css)
private val Gray50 = Color(0xFFF9FAFB)
private val Gray100 = Color(0xFFF3F4F6)
private val Gray200 = Color(0xFFE5E7EB)
private val Gray300 = Color(0xFFD1D5DB)
private val Gray400 = Color(0xFF9CA3AF)
private val Gray600 = Color(0xFF4B5563)
private val Gray700 = Color(0xFF374151)
private val Gray800 = Color(0xFF1F2937)
private val Gray900 = Color(0xFF111827)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2563EB), onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE), onPrimaryContainer = Color(0xFF1E40AF),
    secondaryContainer = Gray200, onSecondaryContainer = Gray800,
    background = Gray50, onBackground = Gray900,
    surface = Color.White, onSurface = Gray900,
    surfaceVariant = Gray200, onSurfaceVariant = Gray600,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White, surfaceContainerHighest = Gray100,
    outline = Gray300, outlineVariant = Gray200,
    error = Color(0xFFDC2626), onError = Color.White,
    inverseSurface = Gray800, inverseOnSurface = Gray100,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF3B82F6), onPrimary = Color.White,
    primaryContainer = Color(0xFF1E3A8A), onPrimaryContainer = Color(0xFFBFDBFE),
    secondaryContainer = Gray700, onSecondaryContainer = Gray200,
    background = Gray900, onBackground = Gray100,
    surface = Gray800, onSurface = Gray100,
    surfaceVariant = Gray700, onSurfaceVariant = Gray400,
    surfaceContainerLowest = Gray900, surfaceContainerLow = Gray800, surfaceContainer = Gray800,
    surfaceContainerHigh = Gray800, surfaceContainerHighest = Gray700,
    outline = Gray600, outlineVariant = Gray700,
    error = Color(0xFFF87171), onError = Gray900,
    inverseSurface = Gray200, inverseOnSurface = Gray900,
)

/** Completed lists. */
val ColorScheme.success: Color
    get() = if (background.luminance() < 0.5f) Color(0xFF4ADE80) else Color(0xFF16A34A)

/** Light or dark like the system. */
@Composable
fun ChecklistTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors, content = content)
}

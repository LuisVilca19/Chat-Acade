package com.example.aulavirtualr.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val AulaDarkColors = darkColorScheme(
    primary = AulaWhite,
    onPrimary = AulaBlack,
    primaryContainer = AulaSurfaceElevated,
    onPrimaryContainer = AulaText,
    secondary = AulaTextMuted,
    onSecondary = AulaBlack,
    secondaryContainer = AulaSurfaceElevated,
    onSecondaryContainer = AulaText,
    tertiary = AulaBlue,
    onTertiary = AulaWhite,
    background = AulaBlack,
    onBackground = AulaText,
    surface = AulaSurface,
    onSurface = AulaText,
    surfaceVariant = AulaSurfaceElevated,
    onSurfaceVariant = AulaTextMuted,
    outline = AulaBorder,
    error = AulaRed,
    onError = AulaBlack
)

@Composable
fun AulaVirtualRTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AulaDarkColors,
        typography = Typography,
        content = content
    )
}

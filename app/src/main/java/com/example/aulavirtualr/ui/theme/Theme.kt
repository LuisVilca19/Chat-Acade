package com.example.aulavirtualr.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val LocalDarkTheme = staticCompositionLocalOf { false }

private val UnamLightColors = lightColorScheme(
    primary = UnamBlue,
    onPrimary = UnamSurfaceLight,
    primaryContainer = UnamBlueSoft,
    onPrimaryContainer = UnamBlueDeep,
    secondary = UnamTealText,
    onSecondary = UnamSurfaceLight,
    secondaryContainer = UnamTealSoft,
    onSecondaryContainer = Color(0xFF003B3B),
    tertiary = UnamTeal,
    onTertiary = UnamBlueDeep,
    background = UnamBackgroundLight,
    onBackground = UnamOnBackgroundLight,
    surface = UnamSurfaceLight,
    onSurface = UnamOnBackgroundLight,
    surfaceVariant = UnamSurfaceVariantLight,
    onSurfaceVariant = UnamOnSurfaceVariantLight,
    outline = UnamOutlineLight,
    outlineVariant = UnamSurfaceVariantLight,
    error = Color(0xFFB3261E),
    onError = UnamSurfaceLight
)

private val UnamDarkColors = darkColorScheme(
    primary = UnamPrimaryDark,
    onPrimary = UnamOnPrimaryDark,
    primaryContainer = UnamPrimaryContainerDark,
    onPrimaryContainer = UnamOnPrimaryContainerDark,
    secondary = UnamTealDark,
    onSecondary = UnamOnTealDark,
    secondaryContainer = UnamTealContainerDark,
    onSecondaryContainer = UnamOnTealContainerDark,
    tertiary = UnamTeal,
    onTertiary = UnamBlueDeep,
    background = UnamBackgroundDark,
    onBackground = UnamOnBackgroundDark,
    surface = UnamSurfaceDark,
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF101010),
    surfaceContainer = Color(0xFF181818),
    surfaceContainerHigh = Color(0xFF222222),
    surfaceContainerHighest = Color(0xFF303030),
    onSurface = UnamOnBackgroundDark,
    surfaceVariant = UnamSurfaceVariantDark,
    onSurfaceVariant = UnamOnSurfaceVariantDark,
    outline = UnamOutlineDark,
    outlineVariant = UnamSurfaceVariantDark,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val UnamShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AulaVirtualRTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            (view.context as? Activity)?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) UnamDarkColors else UnamLightColors,
            typography = Typography,
            shapes = UnamShapes,
            content = content
        )
    }
}

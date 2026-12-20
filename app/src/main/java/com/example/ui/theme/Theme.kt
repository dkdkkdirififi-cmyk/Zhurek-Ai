package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val ZhurekDarkScheme = darkColorScheme(
    primary = RubyPrimary,
    onPrimary = Color.White,
    primaryContainer = RubyContainer,
    onPrimaryContainer = RoseSoft,
    secondary = RubyGlow,
    onSecondary = Color.White,
    secondaryContainer = ObsidianHigh,
    onSecondaryContainer = InkLight,
    tertiary = RoseSoft,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = InkLight,
    surface = ObsidianSurface,
    onSurface = InkLight,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianElevated,
    surfaceContainerHigh = ObsidianHigh,
    outline = CrimsonBorder,
    outlineVariant = Color(0xFF281018),
    error = Color(0xFFFF6B81),
    onError = Color(0xFF2B050D)
)

private val ZhurekLightScheme = lightColorScheme(
    primary = CrimsonLightPrimary,
    onPrimary = Color.White,
    primaryContainer = CrimsonLightContainer,
    onPrimaryContainer = Color(0xFF5A0419),
    secondary = RubyPrimary,
    onSecondary = Color.White,
    secondaryContainer = AlabasterHigh,
    onSecondaryContainer = InkDark,
    background = AlabasterBg,
    onBackground = InkDark,
    surface = AlabasterSurface,
    onSurface = InkDark,
    surfaceVariant = AlabasterElevated,
    onSurfaceVariant = InkDarkMuted,
    surfaceContainerLowest = AlabasterSurface,
    surfaceContainerLow = AlabasterBg,
    surfaceContainer = AlabasterElevated,
    surfaceContainerHigh = AlabasterHigh,
    outline = AlabasterBorder,
    outlineVariant = Color(0xFFEAD9DF),
    error = Color(0xFFB3261E),
    onError = Color.White
)

private val ZhurekShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ZhurekTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ZhurekDarkScheme else ZhurekLightScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = ZhurekShapes,
        content = content
    )
}

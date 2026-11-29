package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.preferences.ThemeMode

private val MonochromeLightColorScheme = lightColorScheme(
    primary = PureBlack,
    onPrimary = PureWhite,
    primaryContainer = LightGraySurface,
    onPrimaryContainer = PureBlack,
    secondary = DarkGraySurface,
    onSecondary = PureWhite,
    secondaryContainer = LightGraySurface,
    onSecondaryContainer = PureBlack,
    tertiary = MutedGrayOnLight,
    onTertiary = PureWhite,
    background = PureWhite,
    onBackground = PureBlack,
    surface = PureWhite,
    onSurface = PureBlack,
    surfaceVariant = LightGraySurface,
    onSurfaceVariant = MutedGrayOnLight,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = SubtleLightElevated,
    surfaceContainer = LightGraySurface,
    surfaceContainerHigh = LightGraySurface,
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = PureBlack,
    onError = PureWhite
)

private val MonochromeDarkColorScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = PureBlack,
    primaryContainer = DarkGraySurface,
    onPrimaryContainer = PureWhite,
    secondary = LightGraySurface,
    onSecondary = PureBlack,
    secondaryContainer = DarkGraySurface,
    onSecondaryContainer = PureWhite,
    tertiary = MutedGrayOnDark,
    onTertiary = PureBlack,
    background = PureBlack,
    onBackground = PureWhite,
    surface = PureBlack,
    onSurface = PureWhite,
    surfaceVariant = DarkGraySurface,
    onSurfaceVariant = MutedGrayOnDark,
    surfaceContainerLowest = PureBlack,
    surfaceContainerLow = SubtleDarkElevated,
    surfaceContainer = DarkGraySurface,
    surfaceContainerHigh = DarkGraySurface,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
    error = PureWhite,
    onError = PureBlack
)

val GodLedgerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GodLedgerTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = if (isDark) MonochromeDarkColorScheme else MonochromeLightColorScheme

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GodLedgerTypography,
            shapes = GodLedgerShapes,
            content = content
        )
    }
}

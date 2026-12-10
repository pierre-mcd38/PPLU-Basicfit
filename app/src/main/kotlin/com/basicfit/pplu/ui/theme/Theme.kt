package com.basicfit.pplu.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ObsidianDarkColorScheme = darkColorScheme(
    primary = ObsidianColors.Primary,
    onPrimary = ObsidianColors.TextPrimary,
    primaryContainer = ObsidianColors.PrimaryContainer,
    onPrimaryContainer = ObsidianColors.PrimaryLight,
    secondary = ObsidianColors.Success,
    onSecondary = ObsidianColors.Background,
    secondaryContainer = ObsidianColors.SuccessContainer,
    onSecondaryContainer = ObsidianColors.SuccessLight,
    tertiary = ObsidianColors.Info,
    onTertiary = ObsidianColors.Background,
    tertiaryContainer = ObsidianColors.InfoContainer,
    onTertiaryContainer = ObsidianColors.InfoLight,
    background = ObsidianColors.Background,
    onBackground = ObsidianColors.TextPrimary,
    surface = ObsidianColors.Surface,
    onSurface = ObsidianColors.TextPrimary,
    surfaceVariant = ObsidianColors.SurfaceVariant,
    onSurfaceVariant = ObsidianColors.TextSecondary,
    surfaceContainerLow = ObsidianColors.Surface,
    surfaceContainer = ObsidianColors.Surface,
    surfaceContainerHigh = ObsidianColors.SurfaceVariant,
    surfaceContainerHighest = ObsidianColors.SurfaceHighest,
    outline = ObsidianColors.OutlineSubtle,
    outlineVariant = ObsidianColors.OutlineSubtle,
    error = ObsidianColors.Danger,
    onError = ObsidianColors.TextPrimary,
    errorContainer = ObsidianColors.DangerContainer
)

@Composable
fun PpluTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ObsidianDarkColorScheme,
        typography = PpluTypography,
        content = content
    )
}

package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CineGuionDarkScheme = darkColorScheme(
    primary = StudioCrimson,
    onPrimary = Color.White,
    primaryContainer = StudioCrimsonContainer,
    onPrimaryContainer = OnStudioCrimsonContainer,
    secondary = VoiceCyan,
    onSecondary = Color(0xFF031F1B),
    secondaryContainer = VoiceCyanContainer,
    onSecondaryContainer = OnVoiceCyanContainer,
    tertiary = TimelineGold,
    onTertiary = Color(0xFF2A1900),
    tertiaryContainer = TimelineGoldContainer,
    onTertiaryContainer = OnTimelineGoldContainer,
    background = ObsidianBg,
    onBackground = StudioTextPrimary,
    surface = ObsidianSurface,
    onSurface = StudioTextPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = StudioTextSecondary,
    surfaceContainerLowest = CinemaVoid,
    surfaceContainerLow = ObsidianBg,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorderSubtle,
    error = StudioError,
    onError = Color(0xFF33030B),
    errorContainer = StudioErrorContainer,
    onErrorContainer = Color(0xFFFFDADE)
)

private val CineGuionLightScheme = lightColorScheme(
    primary = StudioCrimsonDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDADE),
    onPrimaryContainer = Color(0xFF40000D),
    secondary = Color(0xFF008B74),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC4F7EC),
    onSecondaryContainer = Color(0xFF00201A),
    tertiary = Color(0xFFB56E00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE5BE),
    onTertiaryContainer = Color(0xFF2A1800),
    background = StudioLightBg,
    onBackground = StudioLightText,
    surface = StudioLightSurface,
    onSurface = StudioLightText,
    surfaceVariant = StudioLightSurfaceHigh,
    onSurfaceVariant = StudioLightTextMuted,
    outline = StudioLightBorder,
    error = Color(0xFFBA1A2D),
    onError = Color.White
)

private val CineGuionShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CineGuionTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CineGuionDarkScheme else CineGuionLightScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = CineGuionTypography,
        shapes = CineGuionShapes,
        content = content
    )
}

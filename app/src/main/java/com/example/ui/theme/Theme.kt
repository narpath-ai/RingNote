package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val RingNoteLightColorScheme = lightColorScheme(
    primary = SignalAmber,
    onPrimary = Color.White,
    primaryContainer = SignalAmberSoft,
    onPrimaryContainer = SignalAmberDeep,
    secondary = InkCharcoal,
    onSecondary = IvorySurface,
    secondaryContainer = IvorySurfaceHigh,
    onSecondaryContainer = InkCharcoal,
    tertiary = EmeraldArmed,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainerLight,
    onTertiaryContainer = EmeraldArmed,
    background = IvoryCanvas,
    onBackground = InkCharcoal,
    surface = IvorySurface,
    onSurface = InkCharcoal,
    surfaceVariant = IvorySurfaceLow,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = IvorySurface,
    surfaceContainer = IvorySurfaceLow,
    surfaceContainerHigh = IvorySurfaceHigh,
    surfaceContainerHighest = IvoryOutlineSubtle,
    outline = IvoryOutline,
    outlineVariant = IvoryOutlineSubtle,
    error = AlertCrimson,
    onError = Color.White,
    errorContainer = AlertContainerLight,
    onErrorContainer = AlertCrimson,
)

private val RingNoteDarkColorScheme = darkColorScheme(
    primary = SignalAmberBright,
    onPrimary = ObsidianCanvas,
    primaryContainer = SignalAmberContainerDark,
    onPrimaryContainer = SignalAmberSoft,
    secondary = CrispIvoryText,
    onSecondary = ObsidianCanvas,
    secondaryContainer = ObsidianSurfaceHigh,
    onSecondaryContainer = CrispIvoryText,
    tertiary = EmeraldArmedDark,
    onTertiary = ObsidianCanvas,
    tertiaryContainer = EmeraldContainerDark,
    onTertiaryContainer = EmeraldArmedDark,
    background = ObsidianCanvas,
    onBackground = CrispIvoryText,
    surface = ObsidianSurface,
    onSurface = CrispIvoryText,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = SlateMutedText,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianOutline,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = AlertCrimsonDark,
    onError = ObsidianCanvas,
    errorContainer = AlertContainerDark,
    onErrorContainer = AlertCrimsonDark,
)

val RingNoteShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun RingNoteTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) RingNoteDarkColorScheme else RingNoteLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = RingNoteTypography,
        shapes = RingNoteShapes,
        content = content,
    )
}

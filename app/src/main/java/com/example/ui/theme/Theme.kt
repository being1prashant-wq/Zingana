package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AmoledDarkColorScheme = darkColorScheme(
    primary = PlatinumPrimary,
    onPrimary = OnPlatinumPrimary,
    primaryContainer = PlatinumContainer,
    onPrimaryContainer = OnPlatinumContainer,
    secondary = SlateBlueAccent,
    onSecondary = OnSlateBlueAccent,
    secondaryContainer = SlateBlueContainer,
    onSecondaryContainer = OnSlateBlueContainer,
    tertiary = MutedSilverTertiary,
    background = AmoledBlack,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianVariant,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = ObsidianContainerLow,
    surfaceContainer = ObsidianContainer,
    surfaceContainerHigh = ObsidianContainerHigh,
    outline = HairlineOutline,
    outlineVariant = HairlineSubtle,
    error = ErrorRed,
    onError = OnErrorRed,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer,
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun InvisiblePhotoWidgetTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = AmoledDarkColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}

package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AppleFitnessDarkScheme = darkColorScheme(
    primary = KinetixTokens.Colors.Accent,
    onPrimary = KinetixTokens.Colors.TextPrimary,
    primaryContainer = KinetixTokens.Colors.AccentSoft,
    onPrimaryContainer = KinetixTokens.Colors.Accent,
    secondary = KinetixTokens.Colors.AccentPressed,
    onSecondary = KinetixTokens.Colors.TextPrimary,
    secondaryContainer = KinetixTokens.Colors.Surface2,
    onSecondaryContainer = KinetixTokens.Colors.TextPrimary,
    tertiary = KinetixTokens.Colors.Accent,
    onTertiary = KinetixTokens.Colors.TextPrimary,
    tertiaryContainer = KinetixTokens.Colors.AccentSoft,
    onTertiaryContainer = KinetixTokens.Colors.Accent,
    background = KinetixTokens.Colors.Background,
    onBackground = KinetixTokens.Colors.TextPrimary,
    surface = KinetixTokens.Colors.Surface,
    onSurface = KinetixTokens.Colors.TextPrimary,
    surfaceVariant = KinetixTokens.Colors.Surface2,
    onSurfaceVariant = KinetixTokens.Colors.TextSecondary,
    surfaceContainerLow = KinetixTokens.Colors.Surface,
    surfaceContainer = KinetixTokens.Colors.Surface,
    surfaceContainerHigh = KinetixTokens.Colors.Surface2,
    surfaceContainerHighest = KinetixTokens.Colors.Surface3,
    outline = KinetixTokens.Colors.Separator,
    outlineVariant = KinetixTokens.Colors.Separator,
    error = KinetixTokens.Colors.Destructive,
    onError = KinetixTokens.Colors.TextPrimary,
    errorContainer = KinetixTokens.Colors.DestructiveSoft,
    onErrorContainer = KinetixTokens.Colors.Destructive
)

private val AppleFitnessShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KinetixTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AppleFitnessDarkScheme,
        typography = KinetixTypography,
        shapes = AppleFitnessShapes,
        content = content
    )
}

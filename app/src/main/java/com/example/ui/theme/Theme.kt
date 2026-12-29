package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ObbyPilotDarkColorScheme = darkColorScheme(
    primary = SafeYellow,
    onPrimary = CarbonVoid,
    primaryContainer = SafeYellowContainer,
    onPrimaryContainer = SafeYellow,
    secondary = TelemetryCyan,
    onSecondary = CarbonVoid,
    secondaryContainer = TelemetryCyanContainer,
    onSecondaryContainer = TelemetryCyan,
    tertiary = PathEmerald,
    onTertiary = CarbonVoid,
    tertiaryContainer = PathEmeraldContainer,
    onTertiaryContainer = PathEmerald,
    error = HazardRed,
    onError = InkPrimary,
    errorContainer = HazardRedContainer,
    onErrorContainer = HazardRed,
    background = CarbonBase,
    onBackground = InkPrimary,
    surface = CarbonSurface,
    onSurface = InkPrimary,
    surfaceVariant = CarbonElevated,
    onSurfaceVariant = InkSecondary,
    outline = CarbonOutline,
    outlineVariant = CarbonOutlineSubtle
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ObbyPilotTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ObbyPilotDarkColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}

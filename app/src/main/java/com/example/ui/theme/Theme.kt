package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val RotaBrasilColorScheme = darkColorScheme(
    primary = HighwayAmber,
    onPrimary = RoadAsphalt,
    primaryContainer = HighwayAmberContainer,
    onPrimaryContainer = TextPrimary,
    secondary = HighwayEmerald,
    onSecondary = RoadAsphalt,
    secondaryContainer = HighwayEmeraldContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = TelemetrySky,
    onTertiary = RoadAsphalt,
    tertiaryContainer = TelemetrySkyContainer,
    onTertiaryContainer = TextPrimary,
    background = RoadAsphalt,
    onBackground = TextPrimary,
    surface = CabDashboard,
    onSurface = TextPrimary,
    surfaceVariant = SteelPanel,
    onSurfaceVariant = TextSecondary,
    outline = ChromeTrim,
    outlineVariant = DividerSlate,
    error = AlertRed,
    onError = TextPrimary,
    errorContainer = AlertRedContainer,
    onErrorContainer = TextPrimary,
)

@Composable
fun RotaBrasilTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RotaBrasilColorScheme,
        typography = Typography,
        content = content,
    )
}

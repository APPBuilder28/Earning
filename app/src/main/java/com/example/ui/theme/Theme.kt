package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorMixHigh = androidx.compose.ui.graphics.Color(0xFF283446)

private val CabLedgerDarkColorScheme = darkColorScheme(
    primary = EmeraldProfit,
    onPrimary = ObsidianBg,
    primaryContainer = EmeraldProfitDark,
    onPrimaryContainer = EmeraldProfit,
    secondary = AmberEarnings,
    onSecondary = ObsidianBg,
    secondaryContainer = AmberEarningsDark,
    onSecondaryContainer = AmberEarnings,
    tertiary = FuelCyan,
    onTertiary = ObsidianBg,
    tertiaryContainer = FuelCyanDark,
    onTertiaryContainer = FuelCyan,
    error = ExpenseCoral,
    onError = ObsidianBg,
    errorContainer = ExpenseCoralDark,
    onErrorContainer = ExpenseCoral,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = CockpitSurface,
    onSurface = TextPrimary,
    surfaceVariant = CockpitElevated,
    onSurfaceVariant = TextSecondary,
    outline = CockpitBorder,
    outlineVariant = CockpitHigh,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = CockpitSurface,
    surfaceContainer = CockpitElevated,
    surfaceContainerHigh = CockpitHigh,
    surfaceContainerHighest = ColorMixHigh
)

val CabLedgerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CabLedgerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CabLedgerDarkColorScheme,
        typography = CabLedgerTypography,
        shapes = CabLedgerShapes,
        content = content
    )
}

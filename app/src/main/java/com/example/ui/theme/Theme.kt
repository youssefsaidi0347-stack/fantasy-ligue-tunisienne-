package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FantasyColorScheme = darkColorScheme(
    primary = RoyalBlue,
    onPrimary = TextWhite,
    primaryContainer = RoyalBlueBright,
    onPrimaryContainer = TextWhite,
    secondary = GoldAccent,
    onSecondary = NavyDeep,
    secondaryContainer = ColorTokens.GoldContainer,
    onSecondaryContainer = GoldSoft,
    tertiary = SuccessGreen,
    onTertiary = NavyDeep,
    background = NavyBackground,
    onBackground = TextWhite,
    surface = NavySurface,
    onSurface = TextWhite,
    surfaceVariant = NavySurfaceElevated,
    onSurfaceVariant = TextMuted,
    surfaceContainerLowest = NavyDeep,
    surfaceContainerLow = NavyBackground,
    surfaceContainer = NavySurface,
    surfaceContainerHigh = NavySurfaceElevated,
    surfaceContainerHighest = RoyalBlue,
    outline = BorderSubtle,
    outlineVariant = RoyalBlue,
    error = ErrorRed,
    onError = TextWhite,
)

private object ColorTokens {
    val GoldContainer = androidx.compose.ui.graphics.Color(0xFF3E351F)
}

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun FantasyLigueTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = FantasyColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}

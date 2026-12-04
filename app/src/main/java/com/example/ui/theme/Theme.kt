package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ShowdownColorScheme = darkColorScheme(
    primary = PlayerCyan,
    onPrimary = ArenaObsidian,
    primaryContainer = PlayerCyanDim,
    onPrimaryContainer = InkPrimary,
    secondary = ChampionshipGold,
    onSecondary = ArenaObsidian,
    secondaryContainer = TelemetryCard,
    onSecondaryContainer = ChampionshipGold,
    tertiary = OpponentCrimson,
    onTertiary = InkPrimary,
    tertiaryContainer = OpponentCrimsonDim,
    onTertiaryContainer = InkPrimary,
    background = ArenaObsidian,
    onBackground = InkPrimary,
    surface = WarRoomSlate,
    onSurface = InkPrimary,
    surfaceVariant = TelemetryCard,
    onSurfaceVariant = InkSecondary,
    outline = TelemetryBorder,
    error = DangerRed,
    onError = InkPrimary,
)

private val ShowdownShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

@Composable
fun WrestleManiaShowdownTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ShowdownColorScheme,
        typography = ShowdownTypography,
        shapes = ShowdownShapes,
        content = content,
    )
}

package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SurvivalDarkColorScheme = darkColorScheme(
    primary = EmeraldBio,
    onPrimary = ObsidianNight,
    primaryContainer = EmeraldBioContainer,
    onPrimaryContainer = EmeraldBioBright,
    secondary = HazardAmber,
    onSecondary = ObsidianNight,
    secondaryContainer = HazardAmberContainer,
    onSecondaryContainer = HazardAmberBright,
    tertiary = SignalCyan,
    onTertiary = ObsidianNight,
    tertiaryContainer = SignalCyanContainer,
    onTertiaryContainer = SignalCyan,
    background = ObsidianNight,
    onBackground = TextPrimary,
    surface = BunkerSurface,
    onSurface = TextPrimary,
    surfaceVariant = BunkerCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianNight,
    surfaceContainerLow = BunkerSurface,
    surfaceContainer = BunkerCard,
    surfaceContainerHigh = BunkerCardHigh,
    surfaceContainerHighest = BunkerCardHigh,
    outline = BunkerOutline,
    outlineVariant = BunkerOutline.copy(alpha = 0.6f),
    error = AlertCrimson,
    onError = TextPrimary,
    errorContainer = AlertCrimsonContainer,
    onErrorContainer = AlertCrimson,
    inverseSurface = BunkerCardHigh,
    inverseOnSurface = TextPrimary,
    inversePrimary = EmeraldBio,
    surfaceTint = EmeraldBio,
    scrim = ObsidianNight.copy(alpha = 0.78f)
)

val SurvivalShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun ZombieSurvivalTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SurvivalDarkColorScheme,
        typography = Typography,
        shapes = SurvivalShapes,
        content = content
    )
}

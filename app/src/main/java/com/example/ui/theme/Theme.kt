package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SagenDarkColorScheme = darkColorScheme(
    primary = NeonPurple,
    onPrimary = ObsidianBlack,
    primaryContainer = NeonPurpleContainer,
    onPrimaryContainer = OnNeonPurpleContainer,
    secondary = ElectricBlue,
    onSecondary = ObsidianBlack,
    secondaryContainer = ElectricBlueContainer,
    onSecondaryContainer = OnElectricBlueContainer,
    tertiary = CyberMagenta,
    onTertiary = PureWhite,
    tertiaryContainer = CyberMagentaContainer,
    onTertiaryContainer = PureWhite,
    background = ObsidianBlack,
    onBackground = PureWhite,
    surface = DeepNavy,
    onSurface = PureWhite,
    surfaceVariant = MidnightNavy,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = DeepNavy,
    surfaceContainer = MidnightNavy,
    surfaceContainerHigh = ElevatedNavy,
    surfaceContainerHighest = CardSurfaceHigh,
    outline = SubtleOutline,
    outlineVariant = SubtleOutlineVariant,
    error = StatusCoral,
    onError = ObsidianBlack,
    errorContainer = StatusCoralContainer,
    onErrorContainer = StatusCoral
)

private val SagenShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SagenAIVideoTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SagenDarkColorScheme,
        typography = SagenTypography,
        shapes = SagenShapes,
        content = content
    )
}

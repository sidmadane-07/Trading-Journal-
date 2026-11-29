package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorElevatedHighest = androidx.compose.ui.graphics.Color(0xFF1A2946)

private val GoldEdgeDarkColorScheme = darkColorScheme(
    primary = MetallicGold,
    onPrimary = OnGold,
    primaryContainer = GoldContainer,
    onPrimaryContainer = BrightGold,
    secondary = LightGrey,
    onSecondary = ObsidianBlack,
    secondaryContainer = ElevatedNavy,
    onSecondaryContainer = CrispWhite,
    tertiary = ProfitGreen,
    onTertiary = ObsidianBlack,
    tertiaryContainer = ProfitGreenSurface,
    onTertiaryContainer = ProfitGreen,
    error = LossRed,
    onError = CrispWhite,
    errorContainer = LossRedSurface,
    onErrorContainer = LossRed,
    background = ObsidianBlack,
    onBackground = CrispWhite,
    surface = DeepNavy,
    onSurface = CrispWhite,
    surfaceVariant = MidnightNavy,
    onSurfaceVariant = LightGrey,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = DeepNavy,
    surfaceContainer = MidnightNavy,
    surfaceContainerHigh = ElevatedNavy,
    surfaceContainerHighest = ColorElevatedHighest,
    outline = GlassBorder,
    outlineVariant = DividerNavy
)

val GoldEdgeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GoldEdgeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GoldEdgeDarkColorScheme,
        typography = Typography,
        shapes = GoldEdgeShapes,
        content = content
    )
}

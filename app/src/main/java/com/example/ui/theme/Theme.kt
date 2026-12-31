package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ChessDarkColorScheme = darkColorScheme(
    primary = ChessGreen,
    onPrimary = OnChessGreen,
    primaryContainer = ChessGreenContainer,
    onPrimaryContainer = CreamText,
    secondary = BrilliantTeal,
    onSecondary = OnChessGreen,
    secondaryContainer = ElevatedCard,
    onSecondaryContainer = WarmWhite,
    tertiary = InaccuracyAmber,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = WarmWhite,
    surface = CharcoalSurface,
    onSurface = WarmWhite,
    surfaceVariant = ElevatedCard,
    onSurfaceVariant = MutedSand,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = ElevatedCard,
    surfaceContainerHigh = SurfaceHighest,
    surfaceContainerHighest = HairlineBorder,
    outline = HairlineBorder,
    outlineVariant = ElevatedCard,
    error = BlunderRed,
    onError = WarmWhite
)

private val ChessShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun ChessLabTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ChessDarkColorScheme,
        typography = ChessTypography,
        shapes = ChessShapes,
        content = content
    )
}

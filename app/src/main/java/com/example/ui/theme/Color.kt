package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Obsidian & Chess Green palette (inspired by classic tournament UI)
val ObsidianBg = Color(0xFF1F1E1C)
val CharcoalSurface = Color(0xFF262421)
val ElevatedCard = Color(0xFF312E2B)
val SurfaceHighest = Color(0xFF3C3834)
val HairlineBorder = Color(0xFF45413C)

val ChessGreen = Color(0xFF81B64C)
val ChessGreenDark = Color(0xFF5D8A33)
val ChessGreenContainer = Color(0xFF2E3D22)
val OnChessGreen = Color(0xFF101908)

val CreamText = Color(0xFFEEEED2)
val WarmWhite = Color(0xFFF5F3EC)
val MutedSand = Color(0xFFB5B0A4)
val SubtleAsh = Color(0xFF878277)

// Move Classification & Evaluation Meter Colors
val EvalWhite = Color(0xFFF5F3EC)
val EvalBlack = Color(0xFF3C3A36)
val BrilliantTeal = Color(0xFF26C2A3)
val GreatBlue = Color(0xFF5C8BB0)
val BestGreen = Color(0xFF81B64C)
val GoodSage = Color(0xFF96BC4B)
val InaccuracyAmber = Color(0xFFF7C631)
val MistakeOrange = Color(0xFFE68A2E)
val BlunderRed = Color(0xFFFA412D)
val BookTan = Color(0xFFA88865)

// Board themes
enum class BoardTheme(
    val displayName: String,
    val lightSquare: Color,
    val darkSquare: Color,
    val highlightLight: Color,
    val highlightDark: Color,
    val selectedColor: Color,
    val checkGlow: Color,
    val arrowColor: Color
) {
    CLASSIC_GREEN(
        displayName = "Classic Green",
        lightSquare = Color(0xFFEEEED2),
        darkSquare = Color(0xFF769656),
        highlightLight = Color(0xFFF6F669),
        highlightDark = Color(0xFFBACA44),
        selectedColor = Color(0xB3F6F669),
        checkGlow = Color(0xCCFA412D),
        arrowColor = Color(0xCCFFA400)
    ),
    WALNUT_WOOD(
        displayName = "Walnut Wood",
        lightSquare = Color(0xFFF0D9B5),
        darkSquare = Color(0xFFB58863),
        highlightLight = Color(0xFFCDD26A),
        highlightDark = Color(0xFFAAA23A),
        selectedColor = Color(0xB3F6F669),
        checkGlow = Color(0xCCE53935),
        arrowColor = Color(0xCC26C2A3)
    ),
    SLATE_ICE(
        displayName = "Slate Blue",
        lightSquare = Color(0xFFDEE3E6),
        darkSquare = Color(0xFF6B869C),
        highlightLight = Color(0xFFB8DCEB),
        highlightDark = Color(0xFF7DB7D4),
        selectedColor = Color(0xB381B64C),
        checkGlow = Color(0xCCFA412D),
        arrowColor = Color(0xCCFFA400)
    ),
    OBSIDIAN(
        displayName = "Obsidian Gray",
        lightSquare = Color(0xFFC2C1BD),
        darkSquare = Color(0xFF5A5854),
        highlightLight = Color(0xFFDDE29C),
        highlightDark = Color(0xFF8EA85A),
        selectedColor = Color(0xB381B64C),
        checkGlow = Color(0xCCFA412D),
        arrowColor = Color(0xCC26C2A3)
    )
}

package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.AiPreset
import com.example.chess.GameMode
import com.example.chess.PlaySideChoice
import com.example.chess.TimeControl
import com.example.data.ChessSettings
import com.example.ui.theme.BoardTheme
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ChessGreen
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MutedSand
import com.example.ui.theme.OnChessGreen
import com.example.ui.theme.SubtleAsh
import com.example.ui.theme.WarmWhite

@Composable
fun SettingsScreen(
    settings: ChessSettings,
    stockfishBinaryDetected: Boolean,
    activeEngineName: String,
    onUpdateSettings: ((ChessSettings) -> ChessSettings) -> Unit,
    onStartNewGame: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    color = WarmWhite
                )
                Text(
                    text = "100% offline engine, board themes, and gameplay",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSand
                )
            }

            // Engine Status Card (Built-in Kotlin Engine + Optional Native Stockfish Bridge)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ElevatedCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessGreen.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ChessGreen.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = ChessGreen,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Active: $activeEngineName",
                                style = MaterialTheme.typography.titleMedium,
                                color = WarmWhite
                            )
                            Text(
                                text = if (stockfishBinaryDetected) {
                                    "Native libstockfish.so detected & ready"
                                } else {
                                    "Built-in pure Kotlin engine active (zero native deps)"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = ChessGreen,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Optional Stockfish UCI bridge: drop an ARM64 binary at app/src/main/jniLibs/arm64-v8a/libstockfish.so to switch engines automatically (GPLv3 applies if redistributed).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SubtleAsh,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    SettingSwitchRow(
                        title = "Prefer Stockfish UCI when present",
                        checked = settings.preferStockfishIfAvailable,
                        testTag = "toggle_prefer_stockfish",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(preferStockfishIfAvailable = v) } }
                    )
                }
            }

            // Game Setup Section
            SectionCard(title = "Game Setup") {
                Text("Mode", style = MaterialTheme.typography.labelLarge, color = MutedSand)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GameMode.entries.forEach { mode ->
                        ChoicePill(
                            label = mode.label,
                            selected = settings.gameMode == mode,
                            onClick = { onUpdateSettings { it.copy(gameMode = mode) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Play As", style = MaterialTheme.typography.labelLarge, color = MutedSand)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlaySideChoice.entries.forEach { choice ->
                        ChoicePill(
                            label = choice.label,
                            selected = settings.playSide == choice,
                            onClick = { onUpdateSettings { it.copy(playSide = choice) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                val activePreset = AiPreset.byLevel(settings.aiLevel)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Engine Strength", style = MaterialTheme.typography.labelLarge, color = MutedSand)
                    Text(
                        text = "${activePreset.label} (${activePreset.ratingLabel})",
                        style = MaterialTheme.typography.labelMedium,
                        color = ChessGreen
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AiPreset.PRESETS.forEach { p ->
                        ChoicePill(
                            label = "L${p.level}",
                            selected = settings.aiLevel == p.level,
                            onClick = { onUpdateSettings { it.copy(aiLevel = p.level) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Time Control", style = MaterialTheme.typography.labelLarge, color = MutedSand)
                Spacer(Modifier.height(6.dp))
                val rows = TimeControl.OPTIONS.chunked(3)
                rows.forEachIndexed { idx, rowItems ->
                    if (idx > 0) Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowItems.forEach { tc ->
                            ChoicePill(
                                label = tc.label,
                                selected = settings.timeControlId == tc.id,
                                onClick = { onUpdateSettings { it.copy(timeControlId = tc.id) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onStartNewGame,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_apply_new_game_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChessGreen,
                        contentColor = OnChessGreen
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Apply & Start New Game", fontWeight = FontWeight.Bold)
                }
            }

            // Board Theme Picker
            SectionCard(title = "Board Theme") {
                val themeRows = BoardTheme.entries.chunked(2)
                themeRows.forEachIndexed { rIdx, pair ->
                    if (rIdx > 0) Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { theme ->
                            val selected = settings.boardTheme == theme
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CharcoalSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) ChessGreen else HairlineBorder,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { onUpdateSettings { it.copy(boardTheme = theme) } }
                                    .padding(10.dp)
                                    .testTag("theme_${theme.name.lowercase()}")
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    // 2x2 mini preview swatch
                                    Column(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                    ) {
                                        Row(Modifier.weight(1f)) {
                                            Box(Modifier.weight(1f).fillMaxSize().background(theme.lightSquare))
                                            Box(Modifier.weight(1f).fillMaxSize().background(theme.darkSquare))
                                        }
                                        Row(Modifier.weight(1f)) {
                                            Box(Modifier.weight(1f).fillMaxSize().background(theme.darkSquare))
                                            Box(Modifier.weight(1f).fillMaxSize().background(theme.lightSquare))
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = theme.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = WarmWhite,
                                        fontSize = 12.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = ChessGreen,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Analysis & Display Toggles
            SectionCard(title = "Display & Analysis") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Live Analysis Time", style = MaterialTheme.typography.bodyLarge, color = WarmWhite)
                    Text(
                        text = "${settings.analysisTimeMs} ms",
                        fontFamily = JetBrainsMono,
                        color = ChessGreen,
                        fontSize = 13.sp
                    )
                }
                Slider(
                    value = settings.analysisTimeMs.toFloat(),
                    onValueChange = { v ->
                        onUpdateSettings { it.copy(analysisTimeMs = (v.toInt() / 50) * 50) }
                    },
                    valueRange = 250f..2000f,
                    colors = SliderDefaults.colors(
                        thumbColor = ChessGreen,
                        activeTrackColor = ChessGreen
                    )
                )
                HorizontalDivider(color = HairlineBorder)
                SettingSwitchRow(
                    title = "Show Evaluation Meter",
                    checked = settings.showEvalMeter,
                    testTag = "toggle_eval_meter",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showEvalMeter = v) } }
                )
                SettingSwitchRow(
                    title = "Show Best-Move Arrow",
                    checked = settings.showBestMoveArrow,
                    testTag = "toggle_best_arrow",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showBestMoveArrow = v) } }
                )
                SettingSwitchRow(
                    title = "Show Coordinates (a–h, 1–8)",
                    checked = settings.showCoordinates,
                    testTag = "toggle_coords",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showCoordinates = v) } }
                )
                SettingSwitchRow(
                    title = "Legal Move Dots",
                    checked = settings.showLegalHints,
                    testTag = "toggle_legal_hints",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showLegalHints = v) } }
                )
                SettingSwitchRow(
                    title = "Sound Effects",
                    checked = settings.soundEnabled,
                    testTag = "toggle_sound",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(soundEnabled = v) } }
                )
                SettingSwitchRow(
                    title = "Haptic Feedback",
                    checked = settings.hapticsEnabled,
                    testTag = "toggle_haptics",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(hapticsEnabled = v) } }
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ElevatedCard,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = WarmWhite,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            content()
        }
    }
}

@Composable
private fun ChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) ChessGreen.copy(alpha = 0.2f) else CharcoalSurface,
        modifier = modifier
            .height(48.dp)
            .border(
                width = 1.dp,
                color = if (selected) ChessGreen else HairlineBorder,
                shape = RoundedCornerShape(10.dp)
            )
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) ChessGreen else MutedSand,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = WarmWhite,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = ChessGreen,
                uncheckedThumbColor = MutedSand,
                uncheckedTrackColor = CharcoalSurface
            )
        )
    }
}

package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.AiPreset
import com.example.chess.GameMode
import com.example.chess.PieceType
import com.example.chess.Side
import com.example.data.ChessSettings
import com.example.ui.components.BoardArrow
import com.example.ui.components.ChessBoardView
import com.example.ui.components.EvalMeterBar
import com.example.ui.components.GameOverDialog
import com.example.ui.components.MiniPieceBadge
import com.example.ui.components.PromotionPickerDialog
import com.example.ui.theme.BlunderRed
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ChessGreen
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MutedSand
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SubtleAsh
import com.example.ui.theme.WarmWhite
import com.example.viewmodel.PlayUiState

@Composable
fun PlayScreen(
    state: PlayUiState,
    settings: ChessSettings,
    onSquareClick: (Int) -> Unit,
    onConfirmPromotion: (PieceType) -> Unit,
    onCancelPromotion: () -> Unit,
    onUndo: () -> Unit,
    onHint: () -> Unit,
    onFlip: () -> Unit,
    onResign: () -> Unit,
    onNewGame: () -> Unit,
    onAnalyzeGame: () -> Unit,
    onDismissGameOver: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val moveListState = rememberLazyListState()

    LaunchedEffect(state.sanMoves.size) {
        if (state.sanMoves.isNotEmpty()) {
            moveListState.animateScrollToItem(state.sanMoves.lastIndex)
        }
    }

    val topSide = if (state.boardFlipped) Side.WHITE else Side.BLACK
    val bottomSide = topSide.opposite()
    val preset = AiPreset.byLevel(settings.aiLevel)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
        ) {
            // Header bar: Brand + Opening + Engine status pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.openingName ?: state.statusText,
                        style = MaterialTheme.typography.titleMedium,
                        color = WarmWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.openingName != null) state.statusText else "100% Offline • ${settings.gameMode.label}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (state.isEngineThinking) ChessGreen else MutedSand,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = ElevatedCard,
                    modifier = Modifier.border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (state.isEngineThinking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.8.dp,
                                color = ChessGreen
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = ChessGreen,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = if (state.stockfishBinaryDetected) "SF UCI" else "Kotlin",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmWhite
                        )
                    }
                }
            }

            // Top player strip
            PlayerBar(
                name = playerNameFor(topSide, settings, state, preset),
                subtitle = if (settings.gameMode == GameMode.VS_ENGINE && topSide != state.playerSide)
                    "${preset.label} • ${preset.ratingLabel}" else sideLabel(topSide),
                isEngine = settings.gameMode == GameMode.VS_ENGINE && topSide != state.playerSide,
                side = topSide,
                isActive = state.sideToMove == topSide && !state.gameResult.isOver,
                capturedPieces = if (topSide == Side.WHITE) state.material.whiteCaptured else state.material.blackCaptured,
                materialAdvantage = if (topSide == Side.WHITE) state.material.advantageWhite else -state.material.advantageWhite,
                timeSec = if (topSide == Side.WHITE) state.whiteTimeSec else state.blackTimeSec,
                showClock = state.clockEnabled
            )

            Spacer(Modifier.height(8.dp))

            // Chessboard + Eval Meter Bar (exact matching height across all screen sizes)
            androidx.compose.foundation.layout.BoxWithConstraints(
                modifier = Modifier.fillMaxWidth()
            ) {
                val gap = 6.dp
                val barWidth = if (settings.showEvalMeter) 24.dp else 0.dp
                val boardSide = if (settings.showEvalMeter) (maxWidth - barWidth - gap) else maxWidth

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    if (settings.showEvalMeter) {
                        EvalMeterBar(
                            evaluation = state.evaluation,
                            flipped = state.boardFlipped,
                            modifier = Modifier
                                .width(barWidth)
                                .height(boardSide)
                        )
                    }

                    val arrows = buildList {
                        if (state.hintFrom != null && state.hintTo != null) {
                            add(BoardArrow(state.hintFrom, state.hintTo, settings.boardTheme.arrowColor))
                        }
                    }

                    ChessBoardView(
                        squares = state.squares,
                        theme = settings.boardTheme,
                        flipped = state.boardFlipped,
                        selectedSquare = state.selectedSquare,
                        lastMoveFrom = state.lastMoveFrom,
                        lastMoveTo = state.lastMoveTo,
                        legalTargets = state.legalTargets,
                        checkKingSquare = state.checkKingSquare,
                        showCoordinates = settings.showCoordinates,
                        showLegalHints = settings.showLegalHints,
                        arrows = arrows,
                        onSquareClick = { sq ->
                            if (settings.hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onSquareClick(sq)
                        },
                        modifier = Modifier.size(boardSide)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Bottom player strip
            PlayerBar(
                name = playerNameFor(bottomSide, settings, state, preset),
                subtitle = if (settings.gameMode == GameMode.VS_ENGINE && bottomSide != state.playerSide)
                    "${preset.label} • ${preset.ratingLabel}" else sideLabel(bottomSide),
                isEngine = settings.gameMode == GameMode.VS_ENGINE && bottomSide != state.playerSide,
                side = bottomSide,
                isActive = state.sideToMove == bottomSide && !state.gameResult.isOver,
                capturedPieces = if (bottomSide == Side.WHITE) state.material.whiteCaptured else state.material.blackCaptured,
                materialAdvantage = if (bottomSide == Side.WHITE) state.material.advantageWhite else -state.material.advantageWhite,
                timeSec = if (bottomSide == Side.WHITE) state.whiteTimeSec else state.blackTimeSec,
                showClock = state.clockEnabled
            )

            Spacer(Modifier.height(10.dp))

            // Live scrollable move tape
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CharcoalSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
            ) {
                if (state.sanMoves.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = "Tap a piece to make the opening move",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SubtleAsh,
                            fontSize = 12.sp
                        )
                    }
                } else {
                    LazyRow(
                        state = moveListState,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(state.sanMoves) { idx, san ->
                            val isLast = idx == state.sanMoves.lastIndex
                            val isWhite = idx % 2 == 0
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isWhite) {
                                    Text(
                                        text = "${idx / 2 + 1}.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SubtleAsh,
                                        modifier = Modifier.padding(end = 3.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isLast) ChessGreen.copy(alpha = 0.24f) else Color.Transparent)
                                        .padding(horizontal = 5.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = san,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isLast) ChessGreen else WarmWhite,
                                        fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Quick Action Controls Bar (every control >= 48.dp touch target)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CharcoalSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    PlayActionButton(
                        icon = Icons.AutoMirrored.Rounded.Undo,
                        label = "Undo",
                        enabled = state.sanMoves.isNotEmpty() && !state.isEngineThinking,
                        testTag = "play_undo_btn",
                        onClick = onUndo
                    )
                    PlayActionButton(
                        icon = Icons.Rounded.Lightbulb,
                        label = "Hint",
                        enabled = !state.gameResult.isOver && !state.isEngineThinking,
                        testTag = "play_hint_btn",
                        onClick = onHint
                    )
                    PlayActionButton(
                        icon = Icons.Rounded.FlipCameraAndroid,
                        label = "Flip",
                        enabled = true,
                        testTag = "play_flip_btn",
                        onClick = onFlip
                    )
                    PlayActionButton(
                        icon = Icons.Rounded.Analytics,
                        label = "Review",
                        enabled = state.sanMoves.isNotEmpty(),
                        testTag = "play_review_btn",
                        onClick = onAnalyzeGame
                    )
                    if (!state.gameResult.isOver && state.sanMoves.isNotEmpty()) {
                        PlayActionButton(
                            icon = Icons.Rounded.Flag,
                            label = "Resign",
                            enabled = true,
                            tint = BlunderRed,
                            testTag = "play_resign_btn",
                            onClick = onResign
                        )
                    } else {
                        PlayActionButton(
                            icon = Icons.Rounded.Add,
                            label = "New",
                            enabled = true,
                            tint = ChessGreen,
                            testTag = "play_new_btn",
                            onClick = onNewGame
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }

    state.pendingPromotion?.let { pending ->
        PromotionPickerDialog(
            side = pending.side,
            onPick = onConfirmPromotion,
            onDismiss = onCancelPromotion
        )
    }

    if (state.showGameOverDialog && state.gameResult.isOver) {
        GameOverDialog(
            result = state.gameResult,
            moveCount = (state.sanMoves.size + 1) / 2,
            openingName = state.openingName,
            onAnalyzeGame = onAnalyzeGame,
            onNewGame = onNewGame,
            onDismiss = onDismissGameOver
        )
    }
}

@Composable
private fun PlayerBar(
    name: String,
    subtitle: String,
    isEngine: Boolean,
    side: Side,
    isActive: Boolean,
    capturedPieces: List<PieceType>,
    materialAdvantage: Int,
    timeSec: Int,
    showClock: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isActive) ElevatedCard else CharcoalSurface)
            .border(
                width = 1.dp,
                color = if (isActive) ChessGreen.copy(alpha = 0.65f) else HairlineBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (side == Side.WHITE) Color(0xFFEEEED2) else Color(0xFF3A3733))
                .border(1.dp, HairlineBorder, RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isEngine) Icons.Rounded.Computer else Icons.Rounded.Person,
                contentDescription = null,
                tint = if (side == Side.WHITE) ObsidianBg else WarmWhite,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 14.sp,
                    color = WarmWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isActive) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(ChessGreen)
                    )
                }
            }
            if (capturedPieces.isEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 11.sp,
                    color = SubtleAsh
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    capturedPieces.take(10).forEach { pt ->
                        MiniPieceBadge(
                            type = pt,
                            side = side.opposite(),
                            size = 14.dp
                        )
                    }
                    if (materialAdvantage > 0) {
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "+$materialAdvantage",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSand,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (showClock) {
            val mins = timeSec / 60
            val secs = timeSec % 60
            val lowTime = timeSec <= 20
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        when {
                            lowTime && isActive -> BlunderRed.copy(alpha = 0.9f)
                            isActive -> Color(0xFFEEEED2)
                            else -> Color(0xFF1F1E1C)
                        }
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = String.format(java.util.Locale.US, "%d:%02d", mins, secs),
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = when {
                        lowTime && isActive -> Color.White
                        isActive -> ObsidianBg
                        else -> MutedSand
                    }
                )
            }
        }
    }
}

@Composable
private fun PlayActionButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    testTag: String,
    tint: Color = WarmWhite,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .testTag(testTag)
            .size(width = 62.dp, height = 52.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) tint else SubtleAsh.copy(alpha = 0.45f),
                modifier = Modifier.size(21.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) MutedSand else SubtleAsh.copy(alpha = 0.45f),
                fontSize = 10.sp,
                maxLines = 1
            )
        }
    }
}

private fun playerNameFor(
    side: Side,
    settings: ChessSettings,
    state: PlayUiState,
    preset: AiPreset
): String {
    return when {
        settings.gameMode == GameMode.PASS_AND_PLAY -> if (side == Side.WHITE) "Player 1" else "Player 2"
        side == state.playerSide -> "You"
        else -> "${state.activeEngineName} (${preset.ratingLabel})"
    }
}

private fun sideLabel(side: Side): String = if (side == Side.WHITE) "White" else "Black"

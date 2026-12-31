package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FirstPage
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.LastPage
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.ChessMove
import com.example.chess.MoveClassification
import com.example.data.ChessSettings
import com.example.ui.components.BoardArrow
import com.example.ui.components.ChessBoardView
import com.example.ui.components.EvalAdvantageChart
import com.example.ui.components.EvalMeterBar
import com.example.ui.components.classificationColor
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ChessGreen
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MutedSand
import com.example.ui.theme.OnChessGreen
import com.example.ui.theme.SubtleAsh
import com.example.ui.theme.WarmWhite
import com.example.viewmodel.AnalysisUiState

@Composable
fun AnalyzeScreen(
    state: AnalysisUiState,
    settings: ChessSettings,
    onStep: (Int) -> Unit,
    onJumpToPly: (Int) -> Unit,
    onToggleAutoPlay: () -> Unit,
    onFlip: () -> Unit,
    onRunReview: () -> Unit,
    onSyncLiveGame: () -> Unit,
    onCopyPgn: () -> Unit,
    onCopyFen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tapeState = rememberLazyListState()
    LaunchedEffect(state.currentPly) {
        if (state.currentPly > 0 && state.sanMoves.isNotEmpty()) {
            tapeState.animateScrollToItem((state.currentPly - 1).coerceIn(0, state.sanMoves.lastIndex))
        }
    }

    val bestArrow = if (settings.showBestMoveArrow) {
        val uci = state.evaluation.bestMoveUci ?: state.activeAnalyzedMove?.bestMoveUci
        uci?.let { ChessMove.fromUciCoords(it) }?.let { (f, t, _) ->
            BoardArrow(f, t, settings.boardTheme.arrowColor)
        }
    } else null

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
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = WarmWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = state.openingName ?: "Engine Analysis & Game Review",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSand,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onSyncLiveGame,
                    modifier = Modifier.testTag("analyze_sync_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = "Sync current game",
                        tint = ChessGreen
                    )
                }
                IconButton(
                    onClick = onFlip,
                    modifier = Modifier.testTag("analyze_flip_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FlipCameraAndroid,
                        contentDescription = "Flip board",
                        tint = WarmWhite
                    )
                }
            }

            // Accuracy summary row if full review finished
            state.reviewSummary?.let { summary ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AccuracyCard(
                        label = "White",
                        playerName = state.whitePlayer,
                        accuracy = summary.whiteAccuracy,
                        isLight = true,
                        modifier = Modifier.weight(1f)
                    )
                    AccuracyCard(
                        label = "Black",
                        playerName = state.blackPlayer,
                        accuracy = summary.blackAccuracy,
                        isLight = false,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Board + vertical eval bar (exact matching height)
            androidx.compose.foundation.layout.BoxWithConstraints(
                modifier = Modifier.fillMaxWidth()
            ) {
                val gap = 6.dp
                val barWidth = 24.dp
                val boardSide = maxWidth - barWidth - gap

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    EvalMeterBar(
                        evaluation = state.evaluation,
                        flipped = state.flipped,
                        modifier = Modifier
                            .width(barWidth)
                            .height(boardSide)
                    )

                    ChessBoardView(
                        squares = state.squares,
                        theme = settings.boardTheme,
                        flipped = state.flipped,
                        selectedSquare = null,
                        lastMoveFrom = state.lastMoveFrom,
                        lastMoveTo = state.lastMoveTo,
                        legalTargets = emptySet(),
                        checkKingSquare = state.checkKingSquare,
                        showCoordinates = settings.showCoordinates,
                        showLegalHints = false,
                        arrows = listOfNotNull(bestArrow),
                        moveBadgeSquare = state.lastMoveTo,
                        moveBadgeClassification = state.activeAnalyzedMove?.classification,
                        interactive = false,
                        onSquareClick = {},
                        modifier = Modifier.size(boardSide)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Playback controls bar
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CharcoalSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onJumpToPly(0) },
                        enabled = state.currentPly > 0,
                        modifier = Modifier.testTag("analyze_first_btn")
                    ) {
                        Icon(Icons.Rounded.FirstPage, contentDescription = "First move", tint = WarmWhite)
                    }
                    IconButton(
                        onClick = { onStep(-1) },
                        enabled = state.currentPly > 0,
                        modifier = Modifier.testTag("analyze_prev_btn")
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous move", tint = WarmWhite)
                    }
                    IconButton(
                        onClick = onToggleAutoPlay,
                        enabled = state.uciMoves.isNotEmpty(),
                        modifier = Modifier.testTag("analyze_play_btn")
                    ) {
                        Icon(
                            imageVector = if (state.isAutoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isAutoPlaying) "Pause" else "Auto-play",
                            tint = ChessGreen
                        )
                    }
                    IconButton(
                        onClick = { onStep(1) },
                        enabled = state.currentPly < state.uciMoves.size,
                        modifier = Modifier.testTag("analyze_next_btn")
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next move", tint = WarmWhite)
                    }
                    IconButton(
                        onClick = { onJumpToPly(state.uciMoves.size) },
                        enabled = state.currentPly < state.uciMoves.size,
                        modifier = Modifier.testTag("analyze_last_btn")
                    ) {
                        Icon(Icons.Rounded.LastPage, contentDescription = "Last move", tint = WarmWhite)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Active Engine Line + Evaluation Card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ElevatedCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (state.evaluation.scoreCp >= 0) Color(0xFFEEEED2) else Color(0xFF1F1E1C)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = state.evaluation.formatScore(),
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (state.evaluation.scoreCp >= 0) Color(0xFF1F1E1C) else WarmWhite
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = state.evaluation.engineSource,
                                style = MaterialTheme.typography.labelLarge,
                                color = WarmWhite
                            )
                        }

                        if (state.isAnalyzingPosition) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = ChessGreen
                            )
                        } else {
                            Text(
                                text = "d${state.evaluation.depth} • ${formatNodes(state.evaluation.nodes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SubtleAsh
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    val analyzed = state.activeAnalyzedMove
                    if (analyzed != null) {
                        val badgeColor = classificationColor(analyzed.classification)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = analyzed.classification.badge,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF1A1917)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = buildString {
                                    append("${analyzed.san} is ${analyzed.classification.label}")
                                    if (analyzed.classification in listOf(
                                            MoveClassification.INACCURACY,
                                            MoveClassification.MISTAKE,
                                            MoveClassification.BLUNDER
                                        ) && analyzed.bestMoveSan != null
                                    ) {
                                        append("  •  Best: ${analyzed.bestMoveSan}")
                                    }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = badgeColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Text(
                        text = if (state.pvSan.isNotEmpty()) {
                            "Best line: ${state.pvSan.joinToString("  ")}"
                        } else {
                            "Tap Play or step forward to inspect engine lines"
                        },
                        fontFamily = JetBrainsMono,
                        fontSize = 12.sp,
                        color = MutedSand,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Interactive Evaluation Advantage Chart
            if (state.reviewSummary != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Advantage Graph (tap to jump)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MutedSand,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                EvalAdvantageChart(
                    evalSeriesCp = state.reviewSummary.evalSeriesCp,
                    selectedPly = state.currentPly,
                    onSelectPly = onJumpToPly
                )
            }

            // Move tape with classification dot colors
            if (state.sanMoves.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CharcoalSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                ) {
                    LazyRow(
                        state = tapeState,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(state.sanMoves) { idx, san ->
                            val ply = idx + 1
                            val isSelected = state.currentPly == ply
                            val cls = state.reviewSummary?.analyzedMoves?.getOrNull(idx)?.classification
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSelected) ChessGreen.copy(alpha = 0.25f) else Color.Transparent)
                                    .clickable { onJumpToPly(ply) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                if (idx % 2 == 0) {
                                    Text(
                                        text = "${idx / 2 + 1}. ",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SubtleAsh
                                    )
                                }
                                Text(
                                    text = san,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) ChessGreen else WarmWhite,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                                if (cls != null) {
                                    Spacer(Modifier.width(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(classificationColor(cls))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Primary CTA: Run Full Game Review
            Button(
                onClick = onRunReview,
                enabled = state.uciMoves.isNotEmpty() && !state.isReviewingGame,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("run_game_review_btn"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ChessGreen,
                    contentColor = OnChessGreen
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (state.isReviewingGame) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.2.dp,
                        color = OnChessGreen
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Analyzing Game…", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (state.reviewSummary == null) "Run Full Game Review" else "Re-run Game Review",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Export FEN / PGN row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopyPgn,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("copy_pgn_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = WarmWhite)
                    Spacer(Modifier.width(6.dp))
                    Text("Copy PGN", color = WarmWhite)
                }
                OutlinedButton(
                    onClick = onCopyFen,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("copy_fen_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = WarmWhite)
                    Spacer(Modifier.width(6.dp))
                    Text("Copy FEN", color = WarmWhite)
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun AccuracyCard(
    label: String,
    playerName: String,
    accuracy: Int,
    isLight: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ElevatedCard,
        modifier = modifier.border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (isLight) Color(0xFFEEEED2) else Color(0xFF282623))
                            .border(1.dp, HairlineBorder, CircleShape)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = SubtleAsh
                    )
                }
                Text(
                    text = playerName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = WarmWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "$accuracy%",
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = when {
                    accuracy >= 85 -> ChessGreen
                    accuracy >= 70 -> WarmWhite
                    else -> Color(0xFFF7C631)
                }
            )
        }
    }
}

private fun formatNodes(nodes: Long): String = when {
    nodes >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM", nodes / 1_000_000.0)
    nodes >= 1_000 -> String.format(java.util.Locale.US, "%.1fk", nodes / 1_000.0)
    else -> nodes.toString()
}

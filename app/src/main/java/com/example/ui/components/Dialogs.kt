package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.chess.GameResult
import com.example.chess.PieceType
import com.example.chess.Pieces
import com.example.chess.Side
import com.example.ui.theme.ChessGreen
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InaccuracyAmber
import com.example.ui.theme.MutedSand
import com.example.ui.theme.OnChessGreen
import com.example.ui.theme.WarmWhite

@Composable
fun PromotionPickerDialog(
    side: Side,
    onPick: (PieceType) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ElevatedCard,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Promote Pawn",
                    style = MaterialTheme.typography.titleLarge,
                    color = WarmWhite
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val options = listOf(
                        PieceType.QUEEN,
                        PieceType.ROOK,
                        PieceType.BISHOP,
                        PieceType.KNIGHT
                    )
                    options.forEach { type ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                                .clickable { onPick(type) }
                                .testTag("promote_${type.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            ChessPieceIcon(
                                piece = Pieces.make(side, type),
                                modifier = Modifier.size(48.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GameOverDialog(
    result: GameResult,
    moveCount: Int,
    openingName: String?,
    onAnalyzeGame: () -> Unit,
    onNewGame: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDraw = result.winnerSide == null
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ElevatedCard,
            tonalElevation = 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (isDraw) MaterialTheme.colorScheme.surfaceVariant
                            else InaccuracyAmber.copy(alpha = 0.18f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isDraw) Icons.Rounded.Handshake else Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = if (isDraw) MutedSand else InaccuracyAmber,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = result.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = WarmWhite,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = buildString {
                        append("$moveCount moves")
                        if (!openingName.isNullOrBlank()) append("  •  $openingName")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSand,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))

                Button(
                    onClick = onAnalyzeGame,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("game_over_analyze_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChessGreen,
                        contentColor = OnChessGreen
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Analytics,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text("Game Review", fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Board", color = WarmWhite)
                    }
                    Button(
                        onClick = onNewGame,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("game_over_new_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = WarmWhite
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(6.dp))
                        Text("New")
                    }
                }
            }
        }
    }
}

package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.MoveClassification
import com.example.chess.Pieces
import com.example.chess.Squares
import com.example.ui.theme.BestGreen
import com.example.ui.theme.BlunderRed
import com.example.ui.theme.BoardTheme
import com.example.ui.theme.BookTan
import com.example.ui.theme.BrilliantTeal
import com.example.ui.theme.GoodSage
import com.example.ui.theme.GreatBlue
import com.example.ui.theme.InaccuracyAmber
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MistakeOrange
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class BoardArrow(
    val fromSq: Int,
    val toSq: Int,
    val color: Color
)

@Composable
fun ChessBoardView(
    squares: IntArray,
    theme: BoardTheme,
    flipped: Boolean,
    selectedSquare: Int?,
    lastMoveFrom: Int?,
    lastMoveTo: Int?,
    legalTargets: Set<Int>,
    checkKingSquare: Int?,
    showCoordinates: Boolean,
    showLegalHints: Boolean,
    arrows: List<BoardArrow> = emptyList(),
    moveBadgeSquare: Int? = null,
    moveBadgeClassification: MoveClassification? = null,
    interactive: Boolean = true,
    onSquareClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(6.dp))
            .testTag("chess_board")
    ) {
        val boardSize = maxWidth
        val coordFontSize = (boardSize.value / 34f).coerceIn(8f, 12f).sp
        val badgeSize = (boardSize / 20f).coerceIn(16.dp, 24.dp)

        Column(modifier = Modifier.fillMaxSize()) {
            for (rowIdx in 0..7) {
                val rank = if (flipped) rowIdx else 7 - rowIdx
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    for (colIdx in 0..7) {
                        val file = if (flipped) 7 - colIdx else colIdx
                        val sq = Squares.of(file, rank)
                        val isLight = (file + rank) % 2 == 1
                        val piece = squares.getOrElse(sq) { Pieces.EMPTY }

                        val isLastMove = sq == lastMoveFrom || sq == lastMoveTo
                        val isSelected = sq == selectedSquare
                        val isTarget = showLegalHints && legalTargets.contains(sq)
                        val isKingInCheck = sq == checkKingSquare

                        val baseBg = when {
                            isLastMove -> if (isLight) theme.highlightLight else theme.highlightDark
                            else -> if (isLight) theme.lightSquare else theme.darkSquare
                        }
                        val coordColor = if (isLight) theme.darkSquare else theme.lightSquare

                        val desc = buildString {
                            append(Squares.name(sq))
                            val t = Pieces.typeOf(piece)
                            val s = Pieces.sideOf(piece)
                            if (t != null && s != null) {
                                append(", ${s.name.lowercase()} ${t.name.lowercase()}")
                            } else {
                                append(", empty")
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(baseBg)
                                .then(
                                    if (interactive) {
                                        Modifier.clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) { onSquareClick(sq) }
                                    } else Modifier
                                )
                                .semantics { contentDescription = desc }
                        ) {
                            // Selected overlay tint
                            if (isSelected) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(theme.selectedColor)
                                )
                            }

                            // Red radial glow when king is in check
                            if (isKingInCheck) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(theme.checkGlow, Color.Transparent),
                                            center = center,
                                            radius = size.minDimension * 0.68f
                                        ),
                                        radius = size.minDimension * 0.68f
                                    )
                                }
                            }

                            // Rank coordinate on leftmost column
                            if (showCoordinates && colIdx == 0) {
                                Text(
                                    text = (rank + 1).toString(),
                                    color = coordColor,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = coordFontSize,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(start = 2.dp, top = 1.dp)
                                )
                            }

                            // File coordinate on bottom row
                            if (showCoordinates && rowIdx == 7) {
                                Text(
                                    text = ('a' + file).toString(),
                                    color = coordColor,
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = coordFontSize,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 2.dp, bottom = 0.dp)
                                )
                            }

                            // Legal move indicators
                            if (isTarget) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    if (piece == Pieces.EMPTY) {
                                        drawCircle(
                                            color = Color(0x48000000),
                                            radius = size.minDimension * 0.16f,
                                            center = center
                                        )
                                    } else {
                                        drawCircle(
                                            color = Color(0x52000000),
                                            radius = size.minDimension * 0.43f,
                                            center = center,
                                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                                width = size.minDimension * 0.085f
                                            )
                                        )
                                    }
                                }
                            }

                            // Piece sprite
                            if (piece != Pieces.EMPTY) {
                                ChessPieceIcon(
                                    piece = piece,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(2.dp)
                                )
                            }

                            // Move classification badge on destination square in Analyze mode
                            if (moveBadgeSquare == sq && moveBadgeClassification != null) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(1.dp)
                                        .size(badgeSize)
                                        .clip(CircleShape)
                                        .background(classificationColor(moveBadgeClassification)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = moveBadgeClassification.badge,
                                        color = Color(0xFF1A1917),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 8.sp,
                                        lineHeight = 8.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Overlay engine/hint arrows
        if (arrows.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cell = size.width / 8f
                for (arrow in arrows) {
                    val fromCenter = squareCenter(arrow.fromSq, flipped, cell)
                    val toCenter = squareCenter(arrow.toSq, flipped, cell)
                    drawBoardArrow(fromCenter, toCenter, arrow.color, cell)
                }
            }
        }
    }
}

private fun squareCenter(sq: Int, flipped: Boolean, cell: Float): Offset {
    val file = Squares.fileOf(sq)
    val rank = Squares.rankOf(sq)
    val col = if (flipped) 7 - file else file
    val row = if (flipped) rank else 7 - rank
    return Offset((col + 0.5f) * cell, (row + 0.5f) * cell)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBoardArrow(
    start: Offset,
    end: Offset,
    color: Color,
    cell: Float
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val angle = atan2(dy, dx)
    val headLen = cell * 0.42f
    val headHalfWidth = cell * 0.28f
    val shaftEnd = Offset(
        end.x - headLen * 0.72f * cos(angle),
        end.y - headLen * 0.72f * sin(angle)
    )
    drawLine(
        color = color,
        start = start,
        end = shaftEnd,
        strokeWidth = cell * 0.19f,
        cap = StrokeCap.Round
    )
    val p1 = end
    val p2 = Offset(
        end.x - headLen * cos(angle) - headHalfWidth * sin(angle),
        end.y - headLen * sin(angle) + headHalfWidth * cos(angle)
    )
    val p3 = Offset(
        end.x - headLen * cos(angle) + headHalfWidth * sin(angle),
        end.y - headLen * sin(angle) - headHalfWidth * cos(angle)
    )
    val tri = Path().apply {
        moveTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        lineTo(p3.x, p3.y)
        close()
    }
    drawPath(tri, color = color)
}

fun classificationColor(c: MoveClassification): Color = when (c) {
    MoveClassification.BOOK -> BookTan
    MoveClassification.BRILLIANT -> BrilliantTeal
    MoveClassification.GREAT -> GreatBlue
    MoveClassification.BEST -> BestGreen
    MoveClassification.EXCELLENT -> GoodSage
    MoveClassification.GOOD -> GoodSage
    MoveClassification.INACCURACY -> InaccuracyAmber
    MoveClassification.MISTAKE -> MistakeOrange
    MoveClassification.BLUNDER -> BlunderRed
}

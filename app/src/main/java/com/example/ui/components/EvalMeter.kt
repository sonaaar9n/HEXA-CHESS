package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.EngineEvaluation
import com.example.ui.theme.ChessGreen
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.EvalBlack
import com.example.ui.theme.EvalWhite
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMono
import kotlin.math.roundToInt

/**
 * Classic vertical advantage bar placed alongside the chessboard.
 * Smoothly animates between White and Black advantage and auto-flips with the board.
 */
@Composable
fun EvalMeterBar(
    evaluation: EngineEvaluation,
    flipped: Boolean,
    modifier: Modifier = Modifier
) {
    val targetWhiteFrac = evaluation.winBarFraction()
    val animatedWhiteFrac by animateFloatAsState(
        targetValue = targetWhiteFrac,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "eval_bar_fraction"
    )
    val scoreText = evaluation.formatScore()
    val whiteWinning = evaluation.scoreCp >= 0 || (evaluation.mateIn ?: 0) > 0

    Box(
        modifier = modifier
            .width(24.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(EvalBlack)
            .border(1.dp, HairlineBorder, RoundedCornerShape(6.dp))
            .testTag("eval_meter_bar")
    ) {
        // White advantage fill anchored at bottom (normal) or top (flipped)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(animatedWhiteFrac)
                .align(if (flipped) Alignment.TopCenter else Alignment.BottomCenter)
                .background(EvalWhite)
        )

        // Subtle centerline marker
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.Center)
                .background(Color(0x55888888))
        )

        // Score readout pinned to winning side
        val pinTop = if (flipped) whiteWinning else !whiteWinning
        val textColor = if (whiteWinning) Color(0xFF1F1E1C) else Color(0xFFF5F3EC)
        Text(
            text = scoreText.replace("+", ""),
            color = textColor,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            maxLines = 1,
            modifier = Modifier
                .align(if (pinTop) Alignment.TopCenter else Alignment.BottomCenter)
                .padding(vertical = 4.dp)
        )
    }
}

/**
 * Interactive evaluation advantage graph over a full game (tap any ply to jump to that move).
 */
@Composable
fun EvalAdvantageChart(
    evalSeriesCp: List<Int>,
    selectedPly: Int,
    onSelectPly: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ElevatedCard)
            .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
            .pointerInput(evalSeriesCp) {
                detectTapGestures { offset ->
                    if (evalSeriesCp.size > 1) {
                        val frac = (offset.x / size.width).coerceIn(0f, 1f)
                        val ply = (frac * (evalSeriesCp.size - 1)).roundToInt()
                        onSelectPly(ply)
                    }
                }
            }
            .testTag("eval_advantage_chart")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val midY = size.height / 2f
            // Subtle zero line
            drawLine(
                color = Color(0x669E998E),
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.5f
            )

            if (evalSeriesCp.size < 2) return@Canvas

            val stepX = size.width / (evalSeriesCp.size - 1).coerceAtLeast(1)
            val maxCp = 700f

            fun yFor(cp: Int): Float {
                val clamped = cp.toFloat().coerceIn(-maxCp, maxCp)
                val normalized = (clamped / maxCp) * 0.44f // leave breathing room
                return midY - normalized * size.height
            }

            // Fill area under/above zero line
            val areaPath = Path().apply {
                moveTo(0f, midY)
                for (i in evalSeriesCp.indices) {
                    lineTo(i * stepX, yFor(evalSeriesCp[i]))
                }
                lineTo((evalSeriesCp.size - 1) * stepX, midY)
                close()
            }
            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xBBF5F3EC), Color(0x55F5F3EC), Color(0x223C3A36))
                )
            )

            // Crisp eval line
            val linePath = Path().apply {
                for (i in evalSeriesCp.indices) {
                    val x = i * stepX
                    val y = yFor(evalSeriesCp[i])
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
            }
            drawPath(
                path = linePath,
                color = EvalWhite,
                style = Stroke(width = 2.4f)
            )

            // Active ply vertical cursor
            val cursorX = (selectedPly.coerceIn(0, evalSeriesCp.lastIndex)) * stepX
            val cursorY = yFor(evalSeriesCp[selectedPly.coerceIn(0, evalSeriesCp.lastIndex)])
            drawLine(
                color = ChessGreen,
                start = Offset(cursorX, 0f),
                end = Offset(cursorX, size.height),
                strokeWidth = 2.5f
            )
            drawCircle(
                color = ChessGreen,
                radius = 5.5f,
                center = Offset(cursorX, cursorY)
            )
            drawCircle(
                color = EvalWhite,
                radius = 2.8f,
                center = Offset(cursorX, cursorY)
            )
        }
    }
}

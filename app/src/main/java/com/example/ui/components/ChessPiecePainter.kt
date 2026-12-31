package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.chess.PieceType
import com.example.chess.Pieces
import com.example.chess.Side

/**
 * Renders crisp Staunton-style vector chess pieces scaled in a 100x100 virtual box.
 * Zero dependency on device emoji/Unicode fonts (consistent across Android 10–14+ OEMs).
 */
@Composable
fun ChessPieceIcon(
    piece: Int,
    modifier: Modifier = Modifier
) {
    val type = Pieces.typeOf(piece) ?: return
    val side = Pieces.sideOf(piece) ?: return
    Canvas(modifier = modifier) {
        drawChessPiece(type, side, size.width, size.height)
    }
}

@Composable
fun MiniPieceBadge(
    type: PieceType,
    side: Side,
    size: Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        drawChessPiece(type, side, this.size.width, this.size.height)
    }
}

fun DrawScope.drawChessPiece(
    type: PieceType,
    side: Side,
    width: Float,
    height: Float
) {
    val isWhite = side == Side.WHITE
    val fill = if (isWhite) Color(0xFFFAF7EE) else Color(0xFF282623)
    val shade = if (isWhite) Color(0xFFDED8C6) else Color(0xFF141312)
    val outline = if (isWhite) Color(0xFF1E1C19) else Color(0xFF0E0D0C)
    val detail = if (isWhite) Color(0xFF2C2925) else Color(0xFFC9C4B8)
    val rimStroke = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val thinStroke = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    val scaleX = width / 100f
    val scaleY = height / 100f

    withTransform({ scale(scaleX, scaleY, pivot = Offset.Zero) }) {
        // Subtle grounding shadow
        drawOval(
            color = Color(0x30000000),
            topLeft = Offset(18f, 84f),
            size = Size(64f, 10f)
        )

        when (type) {
            PieceType.PAWN -> drawPawn(fill, shade, outline, rimStroke)
            PieceType.ROOK -> drawRook(fill, shade, outline, detail, rimStroke, thinStroke)
            PieceType.KNIGHT -> drawKnight(fill, shade, outline, detail, rimStroke, thinStroke)
            PieceType.BISHOP -> drawBishop(fill, shade, outline, detail, rimStroke, thinStroke)
            PieceType.QUEEN -> drawQueen(fill, shade, outline, detail, rimStroke, thinStroke)
            PieceType.KING -> drawKing(fill, shade, outline, detail, rimStroke, thinStroke)
        }
    }
}

private fun DrawScope.drawBasePlate(fill: Color, shade: Color, outline: Color, stroke: Stroke) {
    val base = Path().apply {
        moveTo(20f, 86f)
        lineTo(80f, 86f)
        quadraticTo(83f, 81f, 77f, 76f)
        lineTo(23f, 76f)
        quadraticTo(17f, 81f, 20f, 86f)
        close()
    }
    drawPath(base, fill)
    drawRect(color = shade, topLeft = Offset(22f, 82f), size = Size(56f, 4f))
    drawPath(base, outline, style = stroke)
}

private fun DrawScope.drawPawn(fill: Color, shade: Color, outline: Color, stroke: Stroke) {
    val body = Path().apply {
        moveTo(25f, 84f)
        cubicTo(26f, 66f, 38f, 54f, 40f, 44f)
        lineTo(35f, 41f)
        lineTo(65f, 41f)
        lineTo(60f, 44f)
        cubicTo(62f, 54f, 74f, 66f, 75f, 84f)
        close()
    }
    drawPath(body, fill)
    val shadowSide = Path().apply {
        moveTo(52f, 42f)
        lineTo(60f, 44f)
        cubicTo(62f, 54f, 73f, 66f, 74f, 84f)
        lineTo(54f, 84f)
        close()
    }
    drawPath(shadowSide, shade)
    drawPath(body, outline, style = stroke)

    // Head
    drawCircle(color = fill, radius = 14.5f, center = Offset(50f, 29f))
    drawArc(
        color = shade,
        startAngle = -35f,
        sweepAngle = 125f,
        useCenter = false,
        topLeft = Offset(38f, 17f),
        size = Size(24f, 24f),
        style = Stroke(width = 4.5f, cap = StrokeCap.Round)
    )
    drawCircle(color = outline, radius = 14.5f, center = Offset(50f, 29f), style = stroke)
    // Collar pill
    drawRoundRect(
        color = fill,
        topLeft = Offset(33f, 40f),
        size = Size(34f, 7.5f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(
        color = outline,
        topLeft = Offset(33f, 40f),
        size = Size(34f, 7.5f),
        cornerRadius = CornerRadius(4f, 4f),
        style = stroke
    )
    drawBasePlate(fill, shade, outline, stroke)
}

private fun DrawScope.drawRook(
    fill: Color,
    shade: Color,
    outline: Color,
    detail: Color,
    stroke: Stroke,
    thin: Stroke
) {
    val body = Path().apply {
        moveTo(26f, 78f)
        lineTo(31f, 38f)
        lineTo(69f, 38f)
        lineTo(74f, 78f)
        close()
    }
    drawPath(body, fill)
    drawPath(
        Path().apply {
            moveTo(52f, 38f)
            lineTo(69f, 38f)
            lineTo(74f, 78f)
            lineTo(54f, 78f)
            close()
        },
        shade
    )
    drawPath(body, outline, style = stroke)

    // Battlements crown
    val crown = Path().apply {
        moveTo(24f, 38f)
        lineTo(22f, 18f)
        lineTo(34f, 18f)
        lineTo(34f, 26f)
        lineTo(44f, 26f)
        lineTo(44f, 18f)
        lineTo(56f, 18f)
        lineTo(56f, 26f)
        lineTo(66f, 26f)
        lineTo(66f, 18f)
        lineTo(78f, 18f)
        lineTo(76f, 38f)
        close()
    }
    drawPath(crown, fill)
    drawPath(crown, outline, style = stroke)

    // Horizontal trim lines
    drawLine(detail, Offset(28f, 38f), Offset(72f, 38f), strokeWidth = 2.6f)
    drawLine(detail, Offset(30f, 70f), Offset(70f, 70f), strokeWidth = 2.2f)
    // Arch window accent
    drawRoundRect(
        color = detail.copy(alpha = 0.25f),
        topLeft = Offset(45f, 47f),
        size = Size(10f, 14f),
        cornerRadius = CornerRadius(5f, 5f)
    )
    drawRoundRect(
        color = detail,
        topLeft = Offset(45f, 47f),
        size = Size(10f, 14f),
        cornerRadius = CornerRadius(5f, 5f),
        style = thin
    )
    drawBasePlate(fill, shade, outline, stroke)
}

private fun DrawScope.drawKnight(
    fill: Color,
    shade: Color,
    outline: Color,
    detail: Color,
    stroke: Stroke,
    thin: Stroke
) {
    val horse = Path().apply {
        moveTo(22f, 78f)
        lineTo(78f, 78f)
        cubicTo(78f, 52f, 68f, 30f, 53f, 22f)
        // Ear
        lineTo(50f, 12f)
        lineTo(42f, 21f)
        // Forehead & snout
        lineTo(35f, 25f)
        lineTo(22f, 43f)
        quadraticTo(19f, 50f, 26f, 54f)
        quadraticTo(33f, 56f, 42f, 48f)
        // Jaw to chest curve
        cubicTo(45f, 56f, 32f, 62f, 22f, 78f)
        close()
    }
    drawPath(horse, fill)

    // Mane shadow sweep
    val mane = Path().apply {
        moveTo(53f, 22f)
        cubicTo(68f, 30f, 78f, 52f, 78f, 78f)
        lineTo(66f, 78f)
        cubicTo(65f, 52f, 59f, 35f, 49f, 26f)
        close()
    }
    drawPath(mane, shade)
    drawPath(horse, outline, style = stroke)

    // Eye
    drawCircle(color = detail, radius = 3.0f, center = Offset(38f, 32f))
    // Nostril
    drawCircle(color = detail, radius = 2.0f, center = Offset(26f, 46f))
    // Mane ridge line
    val ridge = Path().apply {
        moveTo(52f, 28f)
        cubicTo(62f, 38f, 68f, 54f, 68f, 74f)
    }
    drawPath(ridge, detail, style = thin)

    drawBasePlate(fill, shade, outline, stroke)
}

private fun DrawScope.drawBishop(
    fill: Color,
    shade: Color,
    outline: Color,
    detail: Color,
    stroke: Stroke,
    thin: Stroke
) {
    // Skirt base
    val skirt = Path().apply {
        moveTo(26f, 77f)
        cubicTo(30f, 63f, 38f, 56f, 39f, 49f)
        lineTo(61f, 49f)
        cubicTo(62f, 56f, 70f, 63f, 74f, 77f)
        close()
    }
    drawPath(skirt, fill)
    drawPath(skirt, outline, style = stroke)

    // Miter head
    val miter = Path().apply {
        moveTo(39f, 49f)
        cubicTo(29f, 41f, 33f, 24f, 50f, 17f)
        cubicTo(67f, 24f, 71f, 41f, 61f, 49f)
        close()
    }
    drawPath(miter, fill)
    // Shade right half
    drawPath(
        Path().apply {
            moveTo(50f, 17f)
            cubicTo(67f, 24f, 71f, 41f, 61f, 49f)
            lineTo(52f, 49f)
            close()
        },
        shade
    )
    drawPath(miter, outline, style = stroke)

    // Top finial ball
    drawCircle(color = fill, radius = 5.2f, center = Offset(50f, 13.5f))
    drawCircle(color = outline, radius = 5.2f, center = Offset(50f, 13.5f), style = stroke)

    // Classic miter slit & cross
    drawLine(detail, Offset(50f, 26f), Offset(50f, 41f), strokeWidth = 2.8f, cap = StrokeCap.Round)
    drawLine(detail, Offset(43f, 33f), Offset(57f, 33f), strokeWidth = 2.8f, cap = StrokeCap.Round)

    // Collar band
    drawRoundRect(
        color = fill,
        topLeft = Offset(34f, 47f),
        size = Size(32f, 6.5f),
        cornerRadius = CornerRadius(3.5f, 3.5f)
    )
    drawRoundRect(
        color = outline,
        topLeft = Offset(34f, 47f),
        size = Size(32f, 6.5f),
        cornerRadius = CornerRadius(3.5f, 3.5f),
        style = thin
    )
    drawBasePlate(fill, shade, outline, stroke)
}

private fun DrawScope.drawQueen(
    fill: Color,
    shade: Color,
    outline: Color,
    detail: Color,
    stroke: Stroke,
    thin: Stroke
) {
    val crown = Path().apply {
        moveTo(27f, 76f)
        lineTo(18f, 34f)
        lineTo(34f, 51f)
        lineTo(34f, 26f)
        lineTo(44f, 49f)
        lineTo(50f, 21f)
        lineTo(56f, 49f)
        lineTo(66f, 26f)
        lineTo(66f, 51f)
        lineTo(82f, 34f)
        lineTo(73f, 76f)
        close()
    }
    drawPath(crown, fill)
    drawPath(
        Path().apply {
            moveTo(50f, 21f)
            lineTo(56f, 49f)
            lineTo(66f, 26f)
            lineTo(66f, 51f)
            lineTo(82f, 34f)
            lineTo(73f, 76f)
            lineTo(50f, 76f)
            close()
        },
        shade
    )
    drawPath(crown, outline, style = stroke)

    // Crown jewels (5 points)
    val jewels = listOf(
        Offset(17f, 30f),
        Offset(33f, 22f),
        Offset(50f, 17f),
        Offset(67f, 22f),
        Offset(83f, 30f)
    )
    for (pt in jewels) {
        drawCircle(color = fill, radius = 4.6f, center = pt)
        drawCircle(color = outline, radius = 4.6f, center = pt, style = thin)
    }

    // Inner crown band
    drawLine(detail, Offset(28f, 68f), Offset(72f, 68f), strokeWidth = 2.4f)
    drawLine(detail, Offset(26f, 61f), Offset(74f, 61f), strokeWidth = 2.0f)
    drawBasePlate(fill, shade, outline, stroke)
}

private fun DrawScope.drawKing(
    fill: Color,
    shade: Color,
    outline: Color,
    detail: Color,
    stroke: Stroke,
    thin: Stroke
) {
    // Top cross
    drawLine(outline, Offset(50f, 8f), Offset(50f, 27f), strokeWidth = 9.0f, cap = StrokeCap.Square)
    drawLine(outline, Offset(41f, 15f), Offset(59f, 15f), strokeWidth = 8.5f, cap = StrokeCap.Square)
    drawLine(fill, Offset(50f, 9f), Offset(50f, 27f), strokeWidth = 3.8f, cap = StrokeCap.Square)
    drawLine(fill, Offset(42f, 15f), Offset(58f, 15f), strokeWidth = 3.6f, cap = StrokeCap.Square)

    // Main double-lobed royal crown
    val lobes = Path().apply {
        moveTo(26f, 76f)
        cubicTo(14f, 56f, 14f, 36f, 31f, 34f)
        cubicTo(40f, 33f, 46f, 41f, 50f, 47f)
        cubicTo(54f, 41f, 60f, 33f, 69f, 34f)
        cubicTo(86f, 36f, 86f, 56f, 74f, 76f)
        close()
    }
    drawPath(lobes, fill)
    drawPath(
        Path().apply {
            moveTo(50f, 47f)
            cubicTo(54f, 41f, 60f, 33f, 69f, 34f)
            cubicTo(86f, 36f, 86f, 56f, 74f, 76f)
            lineTo(50f, 76f)
            close()
        },
        shade
    )
    drawPath(lobes, outline, style = stroke)

    // Center cap dome
    val dome = Path().apply {
        moveTo(39f, 42f)
        cubicTo(40f, 25f, 60f, 25f, 61f, 42f)
        quadraticTo(50f, 48f, 39f, 42f)
        close()
    }
    drawPath(dome, fill)
    drawPath(dome, outline, style = thin)

    // Center vertical ornament & band
    drawLine(detail, Offset(50f, 47f), Offset(50f, 68f), strokeWidth = 2.4f)
    drawLine(detail, Offset(28f, 68f), Offset(72f, 68f), strokeWidth = 2.4f)
    drawBasePlate(fill, shade, outline, stroke)
}

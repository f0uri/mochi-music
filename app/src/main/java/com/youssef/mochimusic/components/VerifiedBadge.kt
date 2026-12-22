package com.youssef.mochimusic.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The verification badge he asked for: Instagram's, not ours.
 *
 * Twelve shallow scalloped teeth so the silhouette stays a circle with a saw-toothed rim, filled
 * in Instagram's blue, with a white check centred inside it at Instagram's weight. It is drawn
 * rather than looked up, because the silhouette has to be exact and an icon set would give
 * whatever it happens to have.
 */
@Composable
internal fun VerifiedBadge(
    modifier: Modifier = Modifier,
    size: Dp = 17.dp,
) {
    Canvas(modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        // tokens.md section 7: base radius 10.45 on a 24 grid, varying 4.8% either side.
        val half = this.size.minDimension / 2f
        val outer = half * (10.45f * 1.048f / 12f)
        val inner = half * (10.45f * 0.952f / 12f)
        val teeth = 12
        val step = (2.0 * PI / teeth).toFloat()

        val burst = Path()
        for (i in 0 until teeth) {
            val a0 = i * step
            val a1 = a0 + step
            val mid = a0 + step / 2f
            val notchA = Offset(cx + inner * cos(a0), cy + inner * sin(a0))
            val notchB = Offset(cx + inner * cos(a1), cy + inner * sin(a1))
            val peak = Offset(cx + outer * cos(mid), cy + outer * sin(mid))
            if (i == 0) burst.moveTo(notchA.x, notchA.y)
            // Two shallow quadratics per tooth: out to the peak, back to the next notch.
            burst.quadraticBezierTo(
                cx + outer * cos(a0 + step * 0.25f),
                cy + outer * sin(a0 + step * 0.25f),
                peak.x,
                peak.y,
            )
            burst.quadraticBezierTo(
                cx + outer * cos(a0 + step * 0.75f),
                cy + outer * sin(a0 + step * 0.75f),
                notchB.x,
                notchB.y,
            )
        }
        burst.close()
        drawPath(burst, Color(0xFF0095F6))

        val w = this.size.width
        val h = this.size.height
        // The sheet's own path, M7.1 12.3 L10.3 15.4 L16.9 8.6 on a 24 grid.
        val check = Path().apply {
            moveTo(w * (7.1f / 24f), h * (12.3f / 24f))
            lineTo(w * (10.3f / 24f), h * (15.4f / 24f))
            lineTo(w * (16.9f / 24f), h * (8.6f / 24f))
        }
        drawPath(
            check,
            Color.White,
            style = Stroke(width = w * (2.9f / 24f), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/** A small lock, drawn: the handle is read-only and the reason has to be visible. */
@Composable
internal fun LockMark(
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
    tint: Color = Color.Unspecified,
) {
    val colour = if (tint == Color.Unspecified) Color(0xFF8E8E93) else tint
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.11f, cap = StrokeCap.Round)
        // shackle
        drawArc(
            color = colour,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.26f, h * 0.10f),
            size = androidx.compose.ui.geometry.Size(w * 0.48f, h * 0.52f),
            style = stroke,
        )
        // body
        val body = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = w * 0.14f,
                    top = h * 0.42f,
                    right = w * 0.86f,
                    bottom = h * 0.94f,
                    radiusX = w * 0.14f,
                    radiusY = w * 0.14f,
                ),
            )
        }
        drawPath(body, colour)
    }
}

/** Three dots, drawn: the overflow capsule's mark. */
@Composable
internal fun CapsuleDots(tint: Color) {
    Canvas(Modifier.size(13.dp)) {
        val r = size.minDimension / 12f
        val cy = size.height / 2f
        listOf(0.24f, 0.5f, 0.76f).forEach { fx ->
            drawCircle(tint, radius = r, center = Offset(size.width * fx, cy))
        }
    }
}

/** A check, drawn: the menu's tick and the badge's tick. */
@Composable
internal fun CheckMark(tint: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.18f, h * 0.54f)
            lineTo(w * 0.42f, h * 0.78f)
            lineTo(w * 0.84f, h * 0.24f)
        }
        drawPath(path, tint, style = Stroke(width = w * 0.16f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Two arrows chasing each other: the repost mark. */
@Composable
internal fun RepostMark(tint: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.13f, cap = StrokeCap.Round)
        drawArc(
            color = tint,
            startAngle = 40f,
            sweepAngle = 250f,
            useCenter = false,
            topLeft = Offset(w * 0.18f, h * 0.18f),
            size = androidx.compose.ui.geometry.Size(w * 0.64f, h * 0.64f),
            style = stroke,
        )
        val head = Path().apply {
            moveTo(w * 0.58f, h * 0.10f)
            lineTo(w * 0.86f, h * 0.26f)
            lineTo(w * 0.56f, h * 0.38f)
            close()
        }
        drawPath(head, tint)
    }
}

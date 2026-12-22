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
        val outer = this.size.minDimension / 2f
        // Shallow: the teeth are a rim, not a flower. 0.93 keeps the circle reading as a circle.
        val inner = outer * 0.93f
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
        val check = Path().apply {
            moveTo(w * 0.27f, h * 0.52f)
            lineTo(w * 0.44f, h * 0.69f)
            lineTo(w * 0.74f, h * 0.34f)
        }
        drawPath(
            check,
            Color.White,
            style = Stroke(width = w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round),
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

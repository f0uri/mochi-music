package com.youssef.mochimusic.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The four-colour Google mark on a white circle.
 *
 * One composable so the account sheet's sign-in row and the entry screen cannot drift apart:
 * the same action looks the same in both places, in both languages and in RTL.
 */
@Composable
internal fun GoogleMark(size: Dp = 18.dp, modifier: Modifier = Modifier) {
    val blue = Color(0xFF4285F4)
    val green = Color(0xFF34A853)
    val yellow = Color(0xFFFBBC05)
    val red = Color(0xFFEA4335)
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size * 0.66f)) {
            val stroke = this.size.minDimension * 0.24f
            val inset = stroke / 2f
            val topLeft = Offset(inset, inset)
            val ringSize = Size(this.size.width - stroke, this.size.height - stroke)
            fun arc(color: Color, start: Float, sweep: Float) {
                drawArc(
                    color = color,
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = ringSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt),
                )
            }
            arc(blue, -30f, 95f)
            arc(green, 65f, 90f)
            arc(yellow, 155f, 70f)
            arc(red, 225f, 100f)
            // The bar that closes the G, entering from the right.
            drawRect(
                color = blue,
                topLeft = Offset(this.size.width * 0.52f, this.size.height * 0.5f - stroke / 2f),
                size = Size(this.size.width * 0.48f, stroke),
            )
        }
    }
}

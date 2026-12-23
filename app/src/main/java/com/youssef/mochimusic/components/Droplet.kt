package com.youssef.mochimusic.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The active indicator, as a drop of water rather than a pill.
 *
 * His words: as if there is a floating drop of water in it, and blurry. It is one droplet that
 * moves to the selected item with a short spring, so the bottom bar and the profile's tab strip
 * read as one family: a soft body, a specular highlight along its upper edge, and a soft shadow
 * under it. Nothing else moves, there is no ripple and no wobble, and the icon and label stay on
 * top at their usual contrast.
 *
 * The blur of what is behind it is the glass surface's own job: the bar and the strip are drawn
 * with [GlassCard], which frosts the wash rather than sampling shapes, so the artwork shows
 * through as colour.
 */
@Composable
internal fun DropletIndicator(
    count: Int,
    selected: Int,
    itemHeight: Dp,
    modifier: Modifier = Modifier,
    inset: Dp = 8.dp,
) {
    if (count <= 0) return
    BoxWithConstraints(modifier) {
        val usable = (maxWidth - inset * 2).coerceAtLeast(1.dp)
        val itemWidth = usable / count
        val target = inset + itemWidth * selected.coerceIn(0, count - 1)
        val x by animateDpAsState(
            targetValue = target,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "droplet",
        )
        Box(
            Modifier
                .offset(x = x)
                .size(width = itemWidth, height = itemHeight)
                .drawBehind {
                    val radius = size.height / 2f
                    // The shadow under the drop: a soft dark oval, so it sits on the surface
                    // rather than being painted on it.
                    drawOval(
                        brush = Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.16f), Color.Transparent),
                            endY = size.height * 0.95f,
                        ),
                        topLeft = Offset(size.width * 0.10f, size.height * 0.16f),
                        size = Size(size.width * 0.80f, size.height * 0.92f),
                    )
                    // The body. Opaque enough to read as a surface, translucent enough that the
                    // glass under it still shows the wash.
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.46f),
                                Color.White.copy(alpha = 0.20f),
                            ),
                        ),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                    // The specular highlight along the upper edge, which is what makes it read as
                    // liquid rather than as a rounded rectangle.
                    drawOval(
                        brush = Brush.radialGradient(
                            listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.30f),
                            radius = size.width * 0.44f,
                        ),
                        topLeft = Offset(size.width * 0.16f, size.height * 0.06f),
                        size = Size(size.width * 0.68f, size.height * 0.34f),
                    )
                },
        )
    }
}

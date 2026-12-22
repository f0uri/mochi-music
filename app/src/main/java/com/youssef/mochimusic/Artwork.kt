package com.youssef.mochimusic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiRoundedRectangle

/**
 * Cover art is drawn, not photographed: each item carries a seed and the same
 * seed always paints the same gradient. No bitmap assets ship with the app.
 */
internal fun artTop(seed: Int): Color = Color.hsv(
    hue = ((seed * 41) % 360).toFloat(),
    saturation = 0.46f,
    value = 0.58f,
)

internal fun artBottom(seed: Int): Color = Color.hsv(
    hue = (((seed * 41) + 26) % 360).toFloat(),
    saturation = 0.62f,
    value = 0.20f,
)

internal fun artBrush(seed: Int): Brush = Brush.linearGradient(listOf(artTop(seed), artBottom(seed)))

private val ArtGlyphs = listOf(
    "disc-3", "moon", "sparkles", "audio-lines", "compass", "radio", "mic", "volume-2", "cast",
)

internal fun artGlyph(seed: Int): String = ArtGlyphs[seed.mod(ArtGlyphs.size)]

@Composable
internal fun Artwork(
    seed: Int,
    modifier: Modifier = Modifier,
    radius: Dp = 18.dp,
    glyphSize: Dp = 46.dp,
    glyphAlpha: Float = 0.20f,
    children: @Composable BoxScope.() -> Unit = {},
) {
    Box(
        modifier
            .clip(MochiRoundedRectangle(radius))
            .background(artBrush(seed)),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(0f, 0f),
                        radius = 900f,
                    ),
                ),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)),
                    ),
                ),
        )
        MochiLucideIcon(
            name = artGlyph(seed),
            modifier = Modifier.align(Alignment.Center),
            tint = Color.White.copy(alpha = glyphAlpha),
            size = glyphSize,
        )
        children()
    }
}

/** Small circular thumbnail used in rows and the mini player. */
@Composable
internal fun ArtThumb(seed: Int, size: Dp = 40.dp, radius: Dp = 10.dp) {
    Box(Modifier.size(size).clip(MochiRoundedRectangle(radius)).background(artBrush(seed))) {
        MochiLucideIcon(
            name = artGlyph(seed),
            modifier = Modifier.align(Alignment.Center),
            tint = Color.White.copy(alpha = 0.28f),
            size = size * 0.42f,
        )
    }
}

@Composable
internal fun ArtistCircle(seed: Int, size: Dp = 40.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(artBrush(seed))) {
        MochiLucideIcon(
            name = "mic",
            modifier = Modifier.align(Alignment.Center),
            tint = Color.White.copy(alpha = 0.32f),
            size = size * 0.4f,
        )
    }
}

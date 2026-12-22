package com.youssef.mochimusic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiRoundedRectangle

/**
 * Cover art. Real art comes from the catalog and is drawn by Coil at the slot's
 * own size, so a 40dp thumbnail never decodes a 1000px cover. Underneath sits the
 * seeded gradient: it is what shows while a cover loads or when there is none, so
 * a slot never flashes empty.
 */
internal fun artTop(seed: Int): Color = Color.hsv(
    // Kotlin's mod is always non-negative; a plain % keeps the sign of the seed, and a negative
    // hue is refused by Color.hsv, which is a crash on any item whose seed happens to be negative.
    hue = (seed * 41).mod(360).toFloat(),
    // A missing cover is a quiet tone, not a colour block: low saturation and low value, so an
    // item without artwork reads as deliberate and the artwork that is there is the only thing
    // that looks loud.
    saturation = 0.16f,
    value = 0.34f,
)

internal fun artBottom(seed: Int): Color = Color.hsv(
    hue = ((seed * 41) + 26).mod(360).toFloat(),
    saturation = 0.20f,
    value = 0.17f,
)

internal fun artBrush(seed: Int): Brush = Brush.linearGradient(listOf(artTop(seed), artBottom(seed)))

private val ArtGlyphs = listOf(
    "disc-3", "moon", "sparkles", "audio-lines", "compass", "radio", "mic", "volume-2", "cast",
)

internal fun artGlyph(seed: Int): String = ArtGlyphs[seed.mod(ArtGlyphs.size)]


/**
 * Deezer serves one cover at several sizes. If the 1000px asset will not load (a slow or
 * filtered mobile network is the usual reason), the same cover at 500px usually will, and
 * 250px after that. The gradient underneath stays put, so a card never flashes empty while
 * this happens.
 */
private fun smallerCover(url: String): String? = when {
    url.contains("/1000x1000") -> url.replace("/1000x1000", "/500x500")
    url.contains("/500x500") -> url.replace("/500x500", "/250x250")
    else -> null
}

/**
 * What the image loader actually did, so a cover that will not draw can say why instead of
 * being argued about. Read by the device test; harmless in the shipped app.
 */
internal object CoverStats {
    var loaded: Int = 0
        private set
    var failed: Int = 0
        private set
    var lastError: String? = null
        private set

    fun recordLoaded(url: String) {
        loaded++
        android.util.Log.d("CoverStats", "loaded $url")
    }

    fun recordFailed(url: String, reason: String) {
        failed++
        lastError = reason
        android.util.Log.w("CoverStats", "failed $url : $reason")
    }

    override fun toString(): String = "loaded=$loaded failed=$failed lastError=$lastError"
}

@Composable
private fun CoverImage(url: String, modifier: Modifier) {
    var attempt by remember(url) { mutableStateOf(url) }
    AsyncImage(
        model = attempt,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
        onSuccess = { CoverStats.recordLoaded(attempt) },
        onError = {
            val reason = it.result.throwable.let { t -> t::class.java.simpleName + ": " + t.message }
            CoverStats.recordFailed(attempt, reason)
            val next = smallerCover(attempt)
            if (next != null) attempt = next
        },
    )
}

@Composable
internal fun Artwork(
    seed: Int,
    modifier: Modifier = Modifier,
    radius: Dp = 18.dp,
    glyphSize: Dp = 46.dp,
    glyphAlpha: Float = 0.20f,
    artUrl: String? = null,
    children: @Composable BoxScope.() -> Unit = {},
) {
    val brush = remember(seed) { artBrush(seed) }
    Box(
        modifier
            .clip(MochiRoundedRectangle(radius))
            .background(brush),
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
        MochiLucideIcon(
            name = artGlyph(seed),
            modifier = Modifier.align(Alignment.Center),
            tint = Color.White.copy(alpha = glyphAlpha),
            size = glyphSize,
        )
        if (artUrl != null) {
            CoverImage(artUrl, Modifier.fillMaxSize())
        }
        children()
    }
}

@Composable
internal fun ArtThumb(seed: Int, size: Dp = 40.dp, radius: Dp = 10.dp, artUrl: String? = null) {
    val brush = remember(seed) { artBrush(seed) }
    Box(Modifier.size(size).clip(MochiRoundedRectangle(radius)).background(brush)) {
        MochiLucideIcon(
            name = artGlyph(seed),
            modifier = Modifier.align(Alignment.Center),
            tint = Color.White.copy(alpha = 0.28f),
            size = size * 0.42f,
        )
        if (artUrl != null) {
            CoverImage(artUrl, Modifier.fillMaxSize())
        }
    }
}

@Composable
internal fun ArtistCircle(seed: Int, size: Dp = 40.dp, artUrl: String? = null) {
    val brush = remember(seed) { artBrush(seed) }
    Box(Modifier.size(size).clip(CircleShape).background(brush)) {
        MochiLucideIcon(
            name = "mic",
            modifier = Modifier.align(Alignment.Center),
            tint = Color.White.copy(alpha = 0.32f),
            size = size * 0.4f,
        )
        if (artUrl != null) {
            CoverImage(artUrl, Modifier.fillMaxSize())
        }
    }
}

/** A handle is Latin text inside a possibly right-to-left line: pin its direction. */
internal fun bidiHandle(handle: String): String = "\u202A@" + handle + "\u202C"

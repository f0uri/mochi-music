package com.youssef.mochimusic.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import coil3.compose.AsyncImage
import ui.feice.mochi.theme.MochiTheme

/**
 * A screen's own artwork for the wash.
 *
 * The wash used to have one source only: whatever the player is playing, falling back to the
 * first cover on Home. An album page or a genre page needs its own cover behind it while
 * nothing is playing, so a screen can lend its artwork for as long as it is on screen with
 * [WashArtSource]. The player still wins when something is playing, because then the wash is
 * about what the user is hearing, not about the page.
 */
internal object WashArt {
    var override: String? by mutableStateOf(null)
}

/** Lends [url] to the wash for as long as this screen is composed, then puts the old one back. */
@Composable
internal fun WashArtSource(url: String?) {
    DisposableEffect(url) {
        val previous = WashArt.override
        WashArt.override = url
        onDispose {
            if (WashArt.override == url) WashArt.override = previous
        }
    }
}

/**
 * The wash behind every screen: the artwork of whatever is playing, heavily blurred and then
 * dimmed, so the floating glass capsules have something to sit on.
 *
 * Glass over a flat field reads as a grey box, which is why this exists. Two rules it keeps:
 * the dim is strong enough that small type stays readable on top of it, and when there is no
 * artwork at all it degrades to a deliberate gradient from the theme rather than an empty
 * black field.
 *
 * It also publishes itself as a [Backdrop], so every [GlassCard] above it can frost the part of
 * this wash that sits behind it instead of drawing a flat pane.
 */
@Composable
internal fun ArtworkWash(
    artUrl: String?,
    modifier: Modifier = Modifier,
    dim: Float = 0.78f,
) {
    val scheme = MochiTheme.colorScheme
    val backdrop = remember { Backdrop(null, dim) }
    LaunchedEffect(artUrl) { backdrop.art = loadWashArt(artUrl) }
    DisposableEffect(backdrop) {
        Backdrops.push(backdrop)
        onDispose { Backdrops.remove(backdrop) }
    }
    Box(
        modifier
            .fillMaxSize()
            .background(scheme.background)
            .onGloballyPositioned {
                backdrop.bounds = Rect(it.positionInRoot(), it.size.toSize())
            },
    ) {
        if (artUrl != null) {
            AsyncImage(
                model = artUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(70.dp),
            )
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                scheme.primary.copy(alpha = 0.16f),
                                scheme.background,
                                scheme.background,
                            ),
                        ),
                    ),
            )
        }
        // The dim is what keeps the type readable; it is the same colour as the page, so the
        // wash reads as depth rather than as a coloured overlay.
        Box(Modifier.fillMaxSize().background(scheme.background.copy(alpha = dim)))
    }
}

package com.youssef.mochimusic.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import coil3.compose.AsyncImage
import ui.feice.mochi.theme.MochiTheme

private val WASH_BLUR = 24.dp
private const val WASH_SCALE = 1.18f

/**
 * tokens.md section 3: the wash image is blurred, then saturated, brightened and given a touch
 * of contrast. Compose has no filter chain, so the three colour steps become one 4x5 matrix,
 * applied in the sheet's order: saturation, then brightness, then contrast.
 */
private fun washMatrix(dark: Boolean): ColorMatrix {
    val saturation = if (dark) 1.95f else 1.45f
    val brightness = if (dark) 1.04f else 1.35f
    val contrast = if (dark) 1.04f else 1.0f
    val lr = 0.2126f
    val lg = 0.7152f
    val lb = 0.0722f
    val ir = (1f - saturation) * lr
    val ig = (1f - saturation) * lg
    val ib = (1f - saturation) * lb
    val sat = floatArrayOf(
        ir + saturation, ig, ib, 0f, 0f,
        ir, ig + saturation, ib, 0f, 0f,
        ir, ig, ib + saturation, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
    val gain = brightness * contrast
    // Contrast pivots on mid grey: out = in * c + 128 * (1 - c), then the brightness gain.
    val offset = 128f * (1f - contrast) * brightness
    val out = sat.copyOf()
    for (row in 0 until 3) {
        for (col in 0 until 4) out[row * 5 + col] = sat[row * 5 + col] * gain
        out[row * 5 + 4] = sat[row * 5 + 4] * gain + offset
    }
    return ColorMatrix(out)
}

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
 * The wash, drawn where it can actually be seen.
 *
 * The Mochi scaffolds paint an opaque page colour over everything behind them, so a wash that
 * sits outside a scaffold is never visible: that is why every screen read as a flat black or
 * white field with glass on it. Call this as the first thing inside a scaffold's content lambda
 * and the wash lands above the page colour and behind the cards.
 */
/**
 * The wash behind every screen: the artwork of whatever is playing, heavily blurred and then
 * veiled with the sheet's gradient, so the floating glass capsules have something to sit on.
 *
 * Glass over a flat field reads as a grey box, which is why this exists. Two rules it keeps:
 * the veil is strong enough that small type stays readable on top of it, and when there is no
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
    /**
     * The veil fades the artwork into the page towards the bottom. Now playing turns it off:
     * there the artwork is the content, and a veil at 50% of near-black over it made the
     * transport capsule read as a black bar instead of water over the cover. That screen lays
     * its own scrim only where the text needs one.
     */
    withVeil: Boolean = true,
) {
    val scheme = MochiTheme.colorScheme
    val veil = if (scheme.isDark) DarkVeil else LightVeil
    val saturation = if (scheme.isDark) DARK_GLASS_SATURATION else LIGHT_GLASS_SATURATION
    val backdrop = remember(veil, saturation, withVeil) { Backdrop(null, veil, saturation, withVeil) }
    LaunchedEffect(artUrl) {
        val loaded = loadWashArt(artUrl)
        backdrop.art = loaded?.first
        backdrop.pixels = loaded?.second
    }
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
                colorFilter = ColorFilter.colorMatrix(washMatrix(scheme.isDark)),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        // The sheet insets the wash image by -90px and scales it 1.18; a child
                        // cannot be laid out past its parent, so the scale carries that intent.
                        scaleX = WASH_SCALE
                        scaleY = WASH_SCALE
                    }
                    .blur(WASH_BLUR),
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
        // The sheet's veil, graded rather than flat: the artwork is strongest at the top and
        // fades into the page towards the bottom, so the wash reads as depth and the glass
        // above it has something to frost.
        if (withVeil) Box(Modifier.fillMaxSize().drawBehind { drawVeil(veil) })
        // tokens.md section 3, the bloom: base.py's `.bloom`, a radial white glow drawn over the
        // veil on every page (left/right -40, top -120, 460 high, 60% x 60% at 50%/40%, white at
        // .16 dark and .55 light, transparent at 70%). Without it the wash reads flat next to
        // the sheet's renders, which is why our pages looked slightly dead beside them.
        val bloomAlpha = if (scheme.isDark) 0.16f else 0.55f
        Box(
            Modifier
                .fillMaxWidth()
                .height(460.dp)
                .offset(y = (-120).dp)
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            0f to Color.White.copy(alpha = bloomAlpha),
                            0.7f to Color.Transparent,
                            1f to Color.Transparent,
                            center = Offset(size.width / 2f, size.height * 0.40f),
                            radius = size.height * 0.60f,
                        ),
                    )
                },
        )
    }
}

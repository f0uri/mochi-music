package com.youssef.mochimusic.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.youssef.mochimusic.ArtThumb
import com.youssef.mochimusic.Artwork
import com.youssef.mochimusic.MicroStyle
import com.youssef.mochimusic.PosterMetaStyle
import com.youssef.mochimusic.PosterTitleStyle
import com.youssef.mochimusic.TrackMetaStyle
import com.youssef.mochimusic.TrackTitleStyle
import com.youssef.mochimusic.artBrush
import com.youssef.mochimusic.artGlyph
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

internal data class PosterUi(
    val title: String,
    val meta: String,
    val seed: Int,
    val badge: String? = null,
    val artUrl: String? = null,
)

@Composable
internal fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        // tokens.md section 5: the label sits in a 12dp capsule with 6/11 padding.
        modifier = modifier.padding(horizontal = 11.dp, vertical = 6.dp),
        style = MicroStyle,
        color = MochiTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun PosterCard(
    poster: PosterUi,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val tap = rememberTap()
    val source = remember { MutableInteractionSource() }
    // The design draws a poster as a glass card with the art inset inside it, so the frost ring
    // around the cover is part of the card, not a gap.
    GlassCard(modifier, corner = 20.dp) {
        Column(
            Modifier
                .clickable(interactionSource = source, indication = null) {
                    tap.tap()
                    onClick()
                }
                .padding(start = 5.dp, top = 5.dp, end = 5.dp, bottom = 10.dp),
        ) {
        Artwork(
            seed = poster.seed,
            modifier = Modifier.fillMaxWidth().aspectRatio(0.82f),
            radius = 16.dp,
            glyphSize = 52.dp,
            artUrl = poster.artUrl,
        ) {
            if (poster.badge != null) {
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(9.dp)
                        .clip(MochiRoundedRectangle(6.dp))
                        .background(Color.White.copy(alpha = 0.20f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(poster.badge, style = MicroStyle, color = Color.White)
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            poster.title,
            modifier = Modifier.padding(horizontal = 4.dp),
            style = PosterTitleStyle,
            color = MochiTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(1.dp))
        Text(
            poster.meta,
            modifier = Modifier.padding(horizontal = 4.dp),
            style = PosterMetaStyle,
            color = MochiTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        }
    }
}

@Composable
internal fun PosterGrid(
    posters: List<PosterUi>,
    modifier: Modifier = Modifier,
    onClick: (PosterUi) -> Unit = {},
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        posters.chunked(2).forEach { pair ->
            key(pair.first().title) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                    pair.forEach { poster ->
                        key(poster.title) { PosterCard(poster, Modifier.weight(1f)) { onClick(poster) } }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** Compact recently-played tile: small art plus title, two per row. */
@Composable
internal fun RecentTile(
    title: String,
    seed: Int,
    modifier: Modifier = Modifier,
    artUrl: String? = null,
    onClick: () -> Unit = {},
) {
    val tap = rememberTap()
    val source = remember { MutableInteractionSource() }
    val scheme = MochiTheme.colorScheme
    Row(
        modifier
            .clip(MochiRoundedRectangle(16.dp))
            .background(scheme.surface.copy(alpha = if (scheme.isDark) 0.10f else 0.75f))
            .clickable(interactionSource = source, indication = null) {
                tap.tap()
                onClick()
            }
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtThumb(seed, size = 36.dp, radius = 10.dp, artUrl = artUrl)
        Spacer(Modifier.width(9.dp))
        Text(
            title,
            style = PosterTitleStyle,
            color = scheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun CategoryTile(
    name: String,
    seed: Int,
    color: Color,
    modifier: Modifier = Modifier,
    artUrl: String? = null,
    onClick: () -> Unit = {},
) {
    val tap = rememberTap()
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .aspectRatio(1.62f)
            .clip(MochiRoundedRectangle(18.dp))
            .background(color)
            // tokens.md section 5: the tile carries a 1px white hairline at .22.
            .border(1.dp, Color.White.copy(alpha = 0.22f), MochiRoundedRectangle(18.dp))
            .clickable(interactionSource = source, indication = null) {
                tap.tap()
                onClick()
            },
    ) {
        // A real catalog cover for this genre, dimmed so the label stays readable. No cover
        // means the drawn tile stays as it is, which is honest rather than a fake photo.
        if (artUrl != null) {
            AsyncImage(
                model = artUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.55f)),
                        ),
                    ),
            )
        }
        Text(
            name,
            style = PosterTitleStyle.copy(fontSize = PosterTitleStyle.fontSize * 1.15f),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.TopStart).padding(11.dp).fillMaxWidth(0.68f),
        )
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
                .size(34.dp)
                .clip(MochiRoundedRectangle(11.dp))
                .background(Color.White.copy(alpha = 0.16f))
                .border(1.dp, Color.White.copy(alpha = 0.18f), MochiRoundedRectangle(11.dp))
                .padding(4.dp),
        ) {
            MochiLucideIcon(
                name = artGlyph(seed),
                modifier = Modifier.align(Alignment.Center),
                tint = Color.White.copy(alpha = 0.55f),
                size = 22.dp,
            )
        }
    }
}

@Composable
internal fun TrackRow(
    title: String,
    artist: String,
    seed: Int,
    modifier: Modifier = Modifier,
    artUrl: String? = null,
    index: Int? = null,
    duration: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit = {},
) {
    val tap = rememberTap()
    val source = remember { MutableInteractionSource() }
    val scheme = MochiTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .clickable(interactionSource = source, indication = null) {
                tap.tap()
                onClick()
            }
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (index != null) {
            Text(
                index.toString(),
                style = PosterMetaStyle,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.width(18.dp),
            )
        }
        ArtThumb(seed, size = 38.dp, radius = 8.dp, artUrl = artUrl)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = TrackTitleStyle, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(1.dp))
            Text(
                // A row never shows a bare title: if the payload had no artist, say so.
                artist.ifBlank { stringResource(com.youssef.mochimusic.R.string.unknown_artist) },
                style = TrackMetaStyle,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (duration != null) {
            Spacer(Modifier.width(8.dp))
            Text(duration, style = PosterMetaStyle, color = scheme.onSurfaceVariant)
        }
        if (trailing != null) {
            Spacer(Modifier.width(6.dp))
            trailing()
        }
    }
}

/** Round icon control used across the player. */
@Composable
internal fun RoundIconButton(
    glyph: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    tint: Color = MochiTheme.colorScheme.onSurface,
    background: Color = Color.Transparent,
) {
    val tap = rememberTap()
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .clickable(interactionSource = source, indication = null) {
                tap.tap()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        MochiLucideIcon(name = glyph, tint = tint, size = iconSize)
    }
}

/** Large filled play/pause control. */
@Composable
internal fun PlayButton(
    playing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    loading: Boolean = false,
) {
    val tap = rememberTap()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scheme = MochiTheme.colorScheme
    Box(
        modifier
            .size(size)
            .graphicsLayer {
                // The touch shows immediately, before any work happens.
                val s = if (pressed) 0.94f else 1f
                scaleX = s
                scaleY = s
                alpha = if (loading) 0.5f else 1f
            }
            .shadow(14.dp, CircleShape)
            .clip(CircleShape)
            .background(scheme.onSurface)
            .clickable(interactionSource = source, indication = null) {
                tap.tap()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        MochiLucideIcon(
            name = if (playing) "pause" else "play",
            tint = scheme.background,
            size = size * 0.42f,
        )
    }
}

@Composable
internal fun QualityChip(text: String, modifier: Modifier = Modifier) {
    val scheme = MochiTheme.colorScheme
    Box(
        modifier
            .clip(MochiRoundedRectangle(6.dp))
            .background(scheme.onSurface.copy(alpha = 0.08f))
            .padding(horizontal = 6.dp, vertical = 3.dp),
    ) {
        Text(text, style = MicroStyle, color = scheme.onSurfaceVariant)
    }
}

/**
 * The one surface every floating element and card in the app is made of.
 *
 * It is glass, not a tinted box: it reads the wash painted behind it (see [Backdrop]) and
 * draws the part of the artwork sitting under its own rectangle, softened, under a translucent
 * pane. That is why it looks like a pane over the artwork instead of a grey rectangle: the
 * colour inside the card is the colour behind it.
 *
 * [tint] replaces the neutral pane with a brush, for the surfaces the design tints (the update
 * banner is green glass) while keeping the same frost, hairline and shadow.
 */
@Composable
internal fun GlassCard(
    modifier: Modifier = Modifier,
    corner: Dp = 20.dp,
    tint: Brush? = null,
    content: @Composable () -> Unit,
) {
    val scheme = MochiTheme.colorScheme
    val shape = MochiRoundedRectangle(corner)
    val backdrop = Backdrops.top
    // Read inside the draw block only, so scrolling invalidates the drawing and not the
    // composition: a card that samples the wash must follow it, cheaply.
    val at = remember { mutableStateOf(Offset.Zero) }
    val page = scheme.background
    val pane = if (scheme.isDark) {
        Color(0xFF1A1A22).copy(alpha = 0.46f)
    } else {
        Color.White.copy(alpha = 0.72f)
    }
    val edge = if (scheme.isDark) Color.White.copy(alpha = 0.17f) else Color.White
    val lift = if (scheme.isDark) Color.Black.copy(alpha = 0.42f) else Color(0xFF1E1E46).copy(alpha = 0.14f)
    Box(
        modifier
            .onGloballyPositioned { at.value = it.positionInRoot() }
            .shadow(
                elevation = if (scheme.isDark) 18.dp else 14.dp,
                shape = shape,
                clip = false,
                ambientColor = lift,
                spotColor = lift,
            )
            .clip(shape)
            .drawBehind {
                // What the wash shows at this spot, then the pane on top of it. The page colour
                // goes down first so the sample composites exactly as the wash does.
                drawRect(page)
                drawBackdrop(backdrop, at.value)
                // The same veil the wash put down, sampled at this card's height, so the colour
                // under the glass is the colour that is actually behind it.
                if (backdrop != null && backdrop.bounds.height > 0f) {
                    val t = ((at.value.y + size.height / 2f) - backdrop.bounds.top) / backdrop.bounds.height
                    drawRect(backdrop.veil.at(t))
                }
                if (tint != null) drawRect(tint) else drawRect(pane)
                // The hairline is what makes it read as a floating pane of glass rather than a
                // flat card: every capsule in the app carries the same one.
                drawLine(
                    color = if (scheme.isDark) Color.White.copy(alpha = 0.20f) else Color.White,
                    start = Offset(0f, 0.5.dp.toPx()),
                    end = Offset(size.width, 0.5.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .border(width = 1.dp, color = edge, shape = shape),
    ) {
        content()
    }
}

@Composable
internal fun Divider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(MochiTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
    )
}

@Composable
internal fun Fill() {
    Box(Modifier.fillMaxSize())
}

/**
 * The heart, with the response he asked for: it fills on the touch, pops, and settles.
 * The count tick lives with the caller, which owns the number.
 */
@Composable
internal fun LikeButton(
    liked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
) {
    val tap = rememberTap()
    val scheme = MochiTheme.colorScheme
    val scale = remember { androidx.compose.animation.core.Animatable(1f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Box(
        modifier
            .size(size + 8.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                tap.tap()
                onToggle()
                scope.launch {
                    scale.snapTo(1.35f)
                    scale.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.35f, stiffness = 900f))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        MochiLucideIcon(
            name = "heart",
            tint = if (liked) scheme.primary else scheme.onSurfaceVariant,
            size = size,
            modifier = Modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            },
        )
    }
}

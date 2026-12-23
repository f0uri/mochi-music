package com.youssef.mochimusic.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.youssef.mochimusic.ArtThumb
import com.youssef.mochimusic.Artwork
import com.youssef.mochimusic.microStyle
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
    val scheme = MochiTheme.colorScheme
    val shape = MochiRoundedRectangle(12.dp)
    // base.py .seclabel: a 12dp pill, 6/11 padding, on a tinted pane with a 1px edge. Light is a
    // white pane with a white edge and a soft drop; dark is a near-black pane with a faint edge.
    val fill = if (scheme.isDark) Color(0xFF1A1A22).copy(alpha = 0.46f) else Color.White.copy(alpha = 0.72f)
    val edge = if (scheme.isDark) Color.White.copy(alpha = 0.16f) else Color.White
    Box(
        modifier
            .then(
                if (scheme.isDark) Modifier
                else Modifier.shadow(
                    elevation = 6.dp,
                    shape = shape,
                    ambientColor = Color(0xFF1E1E46).copy(alpha = 0.08f),
                    spotColor = Color(0xFF1E1E46).copy(alpha = 0.08f),
                ),
            )
            .clip(shape)
            .background(fill)
            .border(1.dp, edge, shape)
            .padding(horizontal = 11.dp, vertical = 6.dp),
    ) {
        Text(
            text.uppercase(),
            style = microStyle(),
            color = scheme.onSurfaceVariant,
        )
    }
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
    //
    // He asked for the 0.9.0 card back, unchanged, and 0.9.0's card was opaque because GlassCard
    // used to paint the page colour first. That fill is gone for every other surface, so this card
    // asks for it back by name: same shape, same surface, same text placement as the build in his
    // hand. Nothing else in the app gets it.
    GlassCard(modifier, corner = 20.dp, opaque = true) {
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
                    Text(poster.badge, style = microStyle(), color = Color.White)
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
    // Glass, like everything else that sits on the wash. base.py draws no background here, but
    // his instruction is that the whole app is glass and only a surface with a reason is opaque;
    // a tile with nothing behind it was the last flat thing on Home.
    GlassCard(
        modifier.height(52.dp),
        corner = 16.dp,
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .clip(MochiRoundedRectangle(16.dp))
                .clickable(interactionSource = source, indication = null) {
                    tap.tap()
                    onClick()
                }
                .padding(horizontal = 8.dp),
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
            // tokens.md section 5: name 13/16 weight 700 white, max-width 70%.
            style = PosterTitleStyle.copy(
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.TopStart).padding(11.dp).fillMaxWidth(0.70f),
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
            // Horizontal padding, because the row is drawn inside a card: without it the track
            // number sits on the card's own edge and, in Arabic, past it.
            .padding(horizontal = 12.dp, vertical = 7.dp),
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
    loading: Boolean = false,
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
        if (loading) {
            // The tap registered and work is happening: show that instead of a glyph that would
            // look as if nothing was pressed.
            WorkingRing(size = iconSize, color = tint)
        } else {
            MochiLucideIcon(name = glyph, tint = tint, size = iconSize)
        }
    }
}

/**
 * A turning arc, drawn by hand because this app has no material3 to borrow one from.
 * It says "the tap landed and work is happening" while the audio is being fetched.
 */
@Composable
private fun WorkingRing(size: Dp, color: Color, stroke: Dp = 2.dp) {
    var angle by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { }
            angle = (angle + 7f) % 360f
        }
    }
    Canvas(Modifier.size(size)) {
        val w = stroke.toPx()
        drawArc(
            color = color,
            startAngle = angle,
            sweepAngle = 280f,
            useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(w / 2f, w / 2f),
            size = androidx.compose.ui.geometry.Size(this.size.width - w, this.size.height - w),
            style = Stroke(width = w, cap = StrokeCap.Round),
        )
    }
}

/** Large filled play/pause control. */
@Composable
internal fun PlayButton(
    playing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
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
            // base.py .play is a solid accent fill, and on now playing it was the one opaque
            // circle left on a screen of glass. He asked for it in the family, so it is a glass
            // pane now and the accent moves to the glyph: the blue is still the thing you press,
            // it is just no longer a plastic button sitting on a water surface.
            .clip(CircleShape)
            // The rendered accent is measured at #0091FF dark / #0088FF light, not the sheet's
            // #0A84FF / #007AFF, and it is the system-generated primary. Using the sheet constant
            // here alone would put two blues side by side, so the button stays with the app's one
            // accent until the accent itself is pinned. See PARITY.md, "The accent".
            .clickable(interactionSource = source, indication = null) {
                tap.tap()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        GlassCard(
            Modifier.fillMaxSize(),
            corner = size / 2,
            // A glass circle inside a glass capsule disappeared in the light theme: white pane
            // on white pane, with only the glyph showing. The accent tint gives the control an
            // edge of its own without turning it back into a solid disc.
            tint = Brush.verticalGradient(
                listOf(
                    scheme.primary.copy(alpha = 0.22f),
                    scheme.primary.copy(alpha = 0.12f),
                ),
            ),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (loading) {
                    // Dimming alone read as a disabled button rather than a working one. The
                    // ring says the tap landed and something is happening.
                    WorkingRing(size = size * 0.78f, color = scheme.primary.copy(alpha = 0.9f))
                }
                MochiLucideIcon(
                    name = if (playing) "pause" else "play",
                    tint = scheme.primary,
                    size = size * 0.42f,
                )
            }
        }
    }
}

/**
 * The app's switch.
 *
 * The design library's switch draws in its own green, which made it the only control in the app
 * that was not the accent. This is the same shape with the app's colour: the track fills with
 * the accent when it is on, the knob is white, and the travel is a short spring so the tap is
 * felt rather than seen popping.
 */
@Composable
internal fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MochiTheme.colorScheme
    val travel by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 160),
        label = "switch",
    )
    Box(
        modifier
            .size(width = 46.dp, height = 28.dp)
            .clip(CircleShape)
            .background(
                if (checked) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.26f),
            )
            .clickable { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .padding(start = travel)
                .size(24.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

@Composable
internal fun QualityChip(text: String, modifier: Modifier = Modifier) {
    val scheme = MochiTheme.colorScheme
    // base.py .chip: 24 high, radius 12, 0/10 padding, 9/600 at .9 letter-spacing, no fill.
    Box(
        modifier
            .height(24.dp)
            .clip(MochiRoundedRectangle(12.dp))
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text.uppercase(),
            style = microStyle().copy(fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.SemiBold),
            color = scheme.onSurfaceVariant,
        )
    }
}

/**
 * A bar icon on glass.
 *
 * The library's MochiBarIconButton draws a flat grey disc, which made the two controls at the top
 * of Home the only non-glass things on the screen. This is the same circle in our shell: pane,
 * rim, highlight, and the tap that every other control in the app makes.
 */
@Composable
internal fun GlassIconButton(
    glyph: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    iconSize: Dp = 18.dp,
    tint: Color? = null,
) {
    val tap = rememberTap()
    val scheme = MochiTheme.colorScheme
    GlassCard(
        modifier.size(size).clickable {
            tap.open()
            onClick()
        },
        corner = size / 2,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            MochiLucideIcon(glyph, tint = tint ?: scheme.onSurface, size = iconSize)
        }
    }
}

/**
 * The sheet's back control: a 36dp glass circle at radius 18 with a 20dp chevron, on the leading
 * edge. Every page that can go back draws this one, so the control never changes sides or size
 * between screens. tokens.md section 10: the chevron mirrors in RTL.
 */
@Composable
internal fun BackCircle(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tap = rememberTap()
    val scheme = MochiTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(modifier.scale(scaleX = if (rtl) -1f else 1f, scaleY = 1f)) {
        GlassCard(
            Modifier.size(36.dp).clickable {
                tap.open()
                onClick()
            },
            corner = 18.dp,
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                MochiLucideIcon("chevron-left", tint = scheme.onSurface, size = 20.dp)
            }
        }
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
    /**
     * Paint the page colour underneath, as every card did before tonight. The album card is the
     * one surface that keeps it: he asked for that card to stay exactly as it is in 0.9.0, and in
     * 0.9.0 it was opaque. Every other surface lets what is behind it through.
     */
    opaque: Boolean = false,
    content: @Composable () -> Unit,
) {
    val scheme = MochiTheme.colorScheme
    val shape = MochiRoundedRectangle(corner)
    val backdrop = Backdrops.top
    // Read inside the draw block only, so scrolling invalidates the drawing and not the
    // composition: a card that samples the wash must follow it, cheaply.
    val at = remember { mutableStateOf(Offset.Zero) }
    // The measured glass is a 6% white tint over the backdrop, not a dark pane: at 46% of a
    // near-black the dark surfaces read as solid black cards sitting on the artwork instead of
    // water over it. The rim carries the edge; the tint only lifts the surface.
    val pane = if (scheme.isDark) {
        Color.White.copy(alpha = 0.06f)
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
                if (opaque) drawRect(scheme.background)
                // No opaque fill first. This used to start with drawRect(page), which meant
                // nothing behind the card was visible through it, ever: every "glass" surface in
                // the app was a painted rectangle with a picture of the wash on it. That is the
                // whole of why he keeps saying it is not glass. What is behind the card now shows
                // through, and the sample, the veil, the pane and the rim do the work they were
                // meant to do. A surface that becomes unreadable gets a stronger pane or a
                // stronger veil, never the fill back.
                drawBackdrop(backdrop, at.value, size)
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

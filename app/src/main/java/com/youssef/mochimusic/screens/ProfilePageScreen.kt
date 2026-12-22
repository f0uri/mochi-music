package com.youssef.mochimusic.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.youssef.mochimusic.BigTitleStyle
import com.youssef.mochimusic.MicroStyle
import com.youssef.mochimusic.PosterMetaStyle
import com.youssef.mochimusic.PosterTitleStyle
import com.youssef.mochimusic.R
import com.youssef.mochimusic.Track
import com.youssef.mochimusic.artBrush
import com.youssef.mochimusic.artGlyph
import com.youssef.mochimusic.components.GlassCard
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

internal data class ProfileUi(
    val displayName: String,
    val handle: String,
    val photoUrl: String? = null,
    val coverUrl: String? = null,
    val birthDate: String = "",
    val playlists: Int = 0,
    val liked: Int = 0,
    val followers: Long = 0,
    val downloaded: Int = 0,
    /**
     * Whether this account is verified. Decided by the signed-in account, never by the handle:
     * the old `handle == "f0uri"` check verified everyone, because everyone was given that handle.
     */
    val verified: Boolean = false,
)

private enum class ProfileTab { Published, Liked, Reposted }

/**
 * The profile page, reached from the account sheet.
 *
 * Geometry follows the approved direction exactly: a 2.55:1 cover, a 92dp photo centred on its
 * lower edge with half of it over the cover, the display name anchored 6px above that edge and
 * growing upward so a two-line name extends into the cover, and the handle 5px below it.
 */
@Composable
internal fun ProfilePageScreen(
    profile: ProfileUi,
    likedTracks: List<Track>,
    onClose: () -> Unit,
    onPlay: (Track, List<Track>, String) -> Unit,
    onToggleLike: (String) -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tap = rememberTap()
    val scheme = MochiTheme.colorScheme
    var tab by remember { mutableStateOf(ProfileTab.Liked) }
    val likedLabel = stringResource(R.string.profile_tab_liked)

    // The page owns its own background: it is drawn over whatever was on screen, and a
    // transparent page over Home reads as two screens at once.
    Box(modifier.fillMaxSize()) {
    com.youssef.mochimusic.components.ArtworkWash(artUrl = profile.coverUrl)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        val photoSize = 92.dp
        val textStart = 16.dp + photoSize + 14.dp
        Box(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().aspectRatio(2.55f)) {
                if (profile.coverUrl != null) {
                    AsyncImage(
                        model = profile.coverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(artBrush(7).let { scheme.primary.copy(alpha = 0.55f) }, scheme.background))))
                }
                // A scrim along the bottom of the cover, so the name is legible whatever the
                // photograph is and whichever theme is on. Without it a dark name on a dark
                // cover disappears, which is exactly what the dark render showed.
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.42f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.62f),
                            ),
                        ),
                )
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.28f))
                        .testTag("profile_close")
                        .clickable { tap.open(); onClose() },
                    contentAlignment = Alignment.Center,
                ) {
                    MochiLucideIcon("chevron-down", tint = Color.White, size = 18.dp)
                }

                // The name's baseline sits a few pixels above the cover's edge, and it grows
                // upward when it wraps, so the header reads as part of the artwork.
                Row(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = textStart, end = 16.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        profile.displayName,
                        style = BigTitleStyle.copy(
                            shadow = androidx.compose.ui.graphics.Shadow(
                                color = Color.Black.copy(alpha = 0.45f),
                                offset = androidx.compose.ui.geometry.Offset(0f, 1.5f),
                                blurRadius = 8f,
                            ),
                        ),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = if (profile.verified) 4.dp else 0.dp),
                    )
                    if (profile.verified) {
                        // Instagram's badge, at the size and alignment the check has always had:
                        // after the name in English, on the other side of it in Arabic.
                        com.youssef.mochimusic.components.VerifiedBadge(size = 17.dp)
                    }
                }
            }

            // The photo, on the leading side, centred on the edge: half above, half below.
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp)
                    .offset(y = photoSize / 2)
                    .size(photoSize)
                    .clip(CircleShape)
                    .background(artBrush(profile.handle.hashCode() and 0x7fffffff))
                    .border(2.dp, scheme.background, CircleShape)
                    .clickable { tap.open(); onEdit() },
                contentAlignment = Alignment.Center,
            ) {
                if (profile.photoUrl != null) {
                    AsyncImage(
                        model = profile.photoUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    MochiLucideIcon(artGlyph(profile.handle.hashCode()), tint = Color.White.copy(alpha = 0.5f), size = 34.dp)
                }
            }
        }

        // The handle starts just below the edge, on the page colour, beside the photo.
        Row(
            Modifier.fillMaxWidth().padding(start = textStart, end = 16.dp, top = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                com.youssef.mochimusic.bidiHandle(profile.handle),
                style = PosterMetaStyle,
                color = scheme.onSurfaceVariant,
            )
        }
        // Clear the lower half of the photo before the numbers start.
        Spacer(Modifier.height(photoSize / 2))

        Spacer(Modifier.height(14.dp))
        StatsRow(profile)
        Spacer(Modifier.height(14.dp))

        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassCard(Modifier.weight(1f), corner = 20.dp) {
                Row(
                    Modifier.fillMaxWidth().clickable { tap.tap(); onEdit() }.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MochiLucideIcon("pencil", tint = scheme.onSurface, size = 15.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(stringResource(R.string.profile_edit), style = PosterTitleStyle, color = scheme.onSurface)
                }
            }
            GlassCard(Modifier.weight(1f), corner = 20.dp) {
                Row(
                    Modifier.fillMaxWidth().clickable { tap.tap(); onShare() }.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MochiLucideIcon("share", tint = scheme.onSurface, size = 15.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(stringResource(R.string.profile_share), style = PosterTitleStyle, color = scheme.onSurface)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TabChip(stringResource(R.string.profile_tab_published), tab == ProfileTab.Published, "tab_published", Modifier.weight(1f)) {
                tap.tick(); tab = ProfileTab.Published
            }
            TabChip(stringResource(R.string.profile_tab_liked), tab == ProfileTab.Liked, "tab_liked", Modifier.weight(1f)) {
                tap.tick(); tab = ProfileTab.Liked
            }
            TabChip(stringResource(R.string.profile_tab_reposted), tab == ProfileTab.Reposted, "tab_reposted", Modifier.weight(1f)) {
                tap.tick(); tab = ProfileTab.Reposted
            }
        }

        Spacer(Modifier.height(14.dp))
        var reposted by remember { mutableStateOf(setOf<String>()) }
        var saved by remember { mutableStateOf(setOf<String>()) }
        when (tab) {
            ProfileTab.Published -> EmptyTab(
                text = stringResource(R.string.profile_empty_published),
                action = stringResource(R.string.profile_publish_song),
                onAction = { tap.tap() },
            )
            ProfileTab.Reposted -> EmptyTab(text = stringResource(R.string.profile_empty_reposted), action = null, onAction = {})
            ProfileTab.Liked -> {
                if (likedTracks.isEmpty()) {
                    EmptyTab(text = stringResource(R.string.profile_empty_liked), action = null, onAction = {})
                } else {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        likedTracks.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                pair.forEach { track ->
                                    ProfileCard(
                                        track = track,
                                        liked = true,
                                        reposted = track.id in reposted,
                                        saved = track.id in saved,
                                        onLike = { tap.tap(); onToggleLike(track.id) },
                                        onRepost = { tap.tap(); reposted = reposted.toggle(track.id) },
                                        onSave = { tap.tap(); saved = saved.toggle(track.id) },
                                        modifier = Modifier.weight(1f),
                                        onClick = { tap.tap(); onPlay(track, likedTracks, likedLabel) },
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(40.dp))
    }
    }
}

@Composable
private fun StatsRow(profile: ProfileUi) {
    val scheme = MochiTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        Stat(abbreviate(profile.playlists.toLong()), stringResource(R.string.profile_stat_playlists), scheme.onSurface, scheme.onSurfaceVariant)
        Stat(abbreviate(profile.liked.toLong()), stringResource(R.string.profile_stat_liked), scheme.onSurface, scheme.onSurfaceVariant)
        Stat(abbreviate(profile.followers), stringResource(R.string.profile_stat_followers), scheme.onSurface, scheme.onSurfaceVariant)
        Stat(abbreviate(profile.downloaded.toLong()), stringResource(R.string.profile_stat_downloaded), scheme.onSurface, scheme.onSurfaceVariant)
    }
}

@Composable
private fun Stat(value: String, label: String, valueColor: Color, labelColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = BigTitleStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            color = valueColor,
            // Tabular figures so 0 and 1.2M take the same width and nothing shifts.
            modifier = Modifier.width(52.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(label, style = MicroStyle, color = labelColor)
    }
}

/** 1.2K / 1.2M in English, 1.2 ألف / 1.2 مليون in Arabic. */
@Composable
private fun abbreviate(value: Long): String = when {
    value >= 1_000_000 -> "%.1f".format(value / 1_000_000.0) + "M"
    value >= 1_000 -> "%.1f".format(value / 1_000.0) + "K"
    else -> value.toString()
}

@Composable
private fun TabChip(
    label: String,
    selected: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MochiTheme.colorScheme
    GlassCard(modifier, corner = 18.dp) {
        Box(
            Modifier
                .fillMaxWidth()
                .testTag(tag)
                .clickable(onClick = onClick)
                .background(if (selected) scheme.primary.copy(alpha = 0.16f) else Color.Transparent)
                .padding(vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                style = PosterTitleStyle,
                color = if (selected) scheme.primary else scheme.onSurfaceVariant,
            )
        }
    }
}

private fun Set<String>.toggle(id: String): Set<String> =
    if (id in this) this - id else this + id

/**
 * One item in the grid: the cover with its two marks, then title and artist, then the menu.
 *
 * The heart sits top-trailing and the repost mark top-leading, both on the cover, both small
 * enough not to cover the artwork. The 24dp capsule opens Like / Repost / Save as one glass
 * card with a check on whatever is already true, and a reposted item says who reposted it
 * underneath, because a mark with no name is a rumour.
 */
@Composable
private fun ProfileCard(
    track: Track,
    liked: Boolean,
    reposted: Boolean,
    saved: Boolean,
    onLike: () -> Unit,
    onRepost: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MochiTheme.colorScheme
    val tap = rememberTap()
    var menuOpen by remember { mutableStateOf(false) }
    Column(modifier) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.75f).clip(MochiRoundedRectangle(16.dp)).background(artBrush(track.artSeed)).clickable(onClick = onClick)) {
            if (track.artUrl != null) {
                AsyncImage(
                    model = track.artUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.28f)),
            ) {
                com.youssef.mochimusic.components.LikeButton(liked = liked, onToggle = onLike, size = 15.dp)
            }
            if (reposted) {
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.28f))
                        .padding(3.dp),
                ) {
                    RepostMark(tint = Color.White, size = 12.dp)
                }
            }

            // The menu: one 24dp capsule, three rows, a check on whatever is already true.
            Box(Modifier.align(Alignment.BottomEnd).padding(4.dp)) {
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.28f))
                        .clickable { tap.tap(); menuOpen = !menuOpen }
                        .testTag("poster_menu"),
                    contentAlignment = Alignment.Center,
                ) {
                    CapsuleDots(tint = Color.White)
                }
            }
            if (menuOpen) {
                GlassCard(Modifier.align(Alignment.BottomEnd).padding(bottom = 32.dp, end = 4.dp), corner = 16.dp) {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        MenuRow(stringResource(R.string.menu_like), checked = liked) { tap.tap(); onLike(); menuOpen = false }
                        MenuRow(stringResource(R.string.menu_repost), checked = reposted) { tap.tap(); onRepost(); menuOpen = false }
                        MenuRow(stringResource(R.string.menu_save), checked = saved) { tap.tap(); onSave(); menuOpen = false }
                    }
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(track.title, style = PosterTitleStyle, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(track.artist, style = PosterMetaStyle, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (reposted) {
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                RepostMark(tint = scheme.primary, size = 11.dp)
                Text(
                    stringResource(R.string.profile_reposted_by),
                    style = MicroStyle,
                    color = scheme.primary,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}

/** One row of the item menu: label, and a check when the item is already in that state. */
@Composable
private fun MenuRow(label: String, checked: Boolean, onClick: () -> Unit) {
    val scheme = MochiTheme.colorScheme
    Row(
        Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = PosterTitleStyle, color = scheme.onSurface, modifier = Modifier.width(78.dp))
        if (checked) {
            CheckMark(tint = scheme.primary, size = 13.dp)
        }
    }
}

@Composable
private fun EmptyTab(text: String, action: String?, onAction: () -> Unit) {
    val scheme = MochiTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth()) {
            Text(
                text,
                style = PosterMetaStyle,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        if (action != null) {
            Spacer(Modifier.height(12.dp))
            GlassCard(corner = 18.dp) {
                Box(Modifier.clickable(onClick = onAction).padding(horizontal = 16.dp, vertical = 9.dp)) {
                    Text(action, style = PosterTitleStyle, color = scheme.primary)
                }
            }
        }
    }
}

/**
 * The marks are drawn rather than looked up by name: a name the icon set does not have is a
 * crash on his phone, and a dot, a check and a repost arrow are three shapes.
 */
@Composable
private fun CapsuleDots(tint: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(13.dp)) {
        val r = size.minDimension / 12f
        val cy = size.height / 2f
        listOf(0.24f, 0.5f, 0.76f).forEach { fx ->
            drawCircle(tint, radius = r, center = androidx.compose.ui.geometry.Offset(size.width * fx, cy))
        }
    }
}

@Composable
private fun CheckMark(tint: Color, size: androidx.compose.ui.unit.Dp) {
    androidx.compose.foundation.Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.18f, h * 0.54f)
            lineTo(w * 0.42f, h * 0.78f)
            lineTo(w * 0.84f, h * 0.24f)
        }
        drawPath(
            path,
            tint,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = w * 0.16f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
            ),
        )
    }
}

/** Two arrows chasing each other: the repost mark. */
@Composable
private fun RepostMark(tint: Color, size: androidx.compose.ui.unit.Dp) {
    androidx.compose.foundation.Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
            width = w * 0.13f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
        drawArc(
            color = tint,
            startAngle = 40f,
            sweepAngle = 250f,
            useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(w * 0.18f, h * 0.18f),
            size = androidx.compose.ui.geometry.Size(w * 0.64f, h * 0.64f),
            style = stroke,
        )
        val head = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.58f, h * 0.10f)
            lineTo(w * 0.86f, h * 0.26f)
            lineTo(w * 0.56f, h * 0.38f)
            close()
        }
        drawPath(head, tint)
    }
}

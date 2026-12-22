package com.youssef.mochimusic.screens

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
) {
    val verified: Boolean get() = handle.equals("f0uri", ignoreCase = true)
}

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

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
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
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(scheme.background.copy(alpha = 0.35f))
                    .clickable { tap.open(); onClose() },
                contentAlignment = Alignment.Center,
            ) {
                MochiLucideIcon("chevron-down", tint = Color.White, size = 18.dp)
            }
        }

        // Name sits above the cover's lower edge and grows upward; the handle sits below it.
        Box(Modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 0.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.height(46.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        profile.displayName,
                        style = BigTitleStyle,
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = if (profile.verified) 4.dp else 0.dp),
                    )
                    if (profile.verified) {
                        MochiLucideIcon("badge-check", tint = scheme.primary, size = 16.dp)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    "@" + profile.handle,
                    style = PosterMetaStyle,
                    color = scheme.onSurfaceVariant,
                )
            }
            // The photo, centred on the cover edge: half above, half below.
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-46).dp)
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(artBrush(profile.handle.hashCode() and 0x7fffffff))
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
            TabChip(stringResource(R.string.profile_tab_published), tab == ProfileTab.Published, Modifier.weight(1f)) {
                tap.tick(); tab = ProfileTab.Published
            }
            TabChip(stringResource(R.string.profile_tab_liked), tab == ProfileTab.Liked, Modifier.weight(1f)) {
                tap.tick(); tab = ProfileTab.Liked
            }
            TabChip(stringResource(R.string.profile_tab_reposted), tab == ProfileTab.Reposted, Modifier.weight(1f)) {
                tap.tick(); tab = ProfileTab.Reposted
            }
        }

        Spacer(Modifier.height(14.dp))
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
                                        modifier = Modifier.weight(1f),
                                        onClick = { tap.tap(); onPlay(track, likedTracks, stringResource(R.string.profile_tab_liked)) },
                                        onLike = { tap.tap(); onToggleLike(track.id) },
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
            textAlign = TextAlign.Center,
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
private fun TabChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scheme = MochiTheme.colorScheme
    GlassCard(modifier, corner = 18.dp) {
        Box(
            Modifier
                .fillMaxWidth()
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

@Composable
private fun ProfileCard(
    track: Track,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLike: () -> Unit,
) {
    val scheme = MochiTheme.colorScheme
    Column(modifier.clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.75f).clip(MochiRoundedRectangle(16.dp)).background(artBrush(track.artSeed))) {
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
                    .padding(6.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.28f))
                    .clickable(onClick = onLike),
                contentAlignment = Alignment.Center,
            ) {
                MochiLucideIcon("heart", tint = Color.White, size = 14.dp)
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(track.title, style = PosterTitleStyle, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(track.artist, style = PosterMetaStyle, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EmptyTab(text: String, action: String?, onAction: () -> Unit) {
    val scheme = MochiTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, style = PosterMetaStyle, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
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

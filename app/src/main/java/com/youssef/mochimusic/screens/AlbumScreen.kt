package com.youssef.mochimusic.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.Artwork
import com.youssef.mochimusic.CatalogMap
import com.youssef.mochimusic.R
import com.youssef.mochimusic.Track
import com.youssef.mochimusic.components.Divider
import com.youssef.mochimusic.components.GlassCard
import com.youssef.mochimusic.components.PlayButton
import com.youssef.mochimusic.components.RetryCard
import com.youssef.mochimusic.components.SectionLabel
import com.youssef.mochimusic.components.SkeletonGrid
import com.youssef.mochimusic.components.TrackRow
import com.youssef.mochimusic.components.WashArtSource
import com.youssef.mochimusic.data.AlbumPageData
import com.youssef.mochimusic.data.Loadable
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

/** The album page's artwork size and corner, from the sheet's artwork treatment. */
private val CoverSize = 196.dp
private val CoverCorner = 26.dp

/**
 * The album page: the cover, the album's name and meta, one play control, and the track list.
 *
 * Tapping an album used to play it and open the player, which skipped the page the design
 * draws. Everything here is a part the sheet already has: the page title and subtitle tokens,
 * the player's artwork radius and shadow, the player's own play control, the queue's numbered
 * rows inside the same glass panel, and the section label. Nothing was added to the sheet.
 */
@Composable
internal fun AlbumScreen(
    state: Loadable<AlbumPageData>,
    title: String = "",
    playing: Boolean,
    onPlayAll: (List<Track>, String) -> Unit,
    onPlay: (Track, List<Track>, String) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    bottomInset: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val tap = rememberTap()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scheme = MochiTheme.colorScheme
    val page = (state as? Loadable.Ready)?.value
    // The caller knows the album's name before the page is read, so the title stands while the
    // page loads and after a failed read, which is when the page would otherwise have no name.
    // The page's own title wins as soon as it arrives.
    val pageTitle = page?.title?.takeIf { it.isNotBlank() } ?: title
    // The page lends its cover to the wash for as long as it is on screen: while nothing is
    // playing, the wash behind the glass is this album, not the last thing played.
    WashArtSource(page?.artUrl)
    val meta = if (page == null) {
        ""
    } else {
        val songs = pluralStringResource(R.plurals.songs_count, page.tracks.size, page.tracks.size)
        listOf(page.artist, page.year, songs)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
    }
    val lift = if (scheme.isDark) Color.Black.copy(alpha = 0.42f) else Color(0xFF1E1E46).copy(alpha = 0.14f)

        Column(modifier.fillMaxSize()) {
        MochiLargeTitleScaffold(
            // The scaffold's own background is opaque, which hid the wash on every screen. A
            // transparent one lets the app-level wash show through, under the title too.
            background = Color.Transparent,
            title = pageTitle,
            subtitle = meta,
            contentSpacing = 10.dp,
            actions = {
                MochiBarIconButton(onClick = {
                    tap.open()
                    onBack()
                }) {
                    // tokens.md section 10: chevrons mirror in RTL, so back points at the
                    // leading edge, which is the right-hand side in Arabic.
                    MochiLucideIcon(
                        "chevron-left",
                        modifier = Modifier.scale(scaleX = if (rtl) -1f else 1f, scaleY = 1f),
                    )
                }
            },
        ) {
            when (state) {
                is Loadable.Loading -> {
                    Spacer(Modifier.height(16.dp))
                    SkeletonGrid(rows = 2)
                }

                is Loadable.Failed -> {
                    Spacer(Modifier.height(14.dp))
                    RetryCard(onRetry = onRetry)
                }

                is Loadable.Ready -> {
                    val album = state.value
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Artwork(
                            seed = album.artSeed,
                            modifier = Modifier
                                .size(CoverSize)
                                .shadow(
                                    elevation = if (scheme.isDark) 18.dp else 14.dp,
                                    shape = MochiRoundedRectangle(CoverCorner),
                                    clip = false,
                                    ambientColor = lift,
                                    spotColor = lift,
                                ),
                            radius = CoverCorner,
                            glyphSize = 52.dp,
                            artUrl = album.artUrl,
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        PlayButton(
                            playing = playing,
                            onClick = { onPlayAll(album.tracks, album.title) },
                            size = 56.dp,
                        )
                    }

                    if (album.tracks.isNotEmpty()) {
                        Spacer(Modifier.height(18.dp))
                        SectionLabel(stringResource(R.string.section_songs))
                        Spacer(Modifier.height(10.dp))
                        GlassCard(Modifier.fillMaxWidth(), corner = 22.dp) {
                            Column(
                                Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(0.dp),
                            ) {
                                album.tracks.forEachIndexed { position, track ->
                                    if (position > 0) Divider(Modifier.padding(start = 60.dp))
                                    TrackRow(
                                        title = track.title,
                                        artist = track.artist,
                                        seed = track.artSeed,
                                        artUrl = track.artUrl,
                                        index = position + 1,
                                        duration = CatalogMap.fmt(track.durationMs),
                                        onClick = { onPlay(track, album.tracks, album.title) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(bottomInset))
        }
    }
}
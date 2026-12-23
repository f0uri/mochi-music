package com.youssef.mochimusic.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.ArtistCircle
import com.youssef.mochimusic.ArtistUi
import com.youssef.mochimusic.BigTitleStyle
import com.youssef.mochimusic.CatalogMap
import com.youssef.mochimusic.R
import com.youssef.mochimusic.Track
import com.youssef.mochimusic.components.WashArtSource
import com.youssef.mochimusic.TrackMetaStyle
import com.youssef.mochimusic.components.PosterGrid
import com.youssef.mochimusic.components.PosterUi
import com.youssef.mochimusic.components.RetryCard
import com.youssef.mochimusic.components.SectionLabel
import com.youssef.mochimusic.components.SkeletonGrid
import com.youssef.mochimusic.components.TrackRow
import com.youssef.mochimusic.data.ArtistPageData
import com.youssef.mochimusic.data.Loadable
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

/**
 * The artist page: photo, name, top tracks, albums.
 *
 * Search that can find an artist but cannot open them dead-ends, which is why this exists.
 */
@Composable
internal fun ArtistScreen(
    artist: ArtistUi,
    state: Loadable<ArtistPageData>,
    onPlay: (Track, List<Track>, String) -> Unit,
    onOpenAlbum: (String, String) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    bottomInset: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    // tokens.md section 3: the screen's background is the current artwork, and the sheet draws
    // the artist page over the artist's own photo. Without a source this page fell back to the
    // playing track or the gradient.
    WashArtSource(artist.pictureUrl)
    val tap = rememberTap()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scheme = MochiTheme.colorScheme

    Column(modifier.fillMaxSize()) {
        MochiLargeTitleScaffold(
            // The scaffold's own background is opaque, which hid the wash on every screen. A
            // transparent one lets the app-level wash show through, under the title too.
            background = Color.Transparent,
            title = artist.name,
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
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                ArtistCircle(artist.artSeed, size = 64.dp, artUrl = artist.pictureUrl)
                Spacer(Modifier.height(0.dp))
                Column(Modifier.padding(start = 12.dp)) {
                    Text(
                        artist.name,
                        style = BigTitleStyle,
                        color = scheme.onSurface,
                    )
                    Text(
                        stringResource(R.string.library_artist),
                        style = TrackMetaStyle,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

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
                    val page = state.value
                    Spacer(Modifier.height(18.dp))
                    SectionLabel(stringResource(R.string.artist_top_tracks))
                    if (page.topTracks.isEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.artist_no_tracks),
                            style = TrackMetaStyle,
                            color = scheme.onSurfaceVariant,
                        )
                    } else {
                        Spacer(Modifier.height(2.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            page.topTracks.forEach { track ->
                                TrackRow(
                                    title = track.title,
                                    artist = track.artist,
                                    seed = track.artSeed,
                                    artUrl = track.artUrl,
                                    duration = CatalogMap.fmt(track.durationMs),
                                    onClick = { onPlay(track, page.topTracks, artist.name) },
                                )
                            }
                        }
                    }

                    if (page.albums.isNotEmpty()) {
                        Spacer(Modifier.height(18.dp))
                        SectionLabel(stringResource(R.string.artist_albums))
                        Spacer(Modifier.height(10.dp))
                        PosterGrid(
                            page.albums.map {
                                PosterUi(it.title, it.year.ifBlank { artist.name }, it.artSeed, artUrl = it.artUrl)
                            },
                        ) { poster ->
                            val album = page.albums.firstOrNull { it.title == poster.title }
                            if (album != null) onOpenAlbum(album.id, album.title)
                        }
                    }
                }
            }
            Spacer(Modifier.height(bottomInset))
        }
    }
}

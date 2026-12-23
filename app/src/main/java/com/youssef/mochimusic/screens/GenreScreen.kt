package com.youssef.mochimusic.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.CatalogMap
import com.youssef.mochimusic.Category
import com.youssef.mochimusic.R
import com.youssef.mochimusic.Track
import com.youssef.mochimusic.TrackMetaStyle
import com.youssef.mochimusic.components.Divider
import com.youssef.mochimusic.components.GlassCard
import com.youssef.mochimusic.components.PlayButton
import com.youssef.mochimusic.components.PosterGrid
import com.youssef.mochimusic.components.PosterUi
import com.youssef.mochimusic.components.RetryCard
import com.youssef.mochimusic.components.SectionLabel
import com.youssef.mochimusic.components.SkeletonGrid
import com.youssef.mochimusic.components.TrackRow
import com.youssef.mochimusic.components.WashArtSource
import com.youssef.mochimusic.data.GenrePageData
import com.youssef.mochimusic.data.Loadable
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

/**
 * A browse genre's page: its name, its top tracks, and the albums the catalog answers with.
 *
 * A genre tile used to fill the search field and stop there. This is the page it opens now.
 * It is the library page's own rhythm (page title, subtitle, sections) with the artist page's
 * two blocks underneath, and it draws nothing the sheet does not: the tile's name comes from
 * the tile itself, and the counts are the real sizes of what the catalog returned.
 */
@Composable
internal fun GenreScreen(
    category: Category,
    state: Loadable<GenrePageData>,
    playing: Boolean,
    washArtUrl: String?,
    onPlayAll: (List<Track>, String) -> Unit,
    onPlay: (Track, List<Track>, String) -> Unit,
    onOpenAlbum: (String, String) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    bottomInset: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val tap = rememberTap()
    val scheme = MochiTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val name = stringResource(category.nameRes)
    val page = (state as? Loadable.Ready)?.value
    // The genre has no artwork of its own in the sheet, so the wash takes the genre's cover.
    WashArtSource(washArtUrl)
    val subtitle = if (page == null) {
        ""
    } else {
        pluralStringResource(R.plurals.songs_count, page.tracks.size, page.tracks.size)
    }

    Column(modifier.fillMaxSize()) {
        MochiLargeTitleScaffold(
            // The scaffold's own background is opaque, which hid the wash on every screen. A
            // transparent one lets the app-level wash show through, under the title too.
            background = Color.Transparent,
            title = name,
            subtitle = subtitle,
            contentSpacing = 10.dp,
            // The back control goes in the leading slot, the same 36dp glass circle the artist
            // page draws: a back button that changes sides between pages reads as assembled
            // rather than designed. tokens.md section 10: the glyph mirrors in RTL.
            navigationIcon = {
                com.youssef.mochimusic.components.BackCircle(onClick = {
                    tap.open()
                    onBack()
                })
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
                    val genre = state.value
                    if (genre.tracks.isEmpty()) {
                        // The artist page's empty state, unchanged: a play control over an empty
                        // list is a button that does nothing, so the control goes and the
                        // section label carries the line instead.
                        SectionLabel(stringResource(R.string.genre_top_tracks))
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.genre_no_tracks),
                            style = TrackMetaStyle,
                            color = scheme.onSurfaceVariant,
                        )
                    } else {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                            PlayButton(
                                playing = playing,
                                onClick = { onPlayAll(genre.tracks, name) },
                                size = 56.dp,
                            )
                        }

                        Spacer(Modifier.height(18.dp))
                        // The sheet has no genre page, so this label is ours. It used to borrow
                        // the artist page's "Top tracks"; genre_top_tracks already says what
                        // this section is.
                        SectionLabel(stringResource(R.string.genre_top_tracks))
                        Spacer(Modifier.height(10.dp))
                        GlassCard(Modifier.fillMaxWidth(), corner = 22.dp) {
                            Column(
                                Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(0.dp),
                            ) {
                                genre.tracks.forEachIndexed { position, track ->
                                    if (position > 0) Divider(Modifier.padding(start = 60.dp))
                                    TrackRow(
                                        title = track.title,
                                        artist = track.artist,
                                        seed = track.artSeed,
                                        artUrl = track.artUrl,
                                        duration = CatalogMap.fmt(track.durationMs),
                                        onClick = { onPlay(track, genre.tracks, name) },
                                    )
                                }
                            }
                        }
                    }

                    if (genre.albums.isNotEmpty()) {
                        Spacer(Modifier.height(18.dp))
                        SectionLabel(stringResource(R.string.artist_albums))
                        Spacer(Modifier.height(10.dp))
                        PosterGrid(
                            genre.albums.map {
                                PosterUi(it.title, it.year.ifBlank { it.artist }, it.artSeed, artUrl = it.artUrl)
                            },
                        ) { poster ->
                            val album = genre.albums.firstOrNull { it.title == poster.title }
                            if (album != null) onOpenAlbum(album.id, album.title)
                        }
                    }
                }
            }
            Spacer(Modifier.height(bottomInset))
        }
    }
}

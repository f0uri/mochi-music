package com.youssef.mochimusic.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.ArtistCircle
import com.youssef.mochimusic.BrowseCategories
import com.youssef.mochimusic.CatalogMap
import com.youssef.mochimusic.R
import com.youssef.mochimusic.Track
import com.youssef.mochimusic.components.CategoryTile
import com.youssef.mochimusic.components.PosterGrid
import com.youssef.mochimusic.components.PosterUi
import com.youssef.mochimusic.components.RetryCard
import com.youssef.mochimusic.components.GlassListRow
import com.youssef.mochimusic.components.GlassListSection
import com.youssef.mochimusic.components.SectionLabel
import com.youssef.mochimusic.components.SkeletonGrid
import com.youssef.mochimusic.components.TrackRow
import com.youssef.mochimusic.data.Loadable
import com.youssef.mochimusic.data.SearchData
import com.youssef.mochimusic.components.GlassTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
internal fun SearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    state: Loadable<SearchData>,
    onPlay: (Track, List<Track>, String) -> Unit,
    onOpenAlbum: (String, String) -> Unit,
    onOpenArtist: (com.youssef.mochimusic.ArtistUi) -> Unit = {},
    onOpenGenre: (com.youssef.mochimusic.Category) -> Unit = {},
    genreCovers: Map<String, String> = emptyMap(),
    onRetry: () -> Unit,
    bottomInset: Dp = 0.dp,
) {
    val scheme = MochiTheme.colorScheme

    MochiLargeTitleScaffold(
        // Same as Home and the Library: a transparent scaffold so the wash behind it shows.
        background = Color.Transparent,
        title = stringResource(R.string.tab_search),
        contentSpacing = 10.dp,
        searchBar = {
            // The app's glass field, not the library's flat one: he photographed this one
            // sinking into the gradient behind it. It carries the bar's rim, hairline and
            // shadow, a pane strong enough to be a surface over artwork, and a placeholder in
            // the body colour rather than the grey variant, so it holds on a pale cover as well
            // as on a blue-purple gradient.
            GlassTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = stringResource(R.string.search_placeholder),
                leading = { MochiLucideIcon("search", tint = scheme.onSurface, size = 16.dp) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        if (query.isBlank()) {
            SectionLabel(stringResource(R.string.section_browse_all))
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BrowseCategories.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { category ->
                            CategoryTile(
                                name = stringResource(category.nameRes),
                                seed = category.artSeed,
                                color = category.color,
                                modifier = Modifier.weight(1f),
                                artUrl = genreCovers[category.query],
                                // Opening a genre does not fill the search field: the query
                                // would still be sitting there when the genre page closes.
                                onClick = { onOpenGenre(category) },
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            when (state) {
                is Loadable.Loading -> {
                    Spacer(Modifier.height(16.dp))
                    SkeletonGrid(rows = 2)
                }
                is Loadable.Failed -> RetryCard(onRetry = onRetry)
                is Loadable.Ready -> {
                    val results = state.value
                    // Artists first when the query matches one, then albums, then songs: the
                    // order a music app answers a name search in.
                    if (results.artists.isNotEmpty()) {
                        // The library's list section is one flat panel with dividers, which is the
                        // single dark slab he sent: the app's own glass section puts each group on
                        // its own pane, the same surface the sheets use.
                        GlassListSection(header = stringResource(R.string.section_artists)) {
                            results.artists.forEach { artist ->
                                GlassListRow(
                                    title = artist.name,
                                    subtitle = stringResource(R.string.library_artist),
                                    leading = {
                                        ArtistCircle(artist.artSeed, size = 34.dp, artUrl = artist.pictureUrl)
                                    },
                                    chevron = true,
                                    onClick = { onOpenArtist(artist) },
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }

                    if (results.albums.isNotEmpty()) {
                        SectionLabel(stringResource(R.string.section_albums))
                        Spacer(Modifier.height(10.dp))
                        PosterGrid(results.albums.map { PosterUi(it.title, it.artist, it.artSeed, artUrl = it.artUrl) }) { poster ->
                            val album = results.albums.firstOrNull { a -> a.title == poster.title }
                            if (album != null) onOpenAlbum(album.id, album.title)
                        }
                        Spacer(Modifier.height(18.dp))
                    }

                    if (results.tracks.isNotEmpty()) {
                        SectionLabel(stringResource(R.string.section_songs))
                        Spacer(Modifier.height(2.dp))
                        results.tracks.forEach { track ->
                            TrackRow(
                                title = track.title,
                                artist = track.artist,
                                seed = track.artSeed,
                                artUrl = track.artUrl,
                                duration = CatalogMap.fmt(track.durationMs),
                                onClick = { onPlay(track, results.tracks, "Search") },
                            )
                        }
                    }

                    if (results.tracks.isEmpty() && results.albums.isEmpty() && results.artists.isEmpty()) {
                        Spacer(Modifier.height(28.dp))
                        Text(
                            stringResource(R.string.search_no_results),
                            style = MochiTheme.textStyles.body,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(bottomInset))
    }
}

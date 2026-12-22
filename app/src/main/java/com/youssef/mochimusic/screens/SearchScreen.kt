package com.youssef.mochimusic.screens

import com.youssef.mochimusic.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.ArtistCircle
import com.youssef.mochimusic.Catalog
import com.youssef.mochimusic.Track
import com.youssef.mochimusic.components.CategoryTile
import com.youssef.mochimusic.components.PosterGrid
import com.youssef.mochimusic.components.PosterUi
import com.youssef.mochimusic.components.SectionLabel
import com.youssef.mochimusic.components.TrackRow
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection

@Composable
internal fun SearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    onPlay: (Track, List<Track>, String) -> Unit,
    bottomInset: Dp = 0.dp,
) {
    // Search is pure in-memory filtering over a small catalog: one pass, no I/O.
    val (tracks, albums, artists) = remember(query) { Catalog.search(query) }
    val scheme = MochiTheme.colorScheme

    MochiLargeTitleScaffold(
        title = stringResource(R.string.tab_search),
        contentSpacing = 10.dp,
        searchBar = {
            MochiTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = stringResource(R.string.search_placeholder),
                leading = { MochiLucideIcon("search", tint = scheme.onSurfaceVariant, size = 15.dp) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        if (query.isBlank()) {
            SectionLabel(stringResource(R.string.section_browse_all))
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Catalog.categories.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { category ->
                            CategoryTile(
                                name = stringResource(category.nameRes),
                                seed = category.artSeed,
                                color = category.color,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            if (tracks.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                SectionLabel(stringResource(R.string.section_songs))
                Spacer(Modifier.height(2.dp))
                tracks.forEach { track ->
                    TrackRow(
                        title = track.title,
                        artist = track.artist,
                        seed = track.artSeed,
                        duration = Catalog.fmt(track.durationMs),
                        onClick = { onPlay(track, tracks, "Search") },
                    )
                }
            }

            if (albums.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                SectionLabel(stringResource(R.string.section_albums))
                Spacer(Modifier.height(10.dp))
                val albumPosters = remember(albums) { albums.map { PosterUi(it.title, it.artist, it.artSeed) } }
            PosterGrid(albumPosters) {
                    val album = albums.first { a -> a.title == it.title }
                    val list = Catalog.tracks.filter { t -> t.album == album.title }
                    onPlay(list.firstOrNull() ?: Catalog.tracks.first(), list, album.title)
                }
            }

            if (artists.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                MochiListSection(header = stringResource(R.string.section_artists)) {
                    artists.forEachIndexed { i, name ->
                        MochiListRow(
                            title = name,
                            subtitle = stringResource(R.string.library_artist),
                            leading = { ArtistCircle(seed = i + 1, size = 34.dp) },
                            chevron = true,
                            onClick = {
                                onPlay(Catalog.tracks.firstOrNull { t -> t.artist == name } ?: Catalog.tracks.first(), Catalog.tracks, name)
                            },
                        )
                    }
                }
            }

            if (tracks.isEmpty() && albums.isEmpty() && artists.isEmpty()) {
                Spacer(Modifier.height(28.dp))
                Text(
                    stringResource(R.string.search_no_results),
                    style = MochiTheme.textStyles.body,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(bottomInset))
    }
}

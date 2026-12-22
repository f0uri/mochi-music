package com.youssef.mochimusic.screens

import com.youssef.mochimusic.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.ArtistCircle
import com.youssef.mochimusic.ArtThumb
import com.youssef.mochimusic.Catalog
import com.youssef.mochimusic.Track
import com.youssef.mochimusic.components.PosterGrid
import com.youssef.mochimusic.components.RoundIconButton
import com.youssef.mochimusic.components.PosterUi
import com.youssef.mochimusic.rememberTap
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLargeTitleScaffold

@Composable
internal fun LibraryScreen(
    segment: Int,
    onSegmentChange: (Int) -> Unit,
    grid: Boolean,
    onGridChange: (Boolean) -> Unit,
    onPlay: (Track, List<Track>, String) -> Unit,
    onNewPlaylist: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    bottomInset: Dp = 0.dp,
    initialScroll: Int = 0,
) {
    val tap = rememberTap()
    val likedLabel = stringResource(R.string.library_liked_songs)

    MochiLargeTitleScaffold(
        title = stringResource(R.string.library_title),
        subtitle = stringResource(
            R.string.library_subtitle,
            Catalog.playlists.size,
            Catalog.albums.size,
            Catalog.artists.size,
        ),
        contentSpacing = 10.dp,
        scrollState = rememberScrollState(initialScroll),
        actions = {
            MochiBarIconButton(onClick = { tap.open(); onNewPlaylist() }) {
                MochiLucideIcon("plus")
            }
            MochiBarIconButton(onClick = { tap.open(); onOpenProfile() }) {
                MochiLucideIcon("user-round")
            }
        },
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            MochiSegmentedControl(
                selectedIndex = segment,
                onSelect = {
                    tap.tick()
                    onSegmentChange(it)
                },
                items = persistentListOf(
                    stringResource(R.string.section_playlists),
                    stringResource(R.string.section_albums),
                    stringResource(R.string.section_artists),
                ),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            RoundIconButton(
                glyph = if (grid) "list" else "layout-grid",
                onClick = { onGridChange(!grid) },
                size = 34.dp,
                iconSize = 16.dp,
            )
        }
        Spacer(Modifier.height(4.dp))

        when (segment) {
            0 -> if (grid) {
                PosterGrid(
                    Catalog.playlists.map {
                        PosterUi(
                            it.title,
                            pluralStringResource(R.plurals.songs_count, it.songCount, it.songCount),
                            it.artSeed,
                        )
                    },
                ) {
                    onPlay(Catalog.tracks.first(), Catalog.tracks, it.title)
                }
            } else {
                MochiListSection {
                    MochiListRow(
                        title = stringResource(R.string.library_liked_songs),
                        subtitle = stringResource(R.string.library_liked_subtitle, 128),
                        leading = { ArtThumb(3, size = 34.dp, radius = 8.dp) },
                        chevron = true,
                        onClick = {
                            onPlay(Catalog.tracks.first(), Catalog.tracks, likedLabel)
                        },
                    )
                }
                MochiListSection(header = stringResource(R.string.section_playlists)) {
                    Catalog.playlists.forEach { playlist ->
                        MochiListRow(
                            title = playlist.title,
                            subtitle = pluralStringResource(R.plurals.songs_count, playlist.songCount, playlist.songCount),
                            leading = { ArtThumb(playlist.artSeed, size = 34.dp, radius = 8.dp) },
                            chevron = true,
                            onClick = { onPlay(Catalog.tracks.first(), Catalog.tracks, playlist.title) },
                        )
                    }
                }
                MochiListSection(footer = stringResource(R.string.library_footer)) {
                    MochiListRow(
                        title = stringResource(R.string.library_new_playlist),
                        leading = { ArtThumb(9, size = 34.dp, radius = 8.dp) },
                        onClick = { onNewPlaylist() },
                    )
                }
            }

            1 -> if (grid) {
                PosterGrid(Catalog.albums.map { PosterUi(it.title, it.artist, it.artSeed) }) {
                    val album = Catalog.albums.first { a -> a.title == it.title }
                    val list = Catalog.tracks.filter { t -> t.album == album.title }
                    onPlay(list.firstOrNull() ?: Catalog.tracks.first(), list, album.title)
                }
            } else {
                MochiListSection(header = stringResource(R.string.section_albums)) {
                    Catalog.albums.forEach { album ->
                        MochiListRow(
                            title = album.title,
                            subtitle = "${album.artist} · ${album.year}",
                            leading = { ArtThumb(album.artSeed, size = 34.dp, radius = 8.dp) },
                            chevron = true,
                            onClick = {
                                val list = Catalog.tracks.filter { t -> t.album == album.title }
                                onPlay(list.firstOrNull() ?: Catalog.tracks.first(), list, album.title)
                            },
                        )
                    }
                }
            }

            else -> if (grid) {
                val artistLabel = stringResource(R.string.library_artist)
                PosterGrid(Catalog.artists.map { PosterUi(it.first, artistLabel, it.second) }) { }
            } else {
                MochiListSection(header = stringResource(R.string.section_artists)) {
                    Catalog.artists.forEach { artist ->
                        MochiListRow(
                            title = artist.first,
                            subtitle = stringResource(R.string.library_artist),
                            leading = { ArtistCircle(artist.second, size = 34.dp) },
                            chevron = true,
                            onClick = {
                                onPlay(
                                    Catalog.tracks.firstOrNull { t -> t.artist == artist.first } ?: Catalog.tracks.first(),
                                    Catalog.tracks,
                                    artist.first,
                                )
                            },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(bottomInset))
    }
}

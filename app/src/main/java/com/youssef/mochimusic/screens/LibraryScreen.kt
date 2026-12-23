package com.youssef.mochimusic.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.AlbumUi
import com.youssef.mochimusic.ArtistCircle
import com.youssef.mochimusic.ArtThumb
import com.youssef.mochimusic.CatalogMap
import com.youssef.mochimusic.R
import com.youssef.mochimusic.Track
import com.youssef.mochimusic.components.PosterGrid
import com.youssef.mochimusic.components.PosterUi
import com.youssef.mochimusic.components.RetryCard
import com.youssef.mochimusic.components.RoundIconButton
import com.youssef.mochimusic.components.SkeletonGrid
import com.youssef.mochimusic.components.TrackRow
import com.youssef.mochimusic.data.Loadable
import com.youssef.mochimusic.rememberTap
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
internal fun LibraryScreen(
    segment: Int,
    onSegmentChange: (Int) -> Unit,
    grid: Boolean,
    onGridChange: (Boolean) -> Unit,
    history: Loadable<List<Track>> = Loadable.Ready(emptyList()),
    liked: Loadable<List<Track>>,
    albums: Loadable<List<AlbumUi>>,
    artists: Loadable<List<String>>,
    onPlay: (Track, List<Track>, String) -> Unit,
    onOpenAlbum: (String, String) -> Unit,
    onOpenProfile: () -> Unit = {},
    onRetry: () -> Unit = {},
    bottomInset: Dp = 0.dp,
    initialScroll: Int = 0,
) {
    val tap = rememberTap()
    val scheme = MochiTheme.colorScheme
    val likedTracks = (liked as? Loadable.Ready)?.value.orEmpty()
    val albumList = (albums as? Loadable.Ready)?.value.orEmpty()
    val artistList = (artists as? Loadable.Ready)?.value.orEmpty()
    val likedLabel = stringResource(R.string.library_liked)

    MochiLargeTitleScaffold(
        title = stringResource(R.string.library_title),
        subtitle = stringResource(
            R.string.library_subtitle,
            likedTracks.size,
            albumList.size,
            artistList.size,
        ),
        contentSpacing = 10.dp,
        scrollState = rememberScrollState(initialScroll),
        actions = {
            MochiBarIconButton(onClick = { tap.open() }) {
                MochiLucideIcon("plus")
            }
            MochiBarIconButton(onClick = { tap.open(); onOpenProfile() }) {
                MochiLucideIcon("user-round")
            }
        },
    ) {
        // What he listened to, newest first, and nothing else: the segments that used to live
        // here (playlists, albums, artists) are gone by his instruction.
        when (history) {
            is Loadable.Loading -> {
                Spacer(Modifier.height(16.dp))
                SkeletonGrid(rows = 2)
            }
            is Loadable.Failed -> RetryCard(onRetry = onRetry)
            is Loadable.Ready -> if (history.value.isEmpty()) {
                LibraryEmpty(R.string.library_empty)
            } else {
                MochiListSection(header = stringResource(R.string.library_recent)) {
                    history.value.forEachIndexed { index, track ->
                        TrackRow(
                            title = track.title,
                            artist = track.artist,
                            seed = track.artSeed,
                            artUrl = track.artUrl,
                            index = index + 1,
                            onClick = { onPlay(track, history.value, stringResource(R.string.library_recent)) },
                        )
                    }
                }
            }
        }
        if (false) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
            0 -> when (liked) {
                is Loadable.Loading -> {
                    Spacer(Modifier.height(16.dp))
                    SkeletonGrid(rows = 2)
                }
                is Loadable.Failed -> RetryCard(onRetry = onRetry)
                is Loadable.Ready -> if (liked.value.isEmpty()) {
                    LibraryEmpty(R.string.library_empty)
                } else {
                    MochiListSection(header = stringResource(R.string.library_liked)) {
                        liked.value.forEach { track ->
                            TrackRow(
                                title = track.title,
                                artist = track.artist,
                                seed = track.artSeed,
                                artUrl = track.artUrl,
                                duration = CatalogMap.fmt(track.durationMs),
                                onClick = { onPlay(track, liked.value, likedLabel) },
                            )
                        }
                    }
                }
            }

            1 -> when (albums) {
                is Loadable.Loading -> {
                    Spacer(Modifier.height(16.dp))
                    SkeletonGrid(rows = 2)
                }
                is Loadable.Failed -> RetryCard(onRetry = onRetry)
                is Loadable.Ready -> if (grid) {
                    PosterGrid(albums.value.map { PosterUi(it.title, it.artist, it.artSeed, artUrl = it.artUrl) }) {
                        val album = albums.value.firstOrNull { a -> a.title == it.title }
                        if (album != null) onOpenAlbum(album.id, album.title)
                    }
                } else {
                    MochiListSection(header = stringResource(R.string.library_recent)) {
                        albums.value.forEach { album ->
                            MochiListRow(
                                title = album.title,
                                subtitle = album.artist,
                                leading = { ArtThumb(album.artSeed, size = 34.dp, radius = 8.dp, artUrl = album.artUrl) },
                                chevron = true,
                                onClick = { onOpenAlbum(album.id, album.title) },
                            )
                        }
                    }
                }
            }

            else -> when (artists) {
                is Loadable.Loading -> {
                    Spacer(Modifier.height(16.dp))
                    SkeletonGrid(rows = 2)
                }
                is Loadable.Failed -> RetryCard(onRetry = onRetry)
                is Loadable.Ready -> if (artists.value.isEmpty()) {
                    LibraryEmpty(R.string.library_artists_empty)
                } else {
                    MochiListSection(header = stringResource(R.string.section_artists)) {
                        artists.value.forEach { name ->
                            MochiListRow(
                                title = name,
                                subtitle = stringResource(R.string.library_artist),
                                leading = { ArtistCircle(CatalogMap.seed(name), size = 34.dp) },
                                chevron = true,
                                onClick = {
                                    val first = likedTracks.firstOrNull { it.artist == name }
                                    if (first != null) onPlay(first, likedTracks, name)
                                },
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(bottomInset))
        }

    }
}

/**
 * An empty tab says two things: what is missing and what will appear there. The sheet never
 * drew a library empty state, so both lines are the app's own, one title and one sentence,
 * the same shape the profile page's empties use.
 */
@Composable
private fun LibraryEmpty(@androidx.annotation.StringRes title: Int) {
    val scheme = MochiTheme.colorScheme
    Column(Modifier.padding(top = 10.dp)) {
        Text(
            stringResource(title),
            style = MochiTheme.textStyles.subhead,
            color = scheme.onSurface,
        )
    }
}

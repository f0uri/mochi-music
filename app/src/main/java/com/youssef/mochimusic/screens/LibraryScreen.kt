package com.youssef.mochimusic.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
    liked: Loadable<List<Track>>,
    recent: List<AlbumUi>,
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
    val likedLabel = stringResource(R.string.library_liked)

    MochiLargeTitleScaffold(
        title = stringResource(R.string.library_title),
        subtitle = stringResource(
            R.string.library_subtitle,
            likedTracks.size,
            recent.size,
            likedTracks.map { it.artist }.distinct().size,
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
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.library_empty),
                        style = MochiTheme.textStyles.subhead,
                        color = scheme.onSurfaceVariant,
                    )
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

            1 -> if (grid) {
                PosterGrid(recent.map { PosterUi(it.title, it.artist, it.artSeed, artUrl = it.artUrl) }) {
                    val album = recent.firstOrNull { a -> a.title == it.title }
                    if (album != null) onOpenAlbum(album.id, album.title)
                }
            } else {
                MochiListSection(header = stringResource(R.string.library_recent)) {
                    recent.forEach { album ->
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

            else -> {
                val artists = likedTracks.map { it.artist }.distinct()
                if (artists.isEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.library_empty),
                        style = MochiTheme.textStyles.subhead,
                        color = scheme.onSurfaceVariant,
                    )
                } else {
                    MochiListSection(header = stringResource(R.string.section_artists)) {
                        artists.forEach { name ->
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

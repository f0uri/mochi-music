package com.youssef.mochimusic.screens

import com.youssef.mochimusic.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.Catalog
import com.youssef.mochimusic.Track
import com.youssef.mochimusic.components.PosterGrid
import com.youssef.mochimusic.components.PosterUi
import com.youssef.mochimusic.components.RecentTile
import com.youssef.mochimusic.components.SectionLabel
import com.youssef.mochimusic.rememberTap
import java.time.LocalTime
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiLargeTitleScaffold

private fun greetingRes(): Int = when (LocalTime.now().hour) {
    in 5..11 -> R.string.greeting_morning
    in 12..17 -> R.string.greeting_afternoon
    else -> R.string.greeting_evening
}

@Composable
internal fun HomeScreen(
    onPlay: (Track, List<Track>, String) -> Unit,
    onOpenPlaylist: (String) -> Unit = {},
    bottomInset: Dp = 0.dp,
) {
    val tap = rememberTap()

    MochiLargeTitleScaffold(
        title = stringResource(greetingRes()),
        contentSpacing = 10.dp,
        actions = {
            MochiBarIconButton(onClick = { tap.open() }) {
                MochiLucideIcon("clock")
            }
            MochiBarIconButton(onClick = { tap.open() }) {
                MochiLucideIcon("settings")
            }
        },
    ) {
        // Recently played: compact two-column shortcuts, the way the home screen opens.
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Catalog.recent.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { item ->
                        val label = item.titleRes?.let { stringResource(it) } ?: item.title
                        RecentTile(label, item.artSeed, Modifier.weight(1f)) {
                            onPlay(Catalog.tracks.first(), Catalog.tracks, item.title)
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        SectionLabel(stringResource(R.string.section_made_for_you))
        Spacer(Modifier.height(10.dp))
        PosterGrid(
            Catalog.playlists.take(4).map {
                PosterUi(it.title, pluralStringResource(R.plurals.songs_count, it.songCount, it.songCount), it.artSeed)
            },
            onClick = { onOpenPlaylist(it.title) },
        )

        Spacer(Modifier.height(20.dp))
        SectionLabel(stringResource(R.string.section_top_mixes))
        Spacer(Modifier.height(10.dp))
        PosterGrid(
            Catalog.playlists.drop(2).take(4).map {
                PosterUi(
                    it.title,
                    pluralStringResource(R.plurals.songs_count, it.songCount, it.songCount),
                    it.artSeed + 3,
                    badge = if (it.artSeed % 2 == 0) stringResource(R.string.badge_new) else null,
                )
            },
            onClick = { onOpenPlaylist(it.title) },
        )

        Spacer(Modifier.height(20.dp))
        SectionLabel(stringResource(R.string.section_new_releases))
        Spacer(Modifier.height(10.dp))
        PosterGrid(
            Catalog.albums.map { PosterUi(it.title, it.artist, it.artSeed) },
            onClick = {
                val album = Catalog.albums.firstOrNull { a -> a.title == it.title }
                val list = Catalog.tracks.filter { t -> album != null && t.album == album.title }
                    .ifEmpty { Catalog.tracks.take(3) }
                onPlay(list.first(), list, album?.title ?: it.title)
            },
        )
        Spacer(Modifier.height(bottomInset))
    }
}

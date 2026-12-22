package com.youssef.mochimusic.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.R
import com.youssef.mochimusic.Track
import com.youssef.mochimusic.components.PosterGrid
import com.youssef.mochimusic.components.PosterUi
import com.youssef.mochimusic.components.RecentTile
import com.youssef.mochimusic.components.RetryCard
import com.youssef.mochimusic.components.SectionLabel
import com.youssef.mochimusic.components.SkeletonGrid
import com.youssef.mochimusic.data.HomeData
import com.youssef.mochimusic.data.Loadable
import com.youssef.mochimusic.components.WashedPane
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
    state: Loadable<HomeData>,
    washArt: String?,
    onPlay: (Track, List<Track>, String) -> Unit,
    onOpenAlbum: (String, String) -> Unit,
    onRetry: () -> Unit,
    bottomInset: Dp = 0.dp,
    onOpenProfile: () -> Unit = {},
    onOpenQueue: () -> Unit = {},
) {
    val tap = rememberTap()

    // The album page, which the wash works on, wraps its scaffold in a full-size column; Home did
    // not, and that is the difference between the two call sites.
    Column(Modifier.fillMaxSize()) {
    MochiLargeTitleScaffold(
        title = stringResource(greetingRes()),
        contentSpacing = 10.dp,
        actions = {
            MochiBarIconButton(onClick = {
                tap.open()
                onOpenQueue()
            }) {
                MochiLucideIcon("clock")
            }
            Box(Modifier.testTag("home_settings")) {
                MochiBarIconButton(onClick = {
                    tap.open()
                    onOpenProfile()
                }) {
                    MochiLucideIcon("settings")
                }
            }
        },
    ) {
        WashedPane(washArt) {
        when (state) {
            is Loadable.Loading -> SkeletonGrid(rows = 3)
            is Loadable.Failed -> RetryCard(onRetry = onRetry)
            is Loadable.Ready -> {
                val home = state.value
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    home.shortcuts.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { track ->
                                RecentTile(
                                    title = track.title,
                                    seed = track.artSeed,
                                    modifier = Modifier.weight(1f),
                                    artUrl = track.artUrl,
                                ) {
                                    onPlay(track, home.shortcuts, track.artist)
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }

                if (home.madeForYou.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    SectionLabel(stringResource(R.string.section_made_for_you))
                    Spacer(Modifier.height(10.dp))
                    PosterGrid(home.madeForYou.map { PosterUi(it.title, it.artist, it.artSeed, artUrl = it.artUrl) }) {
                        val album = home.madeForYou.firstOrNull { a -> a.title == it.title }
                        if (album != null) onOpenAlbum(album.id, album.title)
                    }
                }

                if (home.topMixes.isNotEmpty()) {
                    Spacer(Modifier.height(20.dp))
                    SectionLabel(stringResource(R.string.section_top_mixes))
                    Spacer(Modifier.height(10.dp))
                    PosterGrid(home.topMixes.map { PosterUi(it.title, it.artist, it.artSeed + 3, artUrl = it.artUrl) }) {
                        val album = home.topMixes.firstOrNull { a -> a.title == it.title }
                        if (album != null) onOpenAlbum(album.id, album.title)
                    }
                }

                if (home.newReleases.isNotEmpty()) {
                    Spacer(Modifier.height(20.dp))
                    SectionLabel(stringResource(R.string.section_new_releases))
                    Spacer(Modifier.height(10.dp))
                    PosterGrid(home.newReleases.map { PosterUi(it.title, it.artist, it.artSeed, artUrl = it.artUrl) }) {
                        val album = home.newReleases.firstOrNull { a -> a.title == it.title }
                        if (album != null) onOpenAlbum(album.id, album.title)
                    }
                }
            }
        }
        Spacer(Modifier.height(bottomInset))
    }
    }
    }
}

package com.youssef.mochimusic.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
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
import com.youssef.mochimusic.AlbumUi
import com.youssef.mochimusic.data.HomeData
import com.youssef.mochimusic.data.Loadable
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
    onPlay: (Track, List<Track>, String) -> Unit,
    onOpenAlbum: (String, String) -> Unit,
    onRetry: () -> Unit,
    bottomInset: Dp = 0.dp,
    onOpenProfile: () -> Unit = {},
    onOpenQueue: () -> Unit = {},
    // The feed never ends: pages arrive as he scrolls, and the screen never draws an end of
    // list, because there is not one.
    feed: List<List<AlbumUi>> = emptyList(),
    onLoadMore: () -> Unit = {},
    scrollState: ScrollState = rememberScrollState(),
    /**
     * Whether this screen is the one on show. The tab screens stay composed while another tab is
     * open, so this is what keeps the feed from paging for a screen nobody is looking at: a page
     * requested in the background is a request the user never asked for.
     */
    active: Boolean = true,
) {
    val tap = rememberTap()

    // Near the bottom, ask for another page. The threshold is a screen and a half of content,
    // so the next page is already there before the last tile of this one is on screen, and
    // nothing visible stalls. The caller decides whether a request is already in flight.
    // The scaffold rebuilds the page when another tab is drawn, so the list comes back shorter
    // than the offset it left with and a plain restore clamps to the top. The offset is kept here
    // and re-applied once the feed has enough content to hold it, which is the difference between
    // "it stayed where I left it" and a list that jumps to the first card.
    var savedOffset by rememberSaveable { mutableFloatStateOf(0f) }
    // One effect, restore first and only then start recording. Two effects raced: the recorder
    // emitted the clamped-to-zero value at the first frame and wiped the offset before the
    // restore could read it, which is why the list still came back at the top.
    LaunchedEffect(Unit) {
        // Recorded because the restore has now failed twice on the device with nothing to say
        // why: the saved offset, the state's own value and its maxValue at the moment the screen
        // comes back are the three numbers that separate "the state was lost" from "the state is
        // right and the list clamped it".
        com.youssef.mochimusic.audio.PlaybackDiagnostics.record(
            "home restore | enter saved=$savedOffset value=${scrollState.value} max=${scrollState.maxValue}",
        )
        // The diagnostics file the gate pulls has been arriving empty, so the same numbers go to
        // logcat, which the test result carries for every test whether the pull works or not.
        android.util.Log.i(
            "MochiRestore",
            "enter saved=$savedOffset value=${scrollState.value} max=${scrollState.maxValue}",
        )
        if (savedOffset > 0f) {
            snapshotFlow { scrollState.maxValue }.first { it >= savedOffset }
            scrollState.scrollTo(savedOffset.toInt())
            com.youssef.mochimusic.audio.PlaybackDiagnostics.record(
                "home restore | applied saved=$savedOffset value=${scrollState.value} max=${scrollState.maxValue}",
            )
            android.util.Log.i(
                "MochiRestore",
                "applied saved=$savedOffset value=${scrollState.value} max=${scrollState.maxValue}",
            )
        }
        snapshotFlow { scrollState.value }.collect { savedOffset = it.toFloat() }
    }

    LaunchedEffect(scrollState.value, scrollState.maxValue, feed.size, active) {
        if (active && scrollState.maxValue > 0 && scrollState.value >= scrollState.maxValue - 1_400) {
            onLoadMore()
        }
    }

    MochiLargeTitleScaffold(
        // The scaffold's own background is opaque, which hid the wash on every screen. A
        // transparent one lets the app-level wash show through, under the title too.
        background = Color.Transparent,
        title = stringResource(greetingRes()),
        contentSpacing = 10.dp,
        scrollState = scrollState,
        actions = {
            com.youssef.mochimusic.components.GlassIconButton(
                glyph = "clock",
                onClick = {
                    tap.open()
                    onOpenQueue()
                },
            )
            Box(Modifier.testTag("home_settings")) {
                com.youssef.mochimusic.components.GlassIconButton(
                    glyph = "settings",
                    onClick = {
                        tap.open()
                        onOpenProfile()
                    },
                )
            }
        },
    ) {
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

                feed.forEach { page ->
                    if (page.isNotEmpty()) {
                        Spacer(Modifier.height(20.dp))
                        SectionLabel(stringResource(R.string.section_more_for_you))
                        Spacer(Modifier.height(10.dp))
                        PosterGrid(page.map { PosterUi(it.title, it.artist, it.artSeed, artUrl = it.artUrl) }) {
                            val album = page.firstOrNull { a -> a.title == it.title }
                            if (album != null) onOpenAlbum(album.id, album.title)
                        }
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

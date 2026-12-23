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
import androidx.compose.ui.graphics.Color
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
        // The library's scaffold paints its own near-black background, which is what made this
        // page flat black once the cards stopped painting the page colour. Home already passes a
        // transparent one so the artwork wash shows; this page and Search had not, so the wash was
        // drawn behind them and never seen.
        background = Color.Transparent,
        title = stringResource(R.string.library_title),
        // A real count of this screen's own source, not three numbers borrowed from elsewhere.
        subtitle = stringResource(
            R.string.library_history_count,
            (history as? Loadable.Ready)?.value?.size ?: 0,
        ),
        contentSpacing = 10.dp,
        scrollState = rememberScrollState(initialScroll),
        actions = {
            com.youssef.mochimusic.components.GlassIconButton(
                glyph = "user-round",
                onClick = { tap.open(); onOpenProfile() },
            )
        },
    ) {
        val recentLabel = stringResource(R.string.library_recent)
        // What he listened to, newest first, and nothing else: the segments that used to live
        // here (playlists, albums, artists) are gone by his instruction.
        when (history) {
            is Loadable.Loading -> {
                Spacer(Modifier.height(16.dp))
                SkeletonGrid(rows = 2)
            }
            is Loadable.Failed -> RetryCard(onRetry = onRetry)
            is Loadable.Ready -> if (history.value.isEmpty()) {
                LibraryEmpty(R.string.library_history_empty)
            } else {
                // A plain column of capsules, not a list section: the section draws one container
                // and clips its children, which is why two rows read as one block with a line
                // through it. Each row is its own rounded card with a real gap between them.
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        recentLabel,
                        style = MochiTheme.textStyles.subhead,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                    )
                    history.value.forEachIndexed { index, track ->
                        // Glass, like the bar, the cards and the mini player: a bare row on the
                        // wash was the one flat thing left on this screen.
                        com.youssef.mochimusic.components.GlassCard(
                            Modifier.fillMaxWidth(),
                            // The sheet draws these at 18px with a 7px gap; the code had 16 and 8,
                            // which the reviewer measured against the sheet and named.
                            corner = 18.dp,
                        ) {
                            TrackRow(
                                title = track.title,
                                artist = track.artist,
                                seed = track.artSeed,
                                artUrl = track.artUrl,
                                index = index + 1,
                                onClick = { onPlay(track, history.value, recentLabel) },
                            )
                        }
                        Spacer(Modifier.height(7.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(bottomInset))
    }
}

/**
 * An empty Library says what is missing, in a few words. No sentence under it: he asked for a
 * hint, not an explanation of the screen.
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

package com.youssef.mochimusic.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.youssef.mochimusic.ArtistCircle
import com.youssef.mochimusic.ArtistUi
import com.youssef.mochimusic.CatalogMap
import com.youssef.mochimusic.R
import com.youssef.mochimusic.Track
import com.youssef.mochimusic.TrackMetaStyle
import com.youssef.mochimusic.components.GlassCard
import com.youssef.mochimusic.components.PosterGrid
import com.youssef.mochimusic.components.PosterUi
import com.youssef.mochimusic.components.RetryCard
import com.youssef.mochimusic.components.SectionLabel
import com.youssef.mochimusic.components.SkeletonGrid
import com.youssef.mochimusic.components.TrackRow
import com.youssef.mochimusic.data.ArtistPageData
import com.youssef.mochimusic.data.Loadable
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

// tokens.md section 8: the artist's name is 24/28 at weight 700.
private val ArtistNameStyle = TextStyle(fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)

/**
 * The artist page: photo, name, top tracks, albums.
 *
 * Search that can find an artist but cannot open them dead-ends, which is why this exists.
 */
@Composable
internal fun ArtistScreen(
    artist: ArtistUi,
    state: Loadable<ArtistPageData>,
    onPlay: (Track, List<Track>, String) -> Unit,
    onOpenAlbum: (String, String) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    bottomInset: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val tap = rememberTap()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scheme = MochiTheme.colorScheme

    Column(modifier.fillMaxSize()) {
        MochiLargeTitleScaffold(
            // The scaffold's own background is opaque, which hid the wash on every screen. A
            // transparent one lets the app-level wash show through, under the title too.
            background = Color.Transparent,
            // The sheet's artist page draws no large title: a back control, then the circle and
            // the name. The scaffold's title band is left empty and the header is drawn below.
            title = "",
            contentSpacing = 10.dp,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                // The back control sits at the leading edge, as the sheet draws it, not in the
                // scaffold's trailing actions. tokens.md section 10: the glyph mirrors in RTL.
                Box(Modifier.scale(scaleX = if (rtl) -1f else 1f, scaleY = 1f)) {
                    // The sheet draws a 36dp glass circle at radius 18, not a bare chevron: the
                    // target has to be visible on the wash.
                    GlassCard(
                        Modifier
                            .size(36.dp)
                            .clickable {
                                tap.open()
                                onBack()
                            },
                        corner = 18.dp,
                    ) {
                        Box(
                            Modifier.fillMaxSize(),
                            contentAlignment = androidx.compose.ui.Alignment.Center,
                        ) {
                            MochiLucideIcon("chevron-left", tint = scheme.onSurface, size = 20.dp)
                        }
                    }
                }
            }
            // tokens.md section 8, the artist page as drawn: a centred column, the 112dp circle
            // with its hairline and its shadow, then the name at 24/28 at 700. The sheet draws
            // no subtitle line under the name, so neither do we.
            Column(
                Modifier.fillMaxWidth().padding(top = 2.dp),
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .size(112.dp)
                        .shadow(elevation = 18.dp, shape = CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                ) {
                    ArtistCircle(artist.artSeed, size = 112.dp, artUrl = artist.pictureUrl)
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    artist.name,
                    style = ArtistNameStyle,
                    color = scheme.onSurface,
                )
            }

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
                    val page = state.value
                    Spacer(Modifier.height(18.dp))
                    SectionLabel(stringResource(R.string.artist_top_tracks))
                    if (page.topTracks.isEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.artist_no_tracks),
                            style = TrackMetaStyle,
                            color = scheme.onSurfaceVariant,
                        )
                    } else {
                        Spacer(Modifier.height(2.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            page.topTracks.forEach { track ->
                                TrackRow(
                                    title = track.title,
                                    artist = track.artist,
                                    seed = track.artSeed,
                                    artUrl = track.artUrl,
                                    duration = CatalogMap.fmt(track.durationMs),
                                    onClick = { onPlay(track, page.topTracks, artist.name) },
                                )
                            }
                        }
                    }

                    if (page.albums.isNotEmpty()) {
                        Spacer(Modifier.height(18.dp))
                        SectionLabel(stringResource(R.string.artist_albums))
                        Spacer(Modifier.height(10.dp))
                        PosterGrid(
                            page.albums.map {
                                PosterUi(it.title, it.year.ifBlank { artist.name }, it.artSeed, artUrl = it.artUrl)
                            },
                        ) { poster ->
                            val album = page.albums.firstOrNull { it.title == poster.title }
                            if (album != null) onOpenAlbum(album.id, album.title)
                        }
                    }
                }
            }
            Spacer(Modifier.height(bottomInset))
        }
    }
}

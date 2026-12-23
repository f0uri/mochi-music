package com.youssef.mochimusic.screens

import com.youssef.mochimusic.audio.PlaybackProblem
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.remember
import androidx.compose.foundation.clickable
import com.youssef.mochimusic.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.BigTitleStyle
import com.youssef.mochimusic.CatalogMap
import com.youssef.mochimusic.bidiLtr
import com.youssef.mochimusic.microStyle
import com.youssef.mochimusic.TimeStyle
import com.youssef.mochimusic.TrackMetaStyle
import com.youssef.mochimusic.artTop
import com.youssef.mochimusic.Artwork
import com.youssef.mochimusic.audio.PlayerApi
import com.youssef.mochimusic.audio.RepeatMode
import com.youssef.mochimusic.components.PlayButton
import com.youssef.mochimusic.components.GlassCard
import com.youssef.mochimusic.components.QualityChip
import com.youssef.mochimusic.components.RoundIconButton
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.MochiTheme

@Composable
internal fun NowPlayingScreen(
    player: PlayerApi,
    liked: Set<String>,
    onToggleLike: (String) -> Unit,
    onCollapse: () -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tap = rememberTap()
    val scheme = MochiTheme.colorScheme
    val track = player.current
    val seed = track?.artSeed ?: 1

    Box(
        modifier
            .fillMaxSize()
            .background(scheme.background)
            .background(
                Brush.verticalGradient(
                    listOf(artTop(seed).copy(alpha = if (scheme.isDark) 0.42f else 0.30f), Color.Transparent),
                ),
            )
            .windowInsetsPadding(WindowInsets.systemBars),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
        ) {
            // Top bar: collapse, source, more
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIconButton("chevron-down", onClick = onCollapse, size = 36.dp, iconSize = 20.dp)
                Column(
                    Modifier.weight(1f).padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        stringResource(R.string.playing_from),
                        style = microStyle(),
                        color = scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        player.sourceName,
                        style = TrackMetaStyle,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                RoundIconButton("ellipsis", onClick = { tap.open() }, size = 36.dp, iconSize = 20.dp)
            }

            Spacer(Modifier.height(18.dp))

            Artwork(
                seed = seed,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                // tokens.md section 5: art 353 square, radius 26.
                radius = 26.dp,
                glyphSize = 96.dp,
                glyphAlpha = 0.16f,
                artUrl = track?.artUrl,
            )

            Spacer(Modifier.weight(1f))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        track?.title ?: stringResource(R.string.nothing_playing),
                        style = BigTitleStyle,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        track?.artist ?: "",
                        style = TrackMetaStyle,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                com.youssef.mochimusic.components.LikeButton(
                    liked = track != null && track.id in liked,
                    onToggle = { track?.let { onToggleLike(it.id) } },
                    size = 21.dp,
                )
            }

            if (player.problem != null) {
                Spacer(Modifier.height(8.dp))
                PlaybackProblemCard(problem = player.problem!!, onRetry = { player.retry() })
            }

            Spacer(Modifier.height(10.dp))

            ProgressBlock(player)

            Spacer(Modifier.height(14.dp))

            // base.py .transport: the five controls sit in one glass capsule, 66 high,
            // radius 33, padding 0/10, with the play button riding on it.
            GlassCard(Modifier.fillMaxWidth(), corner = 33.dp) {
            Row(
                Modifier.fillMaxWidth().height(66.dp).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                RoundIconButton(
                    glyph = "shuffle",
                    onClick = { player.toggleShuffle() },
                    size = 44.dp,
                    iconSize = 19.dp,
                    tint = if (player.shuffle) scheme.primary else scheme.onSurfaceVariant,
                )
                RoundIconButton("skip-back", onClick = { player.previous() }, size = 44.dp, iconSize = 24.dp)
                PlayButton(playing = player.isPlaying, onClick = { player.toggle() }, size = 48.dp, loading = player.resolving)
                RoundIconButton("skip-forward", onClick = { player.next() }, size = 44.dp, iconSize = 24.dp)
                RoundIconButton(
                    glyph = if (player.repeatMode == RepeatMode.One) "repeat-1" else "repeat",
                    onClick = { player.cycleRepeat() },
                    size = 44.dp,
                    iconSize = 19.dp,
                    tint = if (player.repeatMode == RepeatMode.Off) scheme.onSurfaceVariant else scheme.primary,
                )
            }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                QualityChip(stringResource(R.string.quality_lossless))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RoundIconButton("cast", onClick = { tap.open() }, size = 34.dp, iconSize = 17.dp, tint = scheme.onSurfaceVariant)
                    Spacer(Modifier.width(2.dp))
                    RoundIconButton("list-music", onClick = onOpenQueue, size = 34.dp, iconSize = 18.dp)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PlaybackProblemCard(problem: PlaybackProblem, onRetry: () -> Unit) {
    val tap = rememberTap()
    val scheme = MochiTheme.colorScheme
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val text = when (problem) {
        PlaybackProblem.BotGate -> stringResource(R.string.playback_botgate)
        PlaybackProblem.Expired -> stringResource(R.string.playback_expired)
        PlaybackProblem.RateLimited -> stringResource(R.string.playback_ratelimited)
        PlaybackProblem.Network -> stringResource(R.string.playback_network)
        PlaybackProblem.Unavailable -> stringResource(R.string.playback_unavailable)
        PlaybackProblem.RegionBlocked -> stringResource(R.string.playback_region)
        PlaybackProblem.PaidOnly -> stringResource(R.string.playback_paid)
        PlaybackProblem.NoMatch -> stringResource(R.string.playback_nomatch)
        PlaybackProblem.Other -> stringResource(R.string.playback_other)
    }
    com.youssef.mochimusic.components.GlassCard(Modifier.fillMaxWidth(), corner = 14.dp) {
        Row(
            Modifier
                .clickable(interactionSource = source, indication = null) { tap.tap(); onRetry() }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, style = TrackMetaStyle, color = scheme.onSurface, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.retry), style = TrackMetaStyle, color = scheme.primary)
        }
    }
}

/**
 * The only part of Now Playing that reads the playhead. The position tick fires four times
 * a second; keeping the read inside this leaf means a tick recomposes a slider and two
 * labels instead of the artwork, the title and the transport row.
 */
@Composable
private fun ProgressBlock(player: PlayerApi) {
    val scheme = MochiTheme.colorScheme
    val duration = player.durationMs
    val position = player.positionMs
    val progress = if (duration > 0) (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
    MochiSlider(
        value = progress,
        onValueChange = { player.seekTo((it * duration).toLong()) },
        modifier = Modifier.fillMaxWidth(),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(CatalogMap.fmt(position), style = TimeStyle, color = scheme.onSurfaceVariant)
        Text(
            // The minus and the number are one left-to-right run: in Arabic the bidi algorithm
            // would otherwise move the hyphen to the wrong side of the digits.
            bidiLtr("-" + CatalogMap.fmt((duration - position).coerceAtLeast(0L))),
            style = TimeStyle,
            color = scheme.onSurfaceVariant,
        )
    }
}

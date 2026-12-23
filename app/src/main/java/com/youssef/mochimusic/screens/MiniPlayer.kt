package com.youssef.mochimusic.screens

import com.youssef.mochimusic.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.ArtThumb
import com.youssef.mochimusic.TrackMetaStyle
import com.youssef.mochimusic.TrackTitleStyle
import com.youssef.mochimusic.audio.PlayerApi
import com.youssef.mochimusic.components.GlassCard
import com.youssef.mochimusic.components.RoundIconButton
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme

/** Measured height of the mini player card: 40dp art plus 8dp padding top and bottom. */
internal val MiniPlayerHeight = 56.dp

/** Floating mini player: sits above the tab bar and survives tab switches. */
@Composable
internal fun MiniPlayer(
    player: PlayerApi,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = player.current ?: return
    val tap = rememberTap()
    val scheme = MochiTheme.colorScheme
    val source = remember { MutableInteractionSource() }

    GlassCard(modifier, corner = 20.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clickable(interactionSource = source, indication = null) {
                    tap.open()
                    onExpand()
                }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtThumb(track.artSeed, size = 40.dp, radius = 10.dp, artUrl = track.artUrl)
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    track.title,
                    style = TrackTitleStyle,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    track.artist,
                    style = TrackMetaStyle,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            RoundIconButton(
                glyph = if (player.isPlaying) "pause" else "play",
                onClick = { player.toggle() },
                size = 34.dp,
                iconSize = 17.dp,
                loading = player.resolving,
            )
            Spacer(Modifier.width(2.dp))
            RoundIconButton("skip-forward", onClick = { player.next() }, size = 34.dp, iconSize = 17.dp)
        }
    }
}

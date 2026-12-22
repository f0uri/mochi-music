package com.youssef.mochimusic.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.Catalog
import com.youssef.mochimusic.audio.PlayerApi
import com.youssef.mochimusic.components.SectionLabel
import com.youssef.mochimusic.components.TrackRow
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiSheetContent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.MochiTheme

@Composable
internal fun QueueSheet(
    player: PlayerApi,
    onClose: () -> Unit,
    onPlay: (com.youssef.mochimusic.Track) -> Unit,
) {
    val tap = rememberTap()
    val scheme = MochiTheme.colorScheme
    val current = player.current
    val next = player.upNext()

    MochiSheetHeader(
        title = "Queue",
        actions = {
            MochiBarButton("Done", onClick = { tap.tap(); onClose() })
        },
    )

    MochiSheetContent {
        SectionLabel("Now playing")
        if (current != null) {
            TrackRow(
                title = current.title,
                artist = current.artist,
                seed = current.artSeed,
                duration = Catalog.fmt(current.durationMs),
                onClick = onClose,
            )
        }

        Spacer(Modifier.height(6.dp))
        SectionLabel("Next up")
        if (next.isEmpty()) {
            Spacer(Modifier.height(6.dp))
            ui.feice.mochi.basic.Text(
                "End of queue",
                style = MochiTheme.textStyles.subhead,
                color = scheme.onSurfaceVariant,
            )
        } else {
            next.forEachIndexed { i, track ->
                TrackRow(
                    title = track.title,
                    artist = track.artist,
                    seed = track.artSeed,
                    index = i + 1,
                    duration = Catalog.fmt(track.durationMs),
                    trailing = {
                        MochiLucideIcon("grip-vertical", tint = scheme.onSurfaceVariant, size = 15.dp)
                    },
                    onClick = { onPlay(track) },
                )
            }
        }
    }
}

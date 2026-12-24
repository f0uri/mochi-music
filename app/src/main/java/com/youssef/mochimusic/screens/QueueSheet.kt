package com.youssef.mochimusic.screens

import com.youssef.mochimusic.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.CatalogMap
import com.youssef.mochimusic.audio.PlayerApi
import com.youssef.mochimusic.components.GlassListSection
import com.youssef.mochimusic.components.SectionLabel
import com.youssef.mochimusic.components.TrackRow
import com.youssef.mochimusic.rememberTap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import com.youssef.mochimusic.components.SheetTitleRow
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

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SheetTitleRow(
            title = stringResource(R.string.queue_title),
            doneLabel = stringResource(R.string.action_done),
            onDone = { tap.tap(); onClose() },
        )
        SectionLabel(stringResource(R.string.section_now_playing))
        // A card per group, so the rows are on glass rather than text lying on the sheet's pane.
        GlassListSection {
        if (current != null) {
            TrackRow(
                title = current.title,
                artist = current.artist,
                seed = current.artSeed,
                artUrl = current.artUrl,
                duration = CatalogMap.fmt(current.durationMs),
                onClick = onClose,
            )
        }
        }

        Spacer(Modifier.height(6.dp))
        SectionLabel(stringResource(R.string.section_next_up))
        if (next.isEmpty()) {
            Spacer(Modifier.height(6.dp))
            ui.feice.mochi.basic.Text(
                stringResource(R.string.queue_end),
                style = MochiTheme.textStyles.subhead,
                color = scheme.onSurfaceVariant,
            )
        } else {
            GlassListSection {
            next.forEachIndexed { i, track ->
                TrackRow(
                    title = track.title,
                    artist = track.artist,
                    seed = track.artSeed,
                    artUrl = track.artUrl,
                    index = i + 1,
                    duration = CatalogMap.fmt(track.durationMs),
                    trailing = {
                        MochiLucideIcon("grip-vertical", tint = scheme.onSurfaceVariant, size = 15.dp)
                    },
                    onClick = { onPlay(track) },
                )
            }
            }
        }
    }
}

package com.youssef.mochimusic.screens

import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import com.youssef.mochimusic.audio.PlaybackProblem
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.remember
import androidx.compose.foundation.clickable
import com.youssef.mochimusic.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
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
import com.youssef.mochimusic.Track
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
import ui.feice.mochi.basic.Text
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.MochiTheme

@Composable
internal fun NowPlayingScreen(
    player: PlayerApi,
    liked: Set<String>,
    onToggleLike: (String) -> Unit,
    /* The saved store's ids, and the one control that writes to it besides the tile menu. */
    saved: Set<String> = emptySet(),
    onToggleSave: (Track) -> Unit = {},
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
            .background(scheme.background),
    ) {
        // The artwork is the content on this screen, so the wash is the cover itself. The glass
        // capsule under the transport controls then samples the real image instead of a flat
        // gradient, which is what makes the bar read as water lying over the cover.
        com.youssef.mochimusic.components.ArtworkWash(artUrl = track?.artUrl, withVeil = false)
        // The artwork stays the colour of the screen, so the text gets a scrim of its own in the
        // lower half rather than a veil over the whole page.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.35f to Color.Transparent,
                        0.62f to scheme.background.copy(alpha = 0.55f),
                        1f to scheme.background.copy(alpha = 0.80f),
                    ),
                ),
        )
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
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

            // The cover is the primary glass surface on this screen, not a photo with rounded
            // corners: the artwork sits under a pane, a hairline rim catches the light along the
            // top edge, a soft shadow lifts the whole card off the page, and the wash runs behind
            // it. His instruction, three times in different words.
            val coverShape = ui.feice.mochi.shape.MochiRoundedRectangle(26.dp)
            val coverLift = if (scheme.isDark) {
                Color.Black.copy(alpha = 0.48f)
            } else {
                Color(0xFF1E1E46).copy(alpha = 0.20f)
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .shadow(
                        elevation = if (scheme.isDark) 24.dp else 20.dp,
                        shape = coverShape,
                        clip = false,
                        ambientColor = coverLift,
                        spotColor = coverLift,
                    )
                    .clip(coverShape),
            ) {
                Artwork(
                    seed = seed,
                    // Softened under the pane, so the artwork reads as seen through the surface.
                    modifier = Modifier.fillMaxSize().blur(1.5.dp),
                    // tokens.md section 5: art 353 square, radius 26.
                    radius = 26.dp,
                    glyphSize = 96.dp,
                    glyphAlpha = 0.16f,
                    artUrl = track?.artUrl,
                )
                // The pane: brightest at the top, where a real pane catches the room.
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.White.copy(alpha = if (scheme.isDark) 0.16f else 0.24f),
                            0.35f to Color.White.copy(alpha = if (scheme.isDark) 0.05f else 0.07f),
                            1f to Color.White.copy(alpha = if (scheme.isDark) 0.03f else 0.04f),
                        ),
                    ),
                )
                // The rim, brighter along the top edge and dimmer at the bottom, which is what
                // makes the edge read as glass rather than as a cut-out.
                Box(
                    Modifier.fillMaxSize().border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            0f to Color.White.copy(alpha = 0.90f),
                            0.22f to Color.White.copy(alpha = 0.38f),
                            0.62f to Color.White.copy(alpha = 0.12f),
                            1f to Color.White.copy(alpha = if (scheme.isDark) 0.18f else 0.32f),
                        ),
                        shape = coverShape,
                    ),
                )
                // The specular highlight, a short soft band at the top of the pane.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.White.copy(alpha = if (scheme.isDark) 0.14f else 0.22f),
                                1f to Color.Transparent,
                            ),
                        ),
                )
            }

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
                if (track != null) {
                    RoundIconButton(
                        glyph = "bookmark",
                        onClick = { tap.tap(); onToggleSave(track) },
                        size = 34.dp,
                        iconSize = 18.dp,
                        tint = if (track.id in saved) scheme.primary else scheme.onSurfaceVariant,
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
                // He is on a phone with no computer: the record has to leave the app as text.
                CopyDiagnosticsRow()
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

            // The bottom row was the one thing on this screen floating on bare background: the
            // capsule above it has a panel and this did not. Same surface, same family.
            GlassCard(Modifier.fillMaxWidth(), corner = 22.dp) {
            Row(
                Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // What is playing, not what the sheet would like to be playing. The stream's own
                // codec and bitrate; nothing at all until the stream is resolved.
                player.currentAudio?.let { audio ->
                    QualityChip("${audio.codec.uppercase()} ${audio.bitrateKbps} kbps")
                }
                // The cast button is gone: it played a tap sound and cast nothing. A control
                // that does not do its job is the dead control he complained about elsewhere.
                RoundIconButton("list-music", onClick = onOpenQueue, size = 34.dp, iconSize = 18.dp)
            }
            }
            Spacer(Modifier.height(12.dp))
        }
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
        PlaybackProblem.Refused -> stringResource(R.string.playback_refused)
        PlaybackProblem.Network -> stringResource(R.string.playback_network)
        PlaybackProblem.Unavailable -> stringResource(R.string.playback_unavailable)
        PlaybackProblem.RegionBlocked -> stringResource(R.string.playback_region)
        PlaybackProblem.PaidOnly -> stringResource(R.string.playback_paid)
        PlaybackProblem.NoMatch -> stringResource(R.string.playback_nomatch)
        PlaybackProblem.Other -> stringResource(R.string.playback_other)
    }
    // The retry is only offered where it can change the answer. For a track that is region-locked,
    // paid-only, gone or unmatched, the same question gets the same reply, and a control that
    // cannot work is the dead-control pattern he has called out before. Those four keep the
    // sentence and lose the button: the card says what is true and stops.
    com.youssef.mochimusic.components.GlassCard(Modifier.fillMaxWidth(), corner = 14.dp) {
        // One column, two rows: the sentence gets the whole width, and the action sits under it
        // rather than beside it. Inline, the sentence wrapped around the link and orphaned its last
        // word, so a sentence read as a broken label.
        Column(Modifier.fillMaxWidth()) {
            Text(
                text,
                style = TrackMetaStyle,
                color = scheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            )
            if (problem.retryable) {
                com.youssef.mochimusic.components.Divider(
                    Modifier.padding(horizontal = 12.dp),
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(interactionSource = source, indication = null) {
                            tap.tap()
                            onRetry()
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // onSurface, not the accent. The accent is his blue and it stays his blue;
                    // on this card it measures 2.3:1 in the light theme and the card's glass runs
                    // from 0.416 to 0.675 luminance, so no blue that still reads as his blue
                    // clears 4.5:1 across it. The action is text, so it takes the text colour.
                    Text(
                        stringResource(problem.retryLabelRes),
                        style = TrackMetaStyle,
                        color = scheme.onSurface,
                    )
                }
            }
        }
    }
}

/**
 * The only part of Now Playing that reads the playhead. The position tick fires four times
 * a second; keeping the read inside this leaf means a tick recomposes a capsule and two
 * labels instead of the artwork, the title and the transport row.
 *
 * The capsule is the sheet's, not a slider wearing the sheet's numbers: tokens.md gives the
 * track, the fill with its glow and the knob, and nothing gives the capsule a fill of its own,
 * so it is a transparent touch target that draws those three parts.
 */
@Composable
private fun ProgressBlock(player: PlayerApi) {
    val scheme = MochiTheme.colorScheme
    val duration = player.durationMs
    val position = player.positionMs
    val progress = if (duration > 0) (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
    // tokens.md, Now playing: capsule 26 high radius 13, margin 14/20/0, padding 0 10;
    // track 4px radius 2, accent fill with its 12px glow, knob 12px white. The capsule is the
    // touch target and it is transparent: the sheet gives it no fill of its own.
    val trackColor = if (scheme.isDark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.14f)
    var scrub by remember { mutableStateOf<Float?>(null) }
    val shown = scrub ?: progress
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .height(26.dp)
            .clip(MochiRoundedRectangle(13.dp))
            .testTag("progress_capsule"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(26.dp)
                .padding(horizontal = 10.dp)
                .pointerInput(duration) {
                    if (duration <= 0L) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        fun at(x: Float): Float = (x / width).coerceIn(0f, 1f)
                        scrub = at(down.position.x)
                        down.consume()
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                                ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            scrub = at(change.position.x)
                            change.consume()
                        }
                        // One seek, on release: the audio does not chase the finger pixel by pixel.
                        player.seekTo(((scrub ?: at(down.position.x)) * duration).toLong())
                        scrub = null
                    }
                },
        ) {
            val y = size.height / 2f
            val stroke = 4.dp.toPx()
            val radius = 6.dp.toPx()
            val filled = (size.width * shown).coerceIn(0f, size.width)
            drawLine(trackColor, Offset(0f, y), Offset(size.width, y), stroke, StrokeCap.Round)
            if (filled > 0f) {
                // The glow is the sheet's box-shadow, drawn as a wider pass of the same accent.
                drawLine(scheme.primary.copy(alpha = 0.28f), Offset(0f, y), Offset(filled, y), 12.dp.toPx(), StrokeCap.Round)
                drawLine(scheme.primary, Offset(0f, y), Offset(filled, y), stroke, StrokeCap.Round)
            }
            drawCircle(
                Color.White,
                radius,
                Offset(filled.coerceIn(radius, (size.width - radius).coerceAtLeast(radius)), y),
            )
        }
    }
    // Times: padding 0 26px, margin-top 6px. The page already pads 20, so 6 more each side.
    val shownMs = if (scrub != null) (shown * duration).toLong() else position
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp, start = 6.dp, end = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(CatalogMap.fmt(shownMs), style = TimeStyle, color = scheme.onSurfaceVariant)
        Text(
            // The minus and the number are one left-to-right run: in Arabic the bidi algorithm
            // would otherwise move the hyphen to the wrong side of the digits.
            bidiLtr("-" + CatalogMap.fmt((duration - shownMs).coerceAtLeast(0L))),
            style = TimeStyle,
            color = scheme.onSurfaceVariant,
        )
    }
}

/**
 * One tap copies what the player recorded when playback died: several failures, the position and
 * buffer at each, the error code and the age of the stream URL. It exists because the cut only
 * happens on his phone, and the only way that reaches a fix is as text he can paste.
 */
@Composable
private fun CopyDiagnosticsRow() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val tap = rememberTap()
    val scheme = ui.feice.mochi.theme.MochiTheme.colorScheme
    var copied by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    com.youssef.mochimusic.components.GlassCard(
        androidx.compose.ui.Modifier.fillMaxWidth(),
        corner = 12.dp,
    ) {
        androidx.compose.foundation.layout.Box(
            androidx.compose.ui.Modifier
                .fillMaxWidth()
                .clickable {
                    tap.tap()
                    runCatching {
                        val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(
                            android.content.ClipData.newPlainText(
                                "Mochi playback record",
                                com.youssef.mochimusic.audio.PlaybackDiagnostics.text(),
                            ),
                        )
                        copied = true
                    }
                }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            contentAlignment = androidx.compose.ui.Alignment.CenterStart,
        ) {
            ui.feice.mochi.basic.Text(
                if (copied) {
                    stringResource(R.string.player_copy_done)
                } else {
                    stringResource(R.string.player_copy_details)
                },
                style = TrackMetaStyle,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

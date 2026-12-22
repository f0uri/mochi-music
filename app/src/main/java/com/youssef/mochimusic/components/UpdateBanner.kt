package com.youssef.mochimusic.components

import com.youssef.mochimusic.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.PosterTitleStyle
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiRoundedRectangle

/** What the update banner is doing right now. It never returns to Idle on a failure. */
internal sealed interface UpdateBannerState {
    data object Idle : UpdateBannerState
    data class Downloading(val label: String) : UpdateBannerState
    data class Failed(val label: String) : UpdateBannerState
}

/**
 * Floating update notice, same treatment as the user's other apps.
 *
 * The trailing control says what it will do: install, show progress, or open the release page
 * when the download failed. A tap that cannot do anything says why instead of doing nothing.
 */
@Composable
internal fun UpdateBanner(
    version: String,
    state: UpdateBannerState,
    onInstall: () -> Unit,
    onOpenRelease: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tap = rememberTap()
    val source = remember { MutableInteractionSource() }
    val failed = state is UpdateBannerState.Failed
    // The design tints this pane instead of leaving it neutral: green glass on the happy path,
    // the same green pushed to red when the download failed. The frost and the hairline are the
    // card's, so it still reads as glass over the wash and not as a sticker.
    val veil = if (failed) {
        Brush.linearGradient(
            listOf(Color(0xFFE0523F).copy(alpha = 0.90f), Color(0xFFC33F2E).copy(alpha = 0.82f)),
        )
    } else {
        Brush.linearGradient(
            listOf(Color(0xFF34C759).copy(alpha = 0.86f), Color(0xFF28B450).copy(alpha = 0.74f)),
        )
    }
    val message = when (state) {
        is UpdateBannerState.Idle -> stringResource(R.string.update_available, version)
        is UpdateBannerState.Downloading -> state.label
        is UpdateBannerState.Failed -> state.label
    }
    val action = when (state) {
        is UpdateBannerState.Idle -> stringResource(R.string.update_install)
        is UpdateBannerState.Downloading -> null
        is UpdateBannerState.Failed -> stringResource(R.string.update_open_release)
    }

    GlassCard(modifier.fillMaxWidth(), corner = 18.dp, tint = veil) {
    Row(
        Modifier
            .clickable(interactionSource = source, indication = null) {
                tap.tap()
                if (failed) onOpenRelease() else onInstall()
            }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MochiLucideIcon(
            if (failed) "alert-circle" else "arrow-down",
            tint = Color.White,
            size = 16.dp,
        )
        Spacer(Modifier.width(9.dp))
        Text(
            message,
            style = PosterTitleStyle,
            color = Color.White,
            modifier = Modifier.weight(1f),
        )
        if (action != null) {
            Spacer(Modifier.width(9.dp))
            Row(
                Modifier
                    .clip(MochiRoundedRectangle(10.dp))
                    .background(Color.White)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(action, style = PosterTitleStyle, color = if (failed) Color(0xFF8C2A1C) else Color(0xFF0B7A32))
            }
        }
    }
    }
}

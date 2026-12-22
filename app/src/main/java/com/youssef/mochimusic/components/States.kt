package com.youssef.mochimusic.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.R
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.Text
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

/** Shown when the catalog cannot be reached. The rest of the screen still draws. */
@Composable
internal fun RetryCard(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tap = rememberTap()
    val scheme = MochiTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    GlassCard(modifier.fillMaxWidth(), corner = 18.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(interactionSource = source, indication = null) {
                    tap.tap()
                    onRetry()
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.load_failed),
                style = MochiTheme.textStyles.subhead,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier
                    .clip(MochiRoundedRectangle(10.dp))
                    .background(scheme.primary.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    stringResource(R.string.retry),
                    style = MochiTheme.textStyles.footnote,
                    color = scheme.primary,
                )
            }
        }
    }
}

/** Placeholder shelf shown while the first page loads: no spinner, no empty gap. */
@Composable
internal fun SkeletonGrid(rows: Int = 2, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(rows) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                repeat(2) {
                    SkeletonCard(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SkeletonCard(modifier: Modifier = Modifier, radius: Dp = 16.dp) {
    val scheme = MochiTheme.colorScheme
    Box(
        modifier
            .height(210.dp)
            .clip(MochiRoundedRectangle(radius))
            .background(scheme.onSurface.copy(alpha = 0.06f)),
    )
}

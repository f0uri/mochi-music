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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.PosterTitleStyle
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiRoundedRectangle

/** Floating green update notice, same treatment as the user's other apps. */
@Composable
internal fun UpdateBanner(
    version: String,
    onInstall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tap = rememberTap()
    val source = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .shadow(18.dp, MochiRoundedRectangle(18.dp))
            .clip(MochiRoundedRectangle(18.dp))
            .background(Color(0xFF34C759))
            .clickable(interactionSource = source, indication = null) {
                tap.tap()
                onInstall()
            }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MochiLucideIcon("arrow-down", tint = Color.White, size = 16.dp)
        Spacer(Modifier.width(9.dp))
        Text(
            stringResource(R.string.update_available, version),
            style = PosterTitleStyle,
            color = Color.White,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(9.dp))
        Row(
            Modifier
                .clip(MochiRoundedRectangle(10.dp))
                .background(Color.White)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(stringResource(R.string.update_install), style = PosterTitleStyle, color = Color(0xFF0B7A32))
        }
    }
}

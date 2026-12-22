package com.youssef.mochimusic.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.PosterMetaStyle
import com.youssef.mochimusic.PosterTitleStyle
import com.youssef.mochimusic.R
import com.youssef.mochimusic.components.GlassCard
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiSheetContent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.MochiTheme

/**
 * Share, showing exactly what leaves the phone: the handle and the real releases link.
 *
 * There is no web profile, so it says so instead of inventing a profile URL. Copy and Share via
 * are the only two actions, both on the same pair of values.
 */
@Composable
internal fun ShareSheet(
    handle: String,
    link: String,
    onCopy: () -> Unit,
    onShareVia: () -> Unit,
    onClose: () -> Unit,
) {
    val tap = rememberTap()
    val scheme = MochiTheme.colorScheme

    MochiSheetHeader(
        title = stringResource(R.string.share_title),
        actions = {
            MochiBarButton(stringResource(R.string.action_done), onClick = { tap.tap(); onClose() })
        },
    )

    MochiSheetContent {
        Text(
            stringResource(R.string.share_what_leaves),
            style = PosterMetaStyle,
            color = scheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        GlassCard(Modifier.fillMaxWidth(), corner = 18.dp) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Text("@" + handle, style = PosterTitleStyle, color = scheme.onSurface)
                Spacer(Modifier.height(4.dp))
                Text(link, style = PosterMetaStyle, color = scheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.share_no_web_profile),
            style = PosterMetaStyle,
            color = scheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassCard(Modifier.weight(1f), corner = 18.dp) {
                Row(
                    Modifier.fillMaxWidth().clickable { tap.tap(); onCopy() }.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MochiLucideIcon("copy", tint = scheme.onSurface, size = 15.dp)
                    Spacer(Modifier.height(0.dp))
                    Text(
                        stringResource(R.string.share_copy_link),
                        style = PosterTitleStyle,
                        color = scheme.onSurface,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
            GlassCard(Modifier.weight(1f), corner = 18.dp) {
                Row(
                    Modifier.fillMaxWidth().clickable { tap.tap(); onShareVia() }.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MochiLucideIcon("share", tint = scheme.onSurface, size = 15.dp)
                    Text(
                        stringResource(R.string.share_via),
                        style = PosterTitleStyle,
                        color = scheme.onSurface,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

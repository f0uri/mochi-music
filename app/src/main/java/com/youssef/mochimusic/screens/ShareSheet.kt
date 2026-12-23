package com.youssef.mochimusic.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.youssef.mochimusic.R
import com.youssef.mochimusic.bidiHandle
import com.youssef.mochimusic.bidiLtr
import com.youssef.mochimusic.components.GlassCard
import com.youssef.mochimusic.initialsOf
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiSheetContent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

/**
 * Share, drawn the way the sheet draws it (A-profile-share-*-ar.html): the account in a card, the
 * exact payload it would send in a second card, the two actions as list rows, and the sheet's own
 * note underneath.
 *
 * There is no web profile, so it says so instead of inventing a profile URL. The payload card is
 * the truth about what leaves the phone: the handle and the real releases link.
 */
@Composable
internal fun ShareSheet(
    handle: String,
    link: String,
    onCopy: () -> Unit,
    onShareVia: () -> Unit,
    onClose: () -> Unit,
    displayName: String = "",
    photoUrl: String? = null,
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
        // The account, as the sheet's first card draws it: 40dp avatar, name, handle.
        if (displayName.isNotBlank()) {
            GlassCard(Modifier.fillMaxWidth(), corner = 20.dp) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        scheme.primary.copy(alpha = 0.70f),
                                        scheme.primary.copy(alpha = 0.34f),
                                    ),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (photoUrl != null) {
                            AsyncImage(
                                model = photoUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Text(
                                initialsOf(displayName),
                                style = TextStyle(fontSize = 16.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                        }
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            displayName,
                            style = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold),
                            color = scheme.onSurface,
                            maxLines = 1,
                        )
                        Text(
                            bidiHandle(handle),
                            style = TextStyle(fontSize = 11.5.sp, lineHeight = 15.sp, fontWeight = FontWeight.Normal),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(Modifier.height(9.dp))
        }

        // The payload: the handle with the sheet's "on Mochi Music", then the link, both LTR.
        Column(
            Modifier
                .fillMaxWidth()
                .clip(MochiRoundedRectangle(18.dp))
                .background(Color(0x1F78788C))
                .border(1.dp, if (scheme.isDark) Color.White.copy(alpha = 0.17f) else Color.White, MochiRoundedRectangle(18.dp))
                .padding(horizontal = 13.dp, vertical = 11.dp),
        ) {
            Text(
                bidiHandle(handle) + " " + stringResource(R.string.share_on_mochi),
                style = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                bidiLtr(link),
                style = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal),
                color = scheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(10.dp))
        MochiListSection {
            MochiListRow(
                title = stringResource(R.string.share_copy_link),
                leading = { MochiLucideIcon("copy", tint = scheme.onSurface, size = 15.dp) },
                onClick = { tap.tap(); onCopy() },
            )
            MochiListRow(
                title = stringResource(R.string.share_via),
                leading = { MochiLucideIcon("share", tint = scheme.onSurface, size = 15.dp) },
                onClick = { tap.tap(); onShareVia() },
            )
        }

        Spacer(Modifier.height(10.dp))
        // Centred through the style, because the library's Text has no textAlign parameter.
        Text(
            stringResource(R.string.share_no_web_profile),
            style = TextStyle(
                fontSize = 10.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
            ),
            color = scheme.onSurfaceVariant.copy(alpha = 0.60f),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        )
        Spacer(Modifier.height(20.dp))
    }
}

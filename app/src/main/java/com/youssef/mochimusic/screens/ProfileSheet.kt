package com.youssef.mochimusic.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.BuildConfig
import com.youssef.mochimusic.auth.Account
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.MochiAvatar
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiSheetContent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiTheme

@Composable
internal fun ProfileSheet(
    account: Account?,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onClose: () -> Unit,
) {
    val tap = rememberTap()

    MochiSheetHeader(
        title = "Account",
        actions = {
            MochiBarButton("Done", onClick = { tap.tap(); onClose() })
        },
    )

    MochiSheetContent {
        MochiListSection {
            if (account == null) {
                MochiListRow(
                    title = "Sign in with Google",
                    leading = {
                        MochiLucideIcon(
                            "user-round",
                            tint = MochiTheme.colorScheme.onSurfaceVariant,
                            size = 17.dp,
                        )
                    },
                    chevron = true,
                    onClick = { tap.tap(); onSignIn() },
                )
            } else {
                MochiListRow(
                    title = account.displayName,
                    subtitle = account.email,
                    leading = { MochiAvatar(initials = account.initial, size = 34.dp) },
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        MochiListSection(header = "Playback") {
            MochiListRow(title = "Streaming quality", value = "Lossless", chevron = true, onClick = { tap.tap() })
            MochiListRow(title = "Downloads", value = "Off", chevron = true, onClick = { tap.tap() })
            MochiListRow(title = "Equaliser", value = "Off", chevron = true, onClick = { tap.tap() })
        }

        MochiListSection {
            MochiListRow(
                title = "About",
                value = BuildConfig.VERSION_NAME,
                chevron = true,
                onClick = { tap.tap() },
            )
        }

        if (account != null) {
            MochiListSection {
                MochiListRow(
                    title = "Sign out",
                    destructive = true,
                    onClick = { tap.reject(); onSignOut() },
                )
            }
        }
    }
}

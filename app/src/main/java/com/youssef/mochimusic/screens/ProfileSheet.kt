package com.youssef.mochimusic.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.BuildConfig
import com.youssef.mochimusic.LocaleStore
import com.youssef.mochimusic.R
import com.youssef.mochimusic.auth.Account
import com.youssef.mochimusic.data.SyncState
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.MochiAvatar
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiSheetContent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiTheme

@Composable
internal fun ProfileSheet(
    account: Account?,
    syncState: SyncState,
    language: String,
    onSyncChange: (Boolean) -> Unit,
    onOpenLanguage: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onOpenProfile: () -> Unit = {},
    displayName: String = "",
    handle: String = "f0uri",
    onClose: () -> Unit,
) {
    val tap = rememberTap()
    val scheme = MochiTheme.colorScheme
    val profileTitle = stringResource(R.string.profile_title)

    MochiSheetHeader(
        title = stringResource(R.string.account_title),
        actions = {
            MochiBarButton(stringResource(R.string.action_done), onClick = { tap.tap(); onClose() })
        },
    )

    MochiSheetContent {
        MochiListSection {
            if (account == null) {
                // A guest has no profile, no handle and no counters. Signing in is the only
                // way in, so it is the first and only row here.
                MochiListRow(
                    title = stringResource(R.string.account_sign_in),
                    leading = { com.youssef.mochimusic.components.GoogleMark(size = 18.dp) },
                    chevron = true,
                    onClick = { tap.tap(); onSignIn() },
                )
            } else {
                MochiListRow(
                    title = if (displayName.isBlank()) profileTitle else displayName,
                    subtitle = com.youssef.mochimusic.bidiHandle(handle),
                    leading = { com.youssef.mochimusic.components.GoogleMark(size = 18.dp) },
                    chevron = true,
                    onClick = { tap.tap(); onOpenProfile() },
                )
                // The address is not printed anywhere in the app: the row above already says who
                // this is, and an email on screen reads as if the sign-in had not taken.
                MochiListRow(
                    title = stringResource(R.string.account_signed_in_as),
                    subtitle = if (displayName.isBlank()) account.displayName else displayName,
                    leading = { MochiAvatar(initials = account.initial, size = 34.dp) },
                )
            }
        }

        if (account != null) {
            MochiListSection(header = stringResource(R.string.account_section_library), footer = syncHint(syncState)) {
                MochiListRow(
                    title = stringResource(R.string.account_sync),
                    trailing = {
                        MochiSwitch(
                            checked = syncState !is SyncState.Off,
                            onCheckedChange = { tap.tap(); onSyncChange(it) },
                        )
                    },
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        MochiListSection(header = stringResource(R.string.account_section_playback)) {
            MochiListRow(
                title = stringResource(R.string.account_quality),
                value = stringResource(R.string.account_quality_value),
                chevron = true,
                onClick = { tap.tap() },
            )
            MochiListRow(
                title = stringResource(R.string.account_downloads),
                value = stringResource(R.string.account_off),
                chevron = true,
                onClick = { tap.tap() },
            )
            MochiListRow(
                title = stringResource(R.string.account_equaliser),
                value = stringResource(R.string.account_off),
                chevron = true,
                onClick = { tap.tap() },
            )
        }

        MochiListSection {
            MochiListRow(
                title = stringResource(R.string.language_title),
                value = stringResource(
                    if (language == LocaleStore.ARABIC) R.string.language_arabic else R.string.language_english,
                ),
                chevron = true,
                onClick = { tap.tap(); onOpenLanguage() },
            )
            MochiListRow(
                title = stringResource(R.string.account_about),
                value = BuildConfig.VERSION_NAME,
                chevron = true,
                onClick = { tap.tap() },
            )
        }

        if (account != null) {
            MochiListSection {
                MochiListRow(
                    title = stringResource(R.string.account_sign_out),
                    destructive = true,
                    onClick = { tap.reject(); onSignOut() },
                )
            }
        }

        // Temporary, and deliberately quiet: one line saying what the cover loader actually
        // did, so a card that will not draw can explain itself in a screenshot. It comes out
        // as soon as the cover defect is understood.
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(
                R.string.covers_diagnostic,
                com.youssef.mochimusic.CoverStats.loaded,
                com.youssef.mochimusic.CoverStats.failed,
                com.youssef.mochimusic.CoverStats.lastError?.let { com.youssef.mochimusic.bidiLtr("(" + it.take(48) + ")") } ?: "",
            ),
            style = com.youssef.mochimusic.PosterMetaStyle,
            color = MochiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.padding(horizontal = 18.dp),
        )
    }
}

@Composable
private fun syncHint(state: SyncState): String? = when (state) {
    is SyncState.Off -> null
    is SyncState.NeedsConsent -> stringResource(R.string.sync_consent)
    is SyncState.Syncing -> stringResource(R.string.sync_syncing)
    is SyncState.Synced -> stringResource(R.string.sync_synced)
    is SyncState.Failed -> when (state.message) {
        "cloud" -> stringResource(R.string.sync_failed_cloud)
        "signin" -> stringResource(R.string.sync_failed_signin)
        "denied" -> stringResource(R.string.sync_failed_denied)
        "network" -> stringResource(R.string.sync_failed_network)
        else -> stringResource(R.string.sync_failed_generic)
    }
}

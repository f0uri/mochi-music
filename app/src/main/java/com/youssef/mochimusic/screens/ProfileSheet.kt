package com.youssef.mochimusic.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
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
import com.youssef.mochimusic.components.GlassListRow
import com.youssef.mochimusic.components.GlassListSection
import ui.feice.mochi.basic.Text
import com.youssef.mochimusic.components.GlassSwitch
import ui.feice.mochi.icons.MochiLucideIcon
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
    val context = androidx.compose.ui.platform.LocalContext.current
    var reportsOn by remember { mutableStateOf(com.youssef.mochimusic.data.ErrorLog.isEnabled(context)) }

        GlassListSection {
            if (account == null) {
                // A guest has no profile, no handle and no counters. Signing in is the only
                // way in, so it is the first and only row here.
                GlassListRow(
                    title = stringResource(R.string.account_sign_in),
                    leading = { com.youssef.mochimusic.components.GoogleMark(size = 18.dp) },
                    chevron = true,
                    onClick = { tap.tap(); onSignIn() },
                )
            } else {
                GlassListRow(
                    title = if (displayName.isBlank()) profileTitle else displayName,
                    subtitle = com.youssef.mochimusic.bidiHandle(handle),
                    leading = { com.youssef.mochimusic.components.GoogleMark(size = 18.dp) },
                    chevron = true,
                    onClick = { tap.tap(); onOpenProfile() },
                )
                // The address is not printed anywhere in the app: the row above already says who
                // this is, and an email on screen reads as if the sign-in had not taken.
                GlassListRow(
                    title = stringResource(R.string.account_signed_in_as),
                    leading = { MochiAvatar(initials = account.initial, size = 34.dp) },
                )
            }
        }

        if (account != null) {
            GlassListSection(header = stringResource(R.string.account_section_library), footer = syncHint(syncState)) {
                GlassListRow(
                    title = stringResource(R.string.account_sync),
                    trailing = {
                        GlassSwitch(
                            checked = syncState !is SyncState.Off,
                            onCheckedChange = { tap.tap(); onSyncChange(it) },
                        )
                    },
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        GlassListSection {
            GlassListRow(
                title = stringResource(R.string.language_title),
                value = stringResource(
                    if (language == LocaleStore.ARABIC) R.string.language_arabic else R.string.language_english,
                ),
                chevron = true,
                onClick = { tap.tap(); onOpenLanguage() },
            )
            // The switch is his: on by default, off in one tap, and the subtitle says what
            // leaves the phone rather than leaving him to guess.
            GlassListRow(
                title = stringResource(R.string.account_error_reports),
                subtitle = stringResource(R.string.account_error_reports_footer),
                trailing = {
                    GlassSwitch(
                        checked = reportsOn,
                        onCheckedChange = {
                            tap.tap()
                            reportsOn = it
                            com.youssef.mochimusic.data.ErrorLog.setEnabled(it)
                        },
                    )
                },
            )
            // No chevron: it promised a page that does not exist. The version is the whole row.
            GlassListRow(
                title = stringResource(R.string.account_about),
                value = BuildConfig.VERSION_NAME,
            )
        }

        if (account != null) {
            GlassListSection {
                GlassListRow(
                    title = stringResource(R.string.account_sign_out),
                    destructive = true,
                    onClick = { tap.reject(); onSignOut() },
                )
            }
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

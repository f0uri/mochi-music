package com.youssef.mochimusic.screens

import androidx.compose.runtime.Composable
import com.youssef.mochimusic.LocaleStore
import com.youssef.mochimusic.R
import com.youssef.mochimusic.rememberTap
import androidx.compose.ui.res.stringResource
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiSheetContent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection

@Composable
internal fun LanguageSheet(
    current: String,
    onPick: (String) -> Unit,
    onClose: () -> Unit,
) {
    val tap = rememberTap()
    MochiSheetHeader(
        title = stringResource(R.string.language_title),
        actions = {
            MochiBarButton(stringResource(R.string.action_done), onClick = { tap.tap(); onClose() })
        },
    )
    MochiSheetContent {
        MochiListSection {
            MochiListRow(
                title = stringResource(R.string.language_arabic),
                checked = current == LocaleStore.ARABIC,
                onClick = { tap.tap(); onPick(LocaleStore.ARABIC) },
            )
            MochiListRow(
                title = stringResource(R.string.language_english),
                checked = current == LocaleStore.ENGLISH,
                onClick = { tap.tap(); onPick(LocaleStore.ENGLISH) },
            )
        }
    }
}

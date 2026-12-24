package com.youssef.mochimusic.screens

import androidx.compose.runtime.Composable
import com.youssef.mochimusic.LocaleStore
import com.youssef.mochimusic.R
import com.youssef.mochimusic.rememberTap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import com.youssef.mochimusic.components.GlassListRow
import com.youssef.mochimusic.components.GlassListSection
import com.youssef.mochimusic.components.SheetTitleRow
import ui.feice.mochi.icons.MochiLucideIcon

@Composable
internal fun LanguageSheet(
    current: String,
    onPick: (String) -> Unit,
    onClose: () -> Unit,
) {
    val tap = rememberTap()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SheetTitleRow(
            title = stringResource(R.string.language_title),
            doneLabel = stringResource(R.string.action_done),
            onDone = { tap.tap(); onClose() },
        )
        // The app's glass rows, not the library's flat ones: every row in this app is the same
        // surface, and the check is drawn rather than left to the library's flat list.
        GlassListSection {
            GlassListRow(
                title = stringResource(R.string.language_arabic),
                trailing = if (current == LocaleStore.ARABIC) {
                    { MochiLucideIcon("check", size = 16.dp) }
                } else null,
                onClick = { tap.tap(); onPick(LocaleStore.ARABIC) },
            )
            GlassListRow(
                title = stringResource(R.string.language_english),
                trailing = if (current == LocaleStore.ENGLISH) {
                    { MochiLucideIcon("check", size = 16.dp) }
                } else null,
                onClick = { tap.tap(); onPick(LocaleStore.ENGLISH) },
            )
        }
    }
}

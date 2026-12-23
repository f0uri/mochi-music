package com.youssef.mochimusic.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.bidiLtr
import com.youssef.mochimusic.microStyle
import com.youssef.mochimusic.PosterMetaStyle
import com.youssef.mochimusic.PosterTitleStyle
import com.youssef.mochimusic.R
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiSheetContent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme

/**
 * Edit the profile. The name is the person's to change; the handle is not, because it belongs
 * to the Google account they signed in with and is what other people would see.
 *
 * Only reachable when signed in: the caller sends a guest to sign-in instead of opening this.
 */
@Composable
internal fun EditProfileSheet(
    displayName: String,
    handle: String,
    email: String,
    onSave: (String) -> Unit,
    onChangePhoto: () -> Unit = {},
    onChangeCover: () -> Unit = {},
    onClose: () -> Unit,
) {
    val tap = rememberTap()
    val scheme = MochiTheme.colorScheme
    var name by remember { mutableStateOf(displayName) }

    MochiSheetHeader(
        title = stringResource(R.string.edit_profile_title),
        actions = {
            MochiBarButton(stringResource(R.string.action_done), onClick = {
                tap.tap()
                onSave(name.trim())
                onClose()
            })
        },
    )

    MochiSheetContent {
        Text(
            stringResource(R.string.edit_profile_name_label),
            style = PosterTitleStyle,
            color = scheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        MochiTextField(
            value = name,
            onValueChange = { name = it.take(40) },
            placeholder = stringResource(R.string.edit_profile_name_placeholder),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(18.dp))
        // The two pictures the page shows. Each opens the system photo picker; the pick is copied
        // into the app so it is still there after a restart.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProfilePictureButton(
                label = stringResource(R.string.edit_profile_change_photo),
                onClick = { tap.tap(); onChangePhoto() },
                modifier = Modifier.weight(1f),
            )
            ProfilePictureButton(
                label = stringResource(R.string.edit_profile_change_cover),
                onClick = { tap.tap(); onChangeCover() },
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(18.dp))
        Text(
            stringResource(R.string.edit_profile_handle_label),
            style = PosterTitleStyle,
            color = scheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.youssef.mochimusic.components.LockMark(size = 14.dp, tint = scheme.onSurfaceVariant)
            Spacer(Modifier.width(7.dp))
            Text(
                com.youssef.mochimusic.bidiHandle(handle),
                style = PosterMetaStyle,
                color = scheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(5.dp))
        Column(Modifier.padding(start = 21.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(R.string.edit_profile_handle_locked),
                style = microStyle(),
                color = scheme.onSurfaceVariant,
            )
            // The address is a Latin run inside an Arabic line: pinned left to right so it is
            // not reordered around the note above it.
            Text(bidiLtr(email), style = microStyle(), color = scheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** One of the sheet's two picture buttons: glass, 40 high, a label and a glyph. */
@Composable
private fun ProfilePictureButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MochiTheme.colorScheme
    Box(
        modifier
            .height(40.dp)
            .clip(ui.feice.mochi.shape.MochiRoundedRectangle(20.dp))
            .background(scheme.onSurface.copy(alpha = 0.08f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ui.feice.mochi.icons.MochiLucideIcon("image", tint = scheme.onSurface, size = 14.dp)
            Spacer(Modifier.width(6.dp))
            Text(label, style = microStyle(), color = scheme.onSurface)
        }
    }
}

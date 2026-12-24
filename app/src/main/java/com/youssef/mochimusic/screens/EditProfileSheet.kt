package com.youssef.mochimusic.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import com.youssef.mochimusic.components.GlassTextField
import com.youssef.mochimusic.components.SheetTitleRow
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
    /** The verification mark, drawn where the header puts it: after the name in English, before it in Arabic. */
    verified: Boolean = false,
    onSave: (String) -> Unit,
    onChangePhoto: () -> Unit = {},
    onChangeCover: () -> Unit = {},
    onClose: () -> Unit,
) {
    val tap = rememberTap()
    val scheme = MochiTheme.colorScheme
    // Which edge the badge goes on inside the field: the same rule the header uses.
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current ==
        androidx.compose.ui.unit.LayoutDirection.Rtl
    var name by remember { mutableStateOf(displayName) }

    // The sheet's own content, drawn on the app's glass host rather than the library's opaque
    // panel: the panel, the field, the two buttons and the Done pill are all the same surface as
    // the bar now. He was right that this one had never been swept.
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SheetTitleRow(
            title = stringResource(R.string.edit_profile_title),
            doneLabel = stringResource(R.string.action_done),
            onDone = {
                tap.tap()
                onSave(name.trim())
                onClose()
            },
        )
        Text(
            stringResource(R.string.edit_profile_name_label),
            style = PosterTitleStyle,
            color = scheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        // The field holds exactly the name he edits - the emoji included, in the order it is stored,
        // which is the order both languages show it in: the name, then the emoji. The badge is not
        // text and cannot be characters in what he types, so it is drawn as a mark at the edge the
        // header puts it on: after the text in English, before it in Arabic.
        GlassTextField(
            value = name,
            onValueChange = { name = it.take(40) },
            placeholder = stringResource(R.string.edit_profile_name_placeholder),
            modifier = Modifier.fillMaxWidth(),
            leading = if (verified && rtl) {
                { com.youssef.mochimusic.components.VerifiedBadge(size = 15.dp) }
            } else null,
            trailing = if (verified && !rtl) {
                { com.youssef.mochimusic.components.VerifiedBadge(size = 15.dp) }
            } else null,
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
    // A row on a sheet, not a glass surface. The research is explicit about this one - rows on
    // glass take a flat fill and a hairline, never glass on glass - and his screenshot is what
    // happens when it is ignored: two white bars with an invisible label, because a glass card on
    // a glass sheet over a pale cover is a pane of its own over a pane. The fill and the hairline
    // are the ink's own colour, so they follow the pane like the label does.
    Row(
        modifier
            .height(40.dp)
            .clip(ui.feice.mochi.shape.MochiRoundedRectangle(20.dp))
            .background(scheme.onSurface.copy(alpha = 0.06f))
            .border(1.dp, scheme.onSurface.copy(alpha = 0.08f), ui.feice.mochi.shape.MochiRoundedRectangle(20.dp))
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        ui.feice.mochi.icons.MochiLucideIcon("image", tint = scheme.onSurface, size = 14.dp)
        Spacer(Modifier.width(6.dp))
        Text(label, style = microStyle(), color = scheme.onSurface)
    }
}

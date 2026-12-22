package com.youssef.mochimusic.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.BigTitleStyle
import com.youssef.mochimusic.R
import com.youssef.mochimusic.TrackMetaStyle
import com.youssef.mochimusic.components.GlassCard
import com.youssef.mochimusic.components.GoogleMark
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme

/**
 * First run only: the mark, the name, one line, then the two ways in.
 *
 * Nothing here nags. Choosing guest is a real choice: the app opens with no account chip and
 * no sync prompt, and signing in stays available from the account sheet afterwards.
 */
@Composable
internal fun EntryScreen(
    onSignIn: () -> Unit,
    onContinueAsGuest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tap = rememberTap()
    val scheme = MochiTheme.colorScheme

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // The launcher icon is an adaptive-icon XML, which cannot be loaded as a bitmap
            // (ImageDecoder refuses anything that is not a vector or a raster). So the mark is
            // composed here from the same pieces the icon is made of: the blue field and the
            // three-bar foreground vector.
            Box(
                Modifier
                    .size(84.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(19.dp))
                    .background(MochiTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                stringResource(R.string.app_name),
                style = BigTitleStyle,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.entry_tagline),
                style = TrackMetaStyle,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(30.dp))

            GlassCard(Modifier.fillMaxWidth(), corner = 20.dp) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { tap.tap(); onSignIn() }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    // Leading side, so it mirrors with the layout in Arabic.
                    GoogleMark(size = 18.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        stringResource(R.string.entry_sign_in_google),
                        style = TrackMetaStyle,
                        color = scheme.onSurface,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth(), corner = 20.dp) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clickable { tap.tap(); onContinueAsGuest() }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(R.string.entry_continue_guest),
                        style = TrackMetaStyle,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

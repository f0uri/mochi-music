package com.youssef.mochimusic.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.youssef.mochimusic.R
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

// tokens.md section 6: the bar is 274 x 62 at radius 31 and sits 24 above the bottom edge; each
// tab is 86 x 50 at radius 25; the label is 10/600.
/** The bar's drawn height, tokens.md section 6. */
internal val NavBarHeight = 62.dp

/**
 * The bar's gap above the bottom edge: the sheet's 24, measured above the system's own
 * navigation inset rather than from the raw window bottom. The sheet's frame draws its home
 * indicator inside that 24, so on a gesture-nav phone the 24 goes above the gesture area.
 */
internal val NavBarBottomGap = 24.dp

private val NavLabelStyle = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold)

/**
 * The sheet's nav bar, ours rather than the library's.
 *
 * The sheet draws a glass bar that frosts the wash behind it. MochiTabScaffold's own bar is a
 * plain translucent surface drawn wider than the sheet's 274, so the poster art behind it read
 * straight through. This is the sheet: the bar is a GlassCard, so it samples the wash the way
 * every other card does, and the tabs are the sheet's sizes.
 */
@Composable
internal fun MochiNavBar(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MochiTheme.colorScheme
    val tap = rememberTap()
    val entries = listOf(
        stringResource(R.string.tab_home) to "house",
        stringResource(R.string.tab_search) to "search",
        stringResource(R.string.tab_library) to "library",
    )
    GlassCard(modifier.width(274.dp).height(NavBarHeight), corner = 31.dp) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            entries.forEachIndexed { index, entry ->
                val active = index == selected
                Column(
                    Modifier
                        .width(86.dp)
                        .height(50.dp)
                        .clip(MochiRoundedRectangle(25.dp))
                        .then(
                            if (active) {
                                Modifier
                                    .background(scheme.primary.copy(alpha = 0.16f))
                                    .border(
                                        1.dp,
                                        scheme.primary.copy(alpha = 0.30f),
                                        MochiRoundedRectangle(25.dp),
                                    )
                            } else {
                                Modifier
                            },
                        )
                        .clickable {
                            tap.tick()
                            onSelect(index)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    MochiLucideIcon(
                        entry.second,
                        tint = if (active) scheme.primary else scheme.onSurfaceVariant,
                        size = 20.dp,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        entry.first,
                        style = NavLabelStyle,
                        color = if (active) scheme.primary else scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

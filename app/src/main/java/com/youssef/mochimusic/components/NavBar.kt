package com.youssef.mochimusic.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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

/**
 * The bar's drawn height. The sheet draws 62 in a 274-wide capsule; the library's own bar, which
 * is what he liked and what he asked for back, is the same height across the width of the screen.
 */
internal val NavBarHeight = 62.dp

/**
 * The bar's gap above the bottom edge. The library's bar floats 8 above the bottom of the
 * content area (v0.6.4's BarMargin), and this keeps that, measured above the system's own
 * navigation inset so a gesture-nav phone does not push it under the home indicator.
 */
internal val NavBarBottomGap = 8.dp

private val NavLabelStyle = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold)

/**
 * The library's bar, wide.
 *
 * This went out at 274 wide in v0.7.0 because the sheet draws that capsule, and that was a
 * reading of the sheet rather than an instruction: he liked the library's own bar across the
 * width of the screen, so that is what this is again. Full width, the same 62 high, the same
 * glass surface and the same three tabs, each taking an equal share of the width instead of a
 * fixed 86.
 */
@Composable
internal fun MochiNavBar(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    haze: dev.chrisbanes.haze.HazeState? = null,
) {
    val scheme = MochiTheme.colorScheme
    val tap = rememberTap()
    val entries = listOf(
        stringResource(R.string.tab_home) to "house",
        stringResource(R.string.tab_search) to "search",
        stringResource(R.string.tab_library) to "library",
    )
    GlassCard(
        modifier.fillMaxWidth().height(NavBarHeight),
        corner = 31.dp,
        // The haze stays: it is what makes this pane glass rather than a tinted capsule. Nothing
        // about the bar's shape, fill or movement is touched.
        haze = haze,
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            entries.forEachIndexed { index, entry ->
                val active = index == selected
                Column(
                    Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clip(MochiRoundedRectangle(25.dp))
                        // v0.6.4's rendering, which he picked: a plain grey fill on the active
                        // tab, no outline, neutral labels. The blue pill with a blue border was
                        // what made the bar read as a different bar.
                        .then(
                            if (active) {
                                Modifier.background(scheme.onSurface.copy(alpha = 0.08f))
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
                        tint = if (active) scheme.onSurface else scheme.onSurfaceVariant,
                        size = 20.dp,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        entry.first,
                        style = NavLabelStyle,
                        color = if (active) scheme.onSurface else scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

package com.youssef.mochimusic.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.Text

/**
 * A display name with its verification badge, drawn in one place so the order is decided once.
 *
 * His report was that the badge and the emoji came before the name. The badge is the part this
 * decides: it follows the name, and the row lays the two out in the reading direction, so it is
 * after the name in Arabic and in English. The emoji is *not* moved: it stays exactly where the
 * name has it, because that is where he typed it, and pulling emoji out of the string and putting
 * them back at the end broke skin-tone modifiers and keycap sequences, which are not single
 * codepoints and lose their base when they are separated.
 *
 * The weight is on the name's own Text, not on the row: a long name has to ellipsize inside the
 * space it has, not push the badge off the end of the screen.
 */
@Composable
internal fun NameWithBadge(
    name: String,
    verified: Boolean,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    badgeSize: Dp = 17.dp,
    maxLines: Int = 2,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            name,
            style = style,
            color = color,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (verified) {
            Spacer(Modifier.width(5.dp))
            VerifiedBadge(size = badgeSize, modifier = Modifier.padding(top = 3.dp))
        }
    }
}

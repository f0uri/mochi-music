package com.youssef.mochimusic.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.Text

/**
 * A display name with its verification badge and its emojis, drawn in one place so the order is
 * decided once.
 *
 * His report: with the name in Arabic the emoji comes before the name but the badge does not, so
 * the two resolve differently in the same row. The cause is that the emoji is inside the name's
 * own string and the badge is a separate composable, so bidi places the emoji by the paragraph's
 * rules while the badge is laid out by the row. Both are separate from the text here: the name
 * first, then the badge, then the emojis, and the row lays them out in the reading direction, so
 * the order is the same in Arabic and in English.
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
    val (text, emoji) = remember(name) { splitEmoji(name) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            style = style,
            color = color,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
        if (verified) {
            Spacer(Modifier.width(5.dp))
            VerifiedBadge(size = badgeSize, modifier = Modifier.padding(top = 3.dp))
        }
        if (emoji.isNotEmpty()) {
            Spacer(Modifier.width(4.dp))
            Text(emoji, style = style, color = color, maxLines = 1)
        }
    }
}

/**
 * The emojis in [raw], separated from its text, keeping the order they were written in.
 *
 * Emoji are Unicode "other symbol" codepoints, plus the two invisible joiners that hold a sequence
 * together, so a name written either way - emoji first as his own account has it, or emoji last -
 * comes back as its words and its emojis.
 */
internal fun splitEmoji(raw: String): Pair<String, String> {
    val text = StringBuilder()
    val emoji = StringBuilder()
    var i = 0
    while (i < raw.length) {
        val codePoint = raw.codePointAt(i)
        val symbol = Character.getType(codePoint) == Character.OTHER_SYMBOL.toInt()
        val joiner = codePoint == 0xFE0F || codePoint == 0x200D
        if (symbol || joiner) emoji.appendCodePoint(codePoint) else text.appendCodePoint(codePoint)
        i += Character.charCount(codePoint)
    }
    return text.toString().trim() to emoji.toString()
}

package com.youssef.mochimusic.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.Text

/**
 * A display name with its verification badge, drawn in one place so the order is decided once.
 *
 * His spec, in his words, and it is deliberately not symmetric:
 *
 * - Arabic: badge, then the name, then the emoji. Read right to left that is check, name, droplet.
 * - English: name, then the emoji, then the badge. Read left to right that is name, droplet, check.
 *
 * This is his second spec of the day: the first put the badge first in both languages, and after
 * seeing the shot he moved it to the end in English and left it at the front in Arabic. His
 * instruction, not a tidied rule: the emoji stays immediately after the name in both, and the
 * badge is the part that moves.
 *
 * The three parts are laid out explicitly for each language rather than left to the row's
 * direction or to bidi: a row that mirrors would put the badge at the far end in one of the two,
 * and bidi moves a neutral emoji by the paragraph's rules, which is how the emoji and the badge
 * ended up on different sides of the name in the first place.
 *
 * The emoji is never removed from what he typed - it is the same characters, drawn as their own
 * run so their place is decided here instead of by the text engine. They are taken as whole
 * codepoints, so a skin-tone modifier or a joined sequence stays with its base.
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
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val (emoji, words) = splitEmoji(name)
    // Left to right, always, so the order below is the order on screen in both languages.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            if (rtl) {
                // Arabic: the emoji is the last thing on the line, so it is drawn first in a
                // left-to-right row.
                if (emoji.isNotEmpty()) {
                    Text(emoji, style = style, color = color, maxLines = 1)
                    Spacer(Modifier.width(4.dp))
                }
                NameText(words, style, color, maxLines)
                if (verified) {
                    Spacer(Modifier.width(5.dp))
                    VerifiedBadge(size = badgeSize, modifier = Modifier.padding(top = 3.dp))
                }
            } else {
                // English: name, emoji, check.
                NameText(words, style, color, maxLines)
                if (emoji.isNotEmpty()) {
                    Spacer(Modifier.width(4.dp))
                    Text(emoji, style = style, color = color, maxLines = 1)
                }
                if (verified) {
                    Spacer(Modifier.width(5.dp))
                    VerifiedBadge(size = badgeSize, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
    }
}

@Composable
private fun RowScope.NameText(words: String, style: TextStyle, color: Color, maxLines: Int) {
    Text(
        words,
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f, fill = false),
    )
}

/** The emoji in a name, and the name without them, each in the order they were typed. */
private fun splitEmoji(name: String): Pair<String, String> {
    val emoji = StringBuilder()
    val rest = StringBuilder()
    var i = 0
    while (i < name.length) {
        val codePoint = name.codePointAt(i)
        if (isEmoji(codePoint)) emoji.appendCodePoint(codePoint) else rest.appendCodePoint(codePoint)
        i += Character.charCount(codePoint)
    }
    return emoji.toString() to rest.toString().trim().replace(Regex("\\s+"), " ")
}

private fun isEmoji(codePoint: Int): Boolean = when {
    codePoint in 0x1F000..0x1FAFF -> true   // pictographs, symbols, skin tones
    codePoint in 0x2600..0x27BF -> true     // misc symbols and dingbats
    codePoint in 0x2B00..0x2BFF -> true     // arrows and stars
    codePoint in 0x2190..0x21FF -> false    // arrows are text
    codePoint == 0xFE0F || codePoint == 0x200D -> true // variation selector, zero-width joiner
    codePoint == 0x20E3 -> true             // keycap
    else -> false
}

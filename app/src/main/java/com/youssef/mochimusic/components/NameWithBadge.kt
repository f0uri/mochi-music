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
 * His spec, in his words, third revision, and it is deliberately not symmetric:
 *
 * - English, left to right: name, emoji, badge.
 * - Arabic, left to right: badge, name, emoji.
 *
 * He has changed this three times and each time wrote the arrangement out himself. The two orders
 * are therefore transcribed, not derived, and they are not transformations of each other: reversing
 * English (name, emoji, badge) gives name, badge, emoji, which is not the Arabic order. Do not
 * "simplify" one into the other, and do not infer a rule that produces both - there is none, and
 * this is the fourth time the arrangement has been asked for. The three parts are laid out explicitly for each language rather than
 * left to the row's direction or to bidi, which is how the emoji and the badge ended up on the
 * wrong sides of the name in the first place.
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
                // Arabic, left to right: badge, name, emoji.
                if (verified) {
                    VerifiedBadge(size = badgeSize, modifier = Modifier.padding(top = 3.dp))
                    Spacer(Modifier.width(5.dp))
                }
                NameText(words, style, color, maxLines)
                if (emoji.isNotEmpty()) {
                    Spacer(Modifier.width(4.dp))
                    Text(emoji, style = style, color = color, maxLines = 1)
                }
            } else {
                // English, left to right: name, emoji, badge.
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

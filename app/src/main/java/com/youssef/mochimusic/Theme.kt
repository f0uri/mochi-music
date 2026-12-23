package com.youssef.mochimusic

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ui.feice.mochi.theme.MochiTextStyles
import ui.feice.mochi.theme.defaultTextStyles

// Type runs small on purpose: the Mochi iOS scale pulled down one step.
internal val TightTextStyles: MochiTextStyles = defaultTextStyles().copy(
    largeTitle = TextStyle(fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
    navTitle = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    body = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    subhead = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
    footnote = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal),
)

/** All-caps section label. */
internal val MicroStyle = TextStyle(
    fontSize = 10.sp,
    lineHeight = 12.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 0.9.sp,
)

/**
 * Whether the UI is running in Arabic.
 *
 * Read from the configuration the screen was composed with, not from Locale.getDefault(), because
 * the app sets its own locale in attachBaseContext and the default follows it.
 */
@Composable
internal fun isArabicUi(): Boolean =
    LocalConfiguration.current.locales[0].language == LocaleStore.ARABIC

/**
 * The micro label in the language on screen.
 *
 * tokens.md section 10: Arabic carries no letter-spacing on section labels, micro labels, chips
 * or the status bar, because tracking breaks a connected script. The 0.9sp is the sheet's Latin
 * value, so it stays for English and drops to nothing for Arabic.
 */
@Composable
internal fun microStyle(): TextStyle =
    if (isArabicUi()) MicroStyle.copy(letterSpacing = 0.sp) else MicroStyle

/**
 * A left-to-right run inside a possibly right-to-left line: a link, an email, a version string.
 *
 * Wrapped in LRI/PDI so the bidi algorithm keeps the run in reading order instead of reordering
 * its punctuation against the Arabic around it. The characters are invisible.
 */
internal fun bidiLtr(text: String): String = "\u2066" + text + "\u2069"

/**
 * The avatar's fallback when there is no photo, as the sheet draws it: "YM" for a Latin name,
 * one letter for an Arabic one (the sheet's own pair: "YM" and "ي").
 */
internal fun initialsOf(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return ""
    val first = words.first().first().toString()
    val arabic = words.any { word -> word.any { it in '\u0600'..'\u06FF' } }
    return if (arabic || words.size == 1) first.uppercase() else (first + words.last().first()).uppercase()
}

internal val PosterTitleStyle = TextStyle(
    fontSize = 12.sp,
    lineHeight = 15.sp,
    fontWeight = FontWeight.SemiBold,
)

internal val PosterMetaStyle = TextStyle(
    fontSize = 10.sp,
    lineHeight = 13.sp,
    fontWeight = FontWeight.Medium,
    letterSpacing = 0.1.sp,
)

internal val TrackTitleStyle = TextStyle(
    fontSize = 13.sp,
    lineHeight = 17.sp,
    fontWeight = FontWeight.SemiBold,
)

internal val TrackMetaStyle = TextStyle(
    fontSize = 11.sp,
    lineHeight = 14.sp,
    fontWeight = FontWeight.Normal,
)

internal val BigTitleStyle = TextStyle(
    fontSize = 19.sp,
    lineHeight = 23.sp,
    fontWeight = FontWeight.Bold,
)

internal val TimeStyle = TextStyle(
    fontSize = 9.sp,
    lineHeight = 11.sp,
    fontWeight = FontWeight.Medium,
    letterSpacing = 0.2.sp,
)

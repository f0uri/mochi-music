package com.youssef.mochimusic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ui.feice.mochi.ios.IosPalette
import ui.feice.mochi.ios.LocalIosPalette
import ui.feice.mochi.ios.iosControlPalette
import ui.feice.mochi.ios.iosColorScheme
import ui.feice.mochi.ios.iosMaterials
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiTextStyles
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.defaultTextStyles

/**
 * The type, with the app's one legibility mechanism built into the two styles that land on artwork.
 *
 * The library scaffold draws the page title and subtitle itself and takes no colour or shadow, so
 * the only way to protect them without giving up its scroll, blur and pull behaviour is to put the
 * protection in the style it reads. The halo is the same one `legibleOverBackground` gives the
 * profile's name over his cover - a soft shadow in the background's colour - so the app keeps one
 * mechanism rather than two, and a title over a wash gets exactly what the profile already has.
 *
 * It is invisible where the background is flat: a white halo on a pale page, a dark halo on a dark
 * one. It only shows where the type is over artwork, which is the point.
 */
internal fun haloTextStyles(base: MochiTextStyles, dark: Boolean): MochiTextStyles {
    val halo = if (dark) {
        androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f)
    } else {
        androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f)
    }
    val shadow = androidx.compose.ui.graphics.Shadow(color = halo, blurRadius = 10f)
    return base.copy(
        largeTitle = base.largeTitle.copy(shadow = shadow),
        subhead = base.subhead.copy(shadow = shadow),
    )
}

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

/**
 * The sheet's colours, pinned.
 *
 * The library generates its scheme from a key colour, and on Android the key comes from the
 * system accent, so on a phone whose accent is not blue the tab pill, the toggles, the links, the
 * update banner and the play button all move to that colour and the app stops looking like the
 * design. These are tokens.md section 1's own values, so the accent is the sheet's in every
 * install. Roles the sheet does not name (the containers, the surface ladder) stay as the library
 * generated them, because the sheet's page is the artwork wash rather than a flat colour.
 */
private fun sheetColorScheme(isDark: Boolean): MochiColorScheme {
    val accent = DebugFlags.accentOverride
        ?.let { Color(if (isDark) it.second else it.first) }
        ?: if (isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
    val label = if (isDark) Color(0xFFFFFFFF) else Color(0xFF0A0A0C)
    val label2 = if (isDark) Color(0xFFEBEBF5).copy(alpha = 0.62f) else Color(0xFF3C3C43).copy(alpha = 0.62f)
    val hair = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
    val red = Color(0xFFFF453A)
    return iosColorScheme(isDark, highContrast = false, pureBlackDark = true).copy(
        primary = accent,
        onPrimary = Color.White,
        primaryContainer = accent,
        onPrimaryContainer = Color.White,
        inversePrimary = accent,
        // "One accent only" (tokens.md section 1): nothing in this app is a second colour, so the
        // secondary and tertiary families follow the accent instead of a generated teal.
        secondary = accent,
        onSecondary = Color.White,
        secondaryContainer = accent,
        onSecondaryContainer = Color.White,
        tertiary = accent,
        onTertiary = Color.White,
        tertiaryContainer = accent,
        onTertiaryContainer = Color.White,
        surfaceTint = accent,
        onBackground = label,
        onSurface = label,
        onSurfaceVariant = label2,
        outline = hair,
        outlineVariant = hair,
        error = red,
        onError = Color.White,
    )
}

/**
 * The app's theme: [MochiIosTheme]'s body with the sheet's colour scheme pinned.
 *
 * MochiIosTheme builds its own scheme internally and takes no colour parameter, so the only way
 * to pin the accent is to compose the same pieces it composes, with the scheme replaced. This
 * mirrors its body exactly: the iOS control palette, the iOS system palette and the iOS glass
 * materials are all still provided, so switches, sheets and every glass surface are unchanged.
 */
@Composable
internal fun MochiAppTheme(isDark: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalMochiControlPalette provides iosControlPalette(isDark, highContrast = false),
        LocalIosPalette provides IosPalette.of(isDark, highContrast = false, pureBlackDark = true),
    ) {
        MochiTheme(
            colors = sheetColorScheme(isDark),
            textStyles = haloTextStyles(TightTextStyles, isDark),
            materials = iosMaterials(),
            content = content,
        )
    }
}

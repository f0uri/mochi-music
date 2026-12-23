package com.youssef.mochimusic.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import ui.feice.mochi.theme.MochiTheme

/**
 * His rule, the third standing one of the night: "some words are not visible, so make the type
 * adapt so it stays readable over any background."
 *
 * A word that sits over artwork, a wash or a glass surface carries its own protection, so it does
 * not depend on the cover happening to be pale or dark. One place, so a new screen cannot forget
 * it, and it works in both themes: in the dark theme the type is light and the protection is a
 * dark halo; in the light theme the type is dark and a dark halo would smear, so the halo is light
 * instead. Text on a surface that has no artwork behind it inherits that surface's contrast and
 * does not need this: the halo belongs where the background is variable.
 */
@Composable
internal fun legibleOverBackground(style: TextStyle): TextStyle {
    val dark = MochiTheme.colorScheme.isDark
    val halo = if (dark) {
        Color.Black.copy(alpha = 0.55f)
    } else {
        Color.White.copy(alpha = 0.85f)
    }
    return style.copy(shadow = Shadow(color = halo, blurRadius = 10f))
}

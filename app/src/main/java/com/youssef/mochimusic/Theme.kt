package com.youssef.mochimusic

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

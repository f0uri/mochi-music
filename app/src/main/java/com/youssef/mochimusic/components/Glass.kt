package com.youssef.mochimusic.components

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.HazeStyle

/**
 * The one place the glass is defined.
 *
 * A translucent fill with a hairline is not glass: it has to blur what is actually behind it.
 * The wash behind each screen is the haze source, and every capsule reads from it through this
 * state, so there is one blur in the app and no capsule can drift into being a grey box.
 */
internal val LocalHazeState = staticCompositionLocalOf { HazeState() }

/** Marks a layer as something the capsules can frost. */
internal fun Modifier.glassSource(): Modifier = hazeSource(LocalHazeState.current)

/** Frosts what is behind: the capsule's own surface. */
internal fun Modifier.glassEffect(): Modifier = hazeEffect(
    state = LocalHazeState.current,
    style = HazeStyle(blurRadius = 26.dp),
)

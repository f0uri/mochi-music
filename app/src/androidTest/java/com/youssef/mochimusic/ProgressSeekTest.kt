package com.youssef.mochimusic

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.youssef.mochimusic.audio.PlaybackProblem
import com.youssef.mochimusic.audio.PlayerApi
import com.youssef.mochimusic.audio.RepeatMode
import com.youssef.mochimusic.screens.NowPlayingScreen
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The progress capsule still seeks.
 *
 * Replacing a slider with a drawn capsule is exactly the kind of change that quietly loses
 * seeking: the picture looks right and the control does nothing. So the capsule is driven here
 * with a real touch, against a player that records what it was asked to do, and both the size
 * the sheet gives it and the position that reaches the player are asserted.
 *
 * No network and no catalog: the screen is composed directly, so this proves the control itself
 * rather than the app's ability to play.
 */
@RunWith(AndroidJUnit4::class)
class ProgressSeekTest {

    @get:Rule
    val rule = createComposeRule()

    private val durationMs = 200_000L
    private val density get() = InstrumentationRegistry.getInstrumentation()
        .targetContext.resources.displayMetrics.density

    @Test
    fun theCapsuleIsTheSheetsSize() {
        val player = RecordingPlayer(durationMs)
        compose(player)
        val height = capsuleBounds().height
        // tokens.md: the progress capsule is 26 high.
        assertEquals("capsule height is the sheet's 26dp", 26f * density, height, 2f)
    }

    @Test
    fun aTapJumpsTheTrack() {
        val player = RecordingPlayer(durationMs)
        compose(player)
        val bounds = capsuleBounds()
        rule.onNodeWithTag("progress_capsule").performTouchInput {
            click(Offset(bounds.width * 0.75f, bounds.height / 2f))
        }
        rule.waitForIdle()
        assertTrue("the capsule never asked the player to seek", player.seeks > 0)
        val expected = (durationMs * 0.75).toLong()
        assertTrue(
            "tapped at 75% and the player was sent to ${player.positionMs}, not about $expected",
            abs(player.positionMs - expected) < durationMs / 8,
        )
    }

    @Test
    fun aDragScrubsAndSeeksOnceOnRelease() {
        val player = RecordingPlayer(durationMs)
        compose(player)
        val bounds = capsuleBounds()
        rule.onNodeWithTag("progress_capsule").performTouchInput {
            swipe(
                start = Offset(bounds.width * 0.20f, bounds.height / 2f),
                end = Offset(bounds.width * 0.60f, bounds.height / 2f),
                durationMillis = 300,
            )
        }
        rule.waitForIdle()
        assertEquals("a drag should end in one seek, not one per pixel", 1, player.seeks)
        val expected = (durationMs * 0.60).toLong()
        assertTrue(
            "dragged to 60% and the player was sent to ${player.positionMs}, not about $expected",
            abs(player.positionMs - expected) < durationMs / 8,
        )
    }

    /** The capsule's box in the root, in pixels, asked of the semantics tree itself. */
    private fun capsuleBounds() = rule.onNodeWithTag("progress_capsule").fetchSemanticsNode().boundsInRoot

    private fun compose(player: PlayerApi) {
        rule.setContent {
            MochiAppTheme(isDark = true) {
                NowPlayingScreen(
                    player = player,
                    liked = emptySet(),
                    onToggleLike = {},
                    onCollapse = {},
                    onOpenQueue = {},
                )
            }
        }
        rule.waitForIdle()
    }

    /** A player that remembers where it was told to go. Nothing else here matters. */
    private class RecordingPlayer(override val durationMs: Long) : PlayerApi {
        override var positionMs: Long = 0L
        var seeks: Int = 0
        override val queue: List<Track> get() = emptyList()
        override val current: Track? get() = null
        override val isPlaying: Boolean get() = false
        override val shuffle: Boolean get() = false
        override val repeatMode: RepeatMode get() = RepeatMode.Off
        override val sourceName: String get() = "Gate"
        override val problem: PlaybackProblem? get() = null
        override val resolving: Boolean get() = false

        override fun play(track: Track, queue: List<Track>, sourceName: String) = Unit
        override fun toggle() = Unit
        override fun next() = Unit
        override fun previous() = Unit
        override fun seekTo(ms: Long) {
            positionMs = ms
            seeks++
        }
        override fun toggleShuffle() = Unit
        override fun cycleRepeat() = Unit
        override fun upNext(): List<Track> = emptyList()
        override fun retry() = Unit
    }
}

package com.youssef.mochimusic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import com.youssef.mochimusic.audio.PreviewPlayer
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * JVM composition timings. These are NOT device frame timings: there is no
 * emulator in CI. Each number is the time from swapping the content in to
 * composition + layout + draw being idle on the JVM renderer, after a warm-up
 * pass so class loading does not dominate. Written to
 * build/outputs/screenshots/perf.txt so it travels with the renders.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xhdpi")
class PerfTest {

    @get:Rule
    val rule = createComposeRule()

    private fun report(name: String, ms: Long) {
        val line = "$name=${ms}ms"
        println("PERF $line")
        val out = File("build/outputs/screenshots")
        out.mkdirs()
        File(out, "perf.txt").appendText(line + "\n")
    }

    /** Warms the renderer, then times the first composition of one screen. */
    private fun measure(name: String, content: @Composable () -> Unit) {
        val phase = mutableStateOf(0)
        rule.setContent {
            when (phase.value) {
                0 -> Box(Modifier.fillMaxSize())
                1 -> content()
                else -> Box(Modifier.fillMaxSize())
            }
        }
        rule.waitForIdle()
        phase.value = 1
        rule.waitForIdle()
        // Second pass: same composition cost with everything already loaded.
        phase.value = 2
        rule.waitForIdle()
        val start = System.nanoTime()
        phase.value = 1
        rule.waitForIdle()
        report(name, (System.nanoTime() - start) / 1_000_000)
    }

    @Test
    fun homeFirstComposition() = measure("home-first-composition") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = false, checkUpdates = false)
    }

    @Test
    fun searchFirstComposition() = measure("search-first-composition") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = false, initialTab = 1, checkUpdates = false)
    }

    @Test
    fun libraryFirstComposition() = measure("library-first-composition") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = false, initialTab = 2, checkUpdates = false)
    }

    @Test
    fun nowPlayingFirstComposition() = measure("now-playing-first-composition") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = false, startExpanded = true, checkUpdates = false)
    }
}

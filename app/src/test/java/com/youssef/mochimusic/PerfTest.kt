package com.youssef.mochimusic

import androidx.compose.runtime.Composable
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
 * emulator in CI. They measure how long the first composition of each screen
 * takes on the JVM renderer, which is the only thing this pipeline can measure
 * honestly. Written to build/outputs/screenshots/perf.txt so it travels with
 * the renders.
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

    private fun measure(name: String, content: @Composable () -> Unit) {
        // Warm up the JVM renderer so the number is not dominated by first-use class loading.
        rule.setContent { Warmup() }
        rule.waitForIdle()
        val start = System.nanoTime()
        rule.setContent { content() }
        rule.waitForIdle()
        report(name, (System.nanoTime() - start) / 1_000_000)
    }

    @Composable
    private fun Warmup() {
        MusicApp(player = PreviewPlayer(), dark = false, checkUpdates = false)
    }

    @Test
    fun homeFirstComposition() = measure("home-first-composition") {
        MusicApp(player = PreviewPlayer(), dark = false, checkUpdates = false)
    }

    @Test
    fun searchFirstComposition() = measure("search-first-composition") {
        MusicApp(player = PreviewPlayer(), dark = false, initialTab = 1, checkUpdates = false)
    }

    @Test
    fun libraryFirstComposition() = measure("library-first-composition") {
        MusicApp(player = PreviewPlayer(), dark = false, initialTab = 2, checkUpdates = false)
    }

    @Test
    fun nowPlayingFirstComposition() = measure("now-playing-first-composition") {
        MusicApp(player = PreviewPlayer(), dark = false, startExpanded = true, checkUpdates = false)
    }
}

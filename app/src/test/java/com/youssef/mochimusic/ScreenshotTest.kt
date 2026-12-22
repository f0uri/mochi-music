package com.youssef.mochimusic

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.youssef.mochimusic.audio.PreviewPlayer
import com.youssef.mochimusic.auth.PreviewAccount
import com.youssef.mochimusic.auth.PreviewAuthGateway
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders every screen on the JVM (Robolectric native graphics + Roborazzi).
 * No emulator, no device. PNGs land in app/build/outputs/screenshots.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xhdpi")
class ScreenshotTest {

    @get:Rule
    val rule = createComposeRule()

    private fun shoot(name: String, content: @Composable () -> Unit) {
        rule.setContent { content() }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_500)
        rule.waitForIdle()
        val out = File("build/outputs/screenshots")
        out.mkdirs()
        captureScreenRoboImage(File(out, "$name.png").path)
    }

    @Test
    fun homeLight() = shoot("01-home-light") {
        MusicApp(player = PreviewPlayer(), dark = false, checkUpdates = false)
    }

    @Test
    fun homeDark() = shoot("02-home-dark") {
        MusicApp(player = PreviewPlayer(), dark = true, checkUpdates = false)
    }

    @Test
    fun searchLight() = shoot("03-search-light") {
        MusicApp(player = PreviewPlayer(), dark = false, initialTab = 1, checkUpdates = false)
    }

    @Test
    fun searchDark() = shoot("04-search-dark") {
        MusicApp(player = PreviewPlayer(), dark = true, initialTab = 1, checkUpdates = false)
    }

    @Test
    fun searchResultsLight() = shoot("05-search-results-light") {
        MusicApp(player = PreviewPlayer(), dark = false, initialTab = 1, initialQuery = "no", checkUpdates = false)
    }

    @Test
    fun searchResultsDark() = shoot("06-search-results-dark") {
        MusicApp(player = PreviewPlayer(), dark = true, initialTab = 1, initialQuery = "no", checkUpdates = false)
    }

    @Test
    fun libraryLight() = shoot("07-library-light") {
        MusicApp(player = PreviewPlayer(), dark = false, initialTab = 2, checkUpdates = false)
    }

    @Test
    fun libraryDark() = shoot("08-library-dark") {
        MusicApp(player = PreviewPlayer(), dark = true, initialTab = 2, checkUpdates = false)
    }

    @Test
    fun libraryGridLight() = shoot("09-library-grid-light") {
        MusicApp(player = PreviewPlayer(), dark = false, initialTab = 2, initialLibraryGrid = true, checkUpdates = false)
    }

    @Test
    fun libraryGridDark() = shoot("10-library-grid-dark") {
        MusicApp(player = PreviewPlayer(), dark = true, initialTab = 2, initialLibraryGrid = true, checkUpdates = false)
    }

    @Test
    fun nowPlayingLight() = shoot("11-now-playing-light") {
        MusicApp(player = PreviewPlayer(), dark = false, startExpanded = true, checkUpdates = false)
    }

    @Test
    fun nowPlayingDark() = shoot("12-now-playing-dark") {
        MusicApp(player = PreviewPlayer(), dark = true, startExpanded = true, checkUpdates = false)
    }

    @Test
    fun queueLight() = shoot("13-queue-light") {
        MusicApp(player = PreviewPlayer(), dark = false, initialTab = 2, openQueueOnStart = true, checkUpdates = false)
    }

    @Test
    fun queueDark() = shoot("14-queue-dark") {
        MusicApp(player = PreviewPlayer(), dark = true, initialTab = 2, openQueueOnStart = true, checkUpdates = false)
    }

    @Test
    fun profileSignedOutLight() = shoot("15-profile-signed-out-light") {
        MusicApp(
            player = PreviewPlayer(),
            dark = false,
            initialTab = 2,
            openProfileOnStart = true,
            checkUpdates = false,
        )
    }

    @Test
    fun profileSignedOutDark() = shoot("16-profile-signed-out-dark") {
        MusicApp(
            player = PreviewPlayer(),
            dark = true,
            initialTab = 2,
            openProfileOnStart = true,
            checkUpdates = false,
        )
    }

    @Test
    fun profileSignedInLight() = shoot("17-profile-signed-in-light") {
        MusicApp(
            player = PreviewPlayer(),
            auth = PreviewAuthGateway(PreviewAccount),
            dark = false,
            initialTab = 2,
            openProfileOnStart = true,
            checkUpdates = false,
        )
    }

    /** Scrolled to the end: proves the footer clears the mini player and the tab bar. */
    @Test
    fun libraryScrolledLight() {
        rule.setContent {
            MusicApp(player = PreviewPlayer(), dark = false, initialTab = 2, checkUpdates = false)
        }
        rule.waitForIdle()
        rule.onNodeWithText("Sorted by recently added").performScrollTo()
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(800)
        rule.waitForIdle()
        val out = File("build/outputs/screenshots")
        out.mkdirs()
        captureScreenRoboImage(File(out, "18-library-scrolled-light.png").path)
    }
}

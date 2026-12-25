package com.youssef.mochimusic

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.youssef.mochimusic.audio.PlaybackProblem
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
        try {
            rule.setContent { content() }
        } catch (t: Throwable) {
            // Gradle hides test stdout, so the reason is written where the workflow can cat it.
            runCatching {
                val dir = File("build/outputs/screenshots").apply { mkdirs() }
                File(dir, "failures.txt").appendText("$name: " + t + "\n" + t.stackTraceToString() + "\n\n")
            }
            throw AssertionError("render of $name failed: " + t, t)
        }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_500)
        rule.waitForIdle()
        val out = File("build/outputs/screenshots")
        out.mkdirs()
        captureScreenRoboImage(File(out, "$name.png").path)
    }

    @Test
    fun homeLight() = shoot("01-home-light") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = false, checkUpdates = false)
    }

    @Test
    fun homeDark() = shoot("02-home-dark") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = true, checkUpdates = false)
    }

    @Test
    fun searchLight() = shoot("03-search-light") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = false, initialTab = 1, checkUpdates = false)
    }

    @Test
    fun searchDark() = shoot("04-search-dark") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = true, initialTab = 1, checkUpdates = false)
    }

    @Test
    fun searchResultsLight() = shoot("05-search-results-light") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = false, initialTab = 1, initialQuery = "no", checkUpdates = false)
    }

    @Test
    fun searchResultsDark() = shoot("06-search-results-dark") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = true, initialTab = 1, initialQuery = "no", checkUpdates = false)
    }

    @Test
    fun libraryLight() = shoot("07-library-light") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = false, initialTab = 2, checkUpdates = false)
    }

    @Test
    fun libraryDark() = shoot("08-library-dark") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = true, initialTab = 2, checkUpdates = false)
    }

    @Test
    fun libraryGridLight() = shoot("09-library-grid-light") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = false, initialTab = 2, initialLibraryGrid = true, checkUpdates = false)
    }

    @Test
    fun libraryGridDark() = shoot("10-library-grid-dark") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = true, initialTab = 2, initialLibraryGrid = true, checkUpdates = false)
    }

    @Test
    fun nowPlayingLight() = shoot("11-now-playing-light") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = false, startExpanded = true, checkUpdates = false)
    }

    @Test
    fun nowPlayingDark() = shoot("12-now-playing-dark") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = true, startExpanded = true, checkUpdates = false)
    }

    @Test
    fun queueLight() = shoot("13-queue-light") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = false, initialTab = 2, openQueueOnStart = true, checkUpdates = false)
    }

    @Test
    fun queueDark() = shoot("14-queue-dark") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = true, initialTab = 2, openQueueOnStart = true, checkUpdates = false)
    }

    @Test
    fun profileSignedOutLight() = shoot("15-profile-signed-out-light") {
        MusicApp(
            skipEntry = true,
            player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks),
            dark = false,
            initialTab = 2,
            openProfileOnStart = true,
            checkUpdates = false,
        )
    }

    @Test
    fun profileSignedOutDark() = shoot("16-profile-signed-out-dark") {
        MusicApp(
            skipEntry = true,
            player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks),
            dark = true,
            initialTab = 2,
            openProfileOnStart = true,
            checkUpdates = false,
        )
    }

    @Test
    fun profileSignedInLight() = shoot("17-profile-signed-in-light") {
        MusicApp(
            skipEntry = true,
            player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks),
            auth = PreviewAuthGateway(PreviewAccount),
            dark = false,
            initialTab = 2,
            openProfileOnStart = true,
            checkUpdates = false,
        )
    }

    /** The first-run screen, exactly as a new install draws it. */
    @Test
    fun entryLight() = shoot("28-entry-light") {
        MusicApp(
            player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks),
            dark = false,
            skipEntry = false,
            checkUpdates = false,
        )
    }

    @Test
    fun entryDark() = shoot("29-entry-dark") {
        MusicApp(
            player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks),
            dark = true,
            skipEntry = false,
            checkUpdates = false,
        )
    }

    @Test
    fun profilePageLight() = shoot("30-profile-page-light") {
        MusicApp(
            skipEntry = true,
            player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks),
            auth = PreviewAuthGateway(PreviewAccount),
            dark = false,
            openProfilePageOnStart = true,
            profileCoverUrl = Fixtures.profileCover,
            profilePhotoUrl = Fixtures.profilePhoto,
            checkUpdates = false,
        )
    }

    @Test
    fun profilePageDark() = shoot("31-profile-page-dark") {
        MusicApp(
            skipEntry = true,
            player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks),
            auth = PreviewAuthGateway(PreviewAccount),
            dark = true,
            openProfilePageOnStart = true,
            profileCoverUrl = Fixtures.profileCover,
            profilePhotoUrl = Fixtures.profilePhoto,
            checkUpdates = false,
        )
    }

    @Test
    fun shareSheetLight() = shoot("32-share-sheet-light") {
        MusicApp(
            skipEntry = true,
            player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks),
            auth = PreviewAuthGateway(PreviewAccount),
            dark = false,
            openShareOnStart = true,
            checkUpdates = false,
        )
    }

    /** Scrolled to the end: proves the footer clears the mini player and the tab bar. */
    @Test
    fun libraryScrolledLight() = shoot("18-library-scrolled-light") {
        MusicApp(
            skipEntry = true,
            player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks),
            dark = false,
            initialTab = 2,
            initialLibraryScroll = 2_000,
            checkUpdates = false,
        )
    }

    /**
     * The two states of the playback problem card, photographed because the difference between
     * them is the point: a retry where trying again can change the answer, and no control at all
     * where it cannot. Until now the card drew its retry for all ten problem types, including the
     * four where the answer is decided, which is the dead control he has called out before.
     */
    @Test
    fun problemRefusedLight() = shoot("34-problem-refused-light") {
        MusicApp(
            skipEntry = true,
            player = Fixtures.player().apply { problem = PlaybackProblem.Refused },
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks),
            dark = false, startExpanded = true, checkUpdates = false,
        )
    }

    @Test
    fun problemRefusedDark() = shoot("35-problem-refused-dark") {
        MusicApp(
            skipEntry = true,
            player = Fixtures.player().apply { problem = PlaybackProblem.Refused },
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks),
            dark = true, startExpanded = true, checkUpdates = false,
        )
    }

    @Test
    fun problemRegionLight() = shoot("36-problem-region-light") {
        MusicApp(
            skipEntry = true,
            player = Fixtures.player().apply { problem = PlaybackProblem.RegionBlocked },
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks),
            dark = false, startExpanded = true, checkUpdates = false,
        )
    }

    @Test
    fun problemRegionDark() = shoot("37-problem-region-dark") {
        MusicApp(
            skipEntry = true,
            player = Fixtures.player().apply { problem = PlaybackProblem.RegionBlocked },
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks),
            dark = true, startExpanded = true, checkUpdates = false,
        )
    }

    /**
     * The same two screens with the alternative accent, so the choice can be made by looking
     * rather than by reading hex. Nothing else changes between these and 34/35 and 01/02: same
     * screen, same content, same theme, only the blue moves. Light #0056B2, dark #5CABFF, both at
     * the shipped hue of 211 degrees.
     */
    @Test
    fun problemRefusedLightAlt() = withAccent("38-problem-refused-light-alt") {
        MusicApp(
            skipEntry = true,
            player = Fixtures.player().apply { problem = PlaybackProblem.Refused },
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks),
            dark = false, startExpanded = true, checkUpdates = false,
        )
    }

    @Test
    fun problemRefusedDarkAlt() = withAccent("39-problem-refused-dark-alt") {
        MusicApp(
            skipEntry = true,
            player = Fixtures.player().apply { problem = PlaybackProblem.Refused },
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks),
            dark = true, startExpanded = true, checkUpdates = false,
        )
    }

    @Test
    fun homeLightAlt() = withAccent("40-home-light-alt") {
        MusicApp(
            skipEntry = true, player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = false, checkUpdates = false)
    }

    @Test
    fun homeDarkAlt() = withAccent("41-home-dark-alt") {
        MusicApp(
            skipEntry = true, player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = true, checkUpdates = false)
    }

    /** Renders with the alternative accent, then puts the shipped one back. */
    private fun withAccent(name: String, content: @Composable () -> Unit) {
        DebugFlags.accentOverride = AltLight to AltDark
        try {
            shoot(name, content)
        } finally {
            DebugFlags.accentOverride = null
        }
    }

    private companion object {
        /** The alternative accent: the shipped hue, darkened for light and lightened for dark. */
        const val AltLight = 0xFF0056B2.toInt()
        const val AltDark = 0xFF5CABFF.toInt()
    }
}

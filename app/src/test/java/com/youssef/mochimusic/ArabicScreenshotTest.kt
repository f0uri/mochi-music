package com.youssef.mochimusic

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.youssef.mochimusic.audio.PreviewPlayer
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
@Config(sdk = [35], qualifiers = "ar-rSA-ldrtl-w393dp-h852dp-xhdpi")
class ArabicScreenshotTest {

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
    fun profilePageLight() = shoot("33-ar-profile-page-light") {
        MusicApp(
            skipEntry = true,
            player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks),
            auth = com.youssef.mochimusic.auth.PreviewAuthGateway(com.youssef.mochimusic.auth.PreviewAccount),
            dark = false,
            openProfilePageOnStart = true,
            profileCoverUrl = Fixtures.profileCover,
            profilePhotoUrl = Fixtures.profilePhoto,
            checkUpdates = false,
        )
    }

    @Test
    fun homeLight() = shoot("20-ar-home-light") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = false, checkUpdates = false)
    }

    @Test
    fun homeDark() = shoot("21-ar-home-dark") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = true, checkUpdates = false)
    }

    @Test
    fun libraryLight() = shoot("22-ar-library-light") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = false, initialTab = 2, checkUpdates = false)
    }

    @Test
    fun libraryDark() = shoot("23-ar-library-dark") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = true, initialTab = 2, checkUpdates = false)
    }

    @Test
    fun nowPlayingLight() = shoot("24-ar-now-playing-light") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = false, startExpanded = true, checkUpdates = false)
    }

    @Test
    fun nowPlayingDark() = shoot("25-ar-now-playing-dark") {
        MusicApp(
            skipEntry = true,player = Fixtures.player(),
            initialHome = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.home),
            initialSearch = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.search),
            initialLiked = com.youssef.mochimusic.data.Loadable.Ready(Fixtures.tracks), dark = true, startExpanded = true, checkUpdates = false)
    }

    @Test
    fun profileSignedOutLight() = shoot("26-ar-account-light") {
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
    fun profileSignedOutDark() = shoot("27-ar-account-dark") {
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

}

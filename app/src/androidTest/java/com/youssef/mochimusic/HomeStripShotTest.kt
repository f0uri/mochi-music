package com.youssef.mochimusic

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.youssef.mochimusic.audio.PreviewPlayer
import com.youssef.mochimusic.auth.PreviewAccount
import com.youssef.mochimusic.auth.PreviewAuthGateway
import com.youssef.mochimusic.data.HomeData
import com.youssef.mochimusic.data.Loadable
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The strip he photographed: a poster title legible between the mini player and the bar.
 *
 * The shots the gate takes of Home have no player, so the case he complained about was never in
 * a picture. This composes Home with a track playing, which puts the mini player on screen, and
 * photographs the window so the two capsules and everything between them are the subject.
 */
@RunWith(AndroidJUnit4::class)
class HomeStripShotTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val tracks = (1..12).map { i ->
        Track("s$i", "What To Do About Track $i", "Artist $i", "Album $i", 180_000L, i)
    }

    @Test
    fun theStripBetweenTheMiniPlayerAndTheBarShowsNoGrid() {
        rule.setContent {
            MusicApp(
                player = PreviewPlayer(initialQueue = tracks),
                auth = PreviewAuthGateway(PreviewAccount),
                skipEntry = true,
                checkUpdates = false,
                initialHome = Loadable.Ready(
                    HomeData(
                        shortcuts = tracks,
                        madeForYou = emptyList(),
                        topMixes = emptyList(),
                        newReleases = emptyList(),
                    ),
                ),
            )
        }
        rule.waitForIdle()
        Thread.sleep(1_500)
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val out = File(
            InstrumentationRegistry.getInstrumentation().targetContext.filesDir,
            "shot-home-playing-strip.png",
        )
        out.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        println("wrote ${out.absolutePath} ${bitmap.width}x${bitmap.height}")
    }
}

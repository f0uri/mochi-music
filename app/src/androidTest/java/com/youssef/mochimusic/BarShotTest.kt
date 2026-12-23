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

/** v0.6.4's Home, with v0.6.4's own bar, photographed for a side-by-side with 0.8.0. */
@RunWith(AndroidJUnit4::class)
class BarShotTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val tracks = (1..12).map { i ->
        Track("s$i", "What To Do About Track $i", "Artist $i", "Album $i", 180_000L, i)
    }

    @Test
    fun photographHome() {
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
            "shot-v064-home.png",
        )
        out.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        println("wrote ${out.absolutePath}")
    }
}

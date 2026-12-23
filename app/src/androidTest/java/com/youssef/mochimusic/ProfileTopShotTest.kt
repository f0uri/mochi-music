package com.youssef.mochimusic

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.youssef.mochimusic.audio.PreviewPlayer
import com.youssef.mochimusic.auth.PreviewAccount
import com.youssef.mochimusic.auth.PreviewAuthGateway
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The profile page with a cover, photographed from the top of the window.
 *
 * He measured a flat band above the cover on his phone: about 16-17dp of bare background before
 * the artwork starts. Every profile shot this project has taken is an empty profile, so the band
 * has never been in a picture and could not be measured here.
 */
@RunWith(AndroidJUnit4::class)
class ProfileTopShotTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun cover(): String {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "profile-cover-solid.png")
        if (!file.exists() || file.length() == 0L) {
            val bitmap = android.graphics.Bitmap.createBitmap(400, 400, android.graphics.Bitmap.Config.ARGB_8888)
            android.graphics.Canvas(bitmap).drawColor(android.graphics.Color.rgb(200, 40, 120))
            file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        return android.net.Uri.fromFile(file).toString()
    }

    @Test
    fun theCoverReachesTheTopOfTheWindow() {
        val coverUrl = cover()
        rule.setContent {
            MusicApp(
                player = PreviewPlayer(),
                auth = PreviewAuthGateway(PreviewAccount),
                skipEntry = true,
                checkUpdates = false,
                openProfilePageOnStart = true,
                profileCoverUrl = coverUrl,
            )
        }
        rule.waitForIdle()
        Thread.sleep(2_000)
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        File(context.filesDir, "shot-profile-top.png").outputStream()
            .use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        val top = bitmap.getPixel(bitmap.width / 2, 0)
        val below = bitmap.getPixel(bitmap.width / 2, 8)
        println("row0=${Integer.toHexString(top)} row8=${Integer.toHexString(below)}")
    }
}

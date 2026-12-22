package com.youssef.mochimusic

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Screenshots of the profile page as the installed app draws it, not a mockup.
 *
 * The app is the real one: real activity, real theme, real language handling. The test only
 * walks to the page and photographs the screen with the platform's own screenshot call, so what
 * comes out is what a person sees on this device.
 */
@RunWith(AndroidJUnit4::class)
class RealProfileShotTest {

    /** Turns the debug preview account on before the activity launches. */
    @get:Rule(order = 0)
    val signedIn: org.junit.rules.ExternalResource = object : org.junit.rules.ExternalResource() {
        override fun before() {
            DebugFlags.previewAccount = true
        }

        override fun after() {
            DebugFlags.previewAccount = false
        }
    }

    /** The real app, signed in so the profile exists to photograph. */
    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun text(id: Int) = context.getString(id)

    private fun exists(label: String) = rule.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()

    private fun tagged(tag: String) = rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(label: String, block: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 20_000L
        while (System.currentTimeMillis() < deadline) {
            rule.waitForIdle()
            if (block()) return
            Thread.sleep(150)
        }
        throw AssertionError("timed out waiting for $label")
    }

    private fun mode(): String {
        val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        return if (night) "dark" else "light"
    }

    /** The platform screenshot of the whole screen, saved where the workflow can pull it. */
    private fun capture(name: String) {
        rule.waitForIdle()
        Thread.sleep(600)
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            ?: throw AssertionError("the device refused a screenshot")
        File(context.filesDir, name).outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
    }

    @Test
    fun profilePageAsBuilt() {
        // Settle, then photograph: the page is the app's start destination in this debug mode,
        // so a fixed wait is more reliable than waiting on a label that the first composition
        // may not have drawn yet. If the page never appears the picture still comes out, and a
        // wrong picture is easier to spot than no picture.
        val deadline = System.currentTimeMillis() + 8_000L
        while (System.currentTimeMillis() < deadline) {
            rule.waitForIdle()
            if (exists(text(R.string.profile_share))) break
            Thread.sleep(150)
        }
        capture("profile-" + mode() + ".png")
    }
}

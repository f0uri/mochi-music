package com.youssef.mochimusic

import android.content.res.Configuration
import android.graphics.Bitmap
import android.content.Intent
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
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

    /** The real app, told to open signed in so the profile exists to photograph. */
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>(
        ActivityScenarioRule(
            Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("previewAccount", true),
        ),
    )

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

    private fun openAccountSheet() {
        rule.onNodeWithTag("home_settings").performTouchInput { click() }
        waitFor("the account sheet") { exists(text(R.string.account_title)) }
    }

    private fun openProfile() {
        openAccountSheet()
        rule.onAllNodesWithText("Youssef", substring = true)[0].performTouchInput { click() }
        waitFor("the profile page") { exists(text(R.string.profile_share)) }
    }

    private fun closeProfile() {
        rule.onNodeWithTag("profile_close").performTouchInput { click() }
        waitFor("home again") { tagged("home_settings") }
    }

    private fun pickLanguage(arabic: Boolean) {
        openAccountSheet()
        rule.onAllNodesWithText(text(R.string.language_title))[0].performTouchInput { click() }
        val row = if (arabic) R.string.language_arabic else R.string.language_english
        waitFor("the language sheet") { exists(text(row)) }
        rule.onAllNodesWithText(text(row))[0].performTouchInput { click() }
        rule.waitForIdle()
        if (exists(text(R.string.action_done))) {
            rule.onAllNodesWithText(text(R.string.action_done))[0].performTouchInput { click() }
        }
        waitFor("home after the language change") { tagged("home_settings") }
    }

    @Test
    fun profilePageAsBuilt() {
        waitFor("the app") { exists(text(R.string.entry_tagline)) || tagged("home_settings") }
        if (exists(text(R.string.entry_tagline))) {
            rule.onNodeWithText(text(R.string.entry_continue_guest)).performClick()
            waitFor("home after guest entry") { tagged("home_settings") }
        }

        openProfile()
        capture("profile-" + mode() + ".png")
        closeProfile()

        pickLanguage(arabic = true)
        openProfile()
        capture("profile-ar-" + mode() + ".png")
        closeProfile()

        // Leave the app in English so a second run on the same device starts where this one did.
        pickLanguage(arabic = false)
    }
}

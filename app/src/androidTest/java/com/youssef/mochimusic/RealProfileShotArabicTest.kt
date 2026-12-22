package com.youssef.mochimusic

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The same photograph, in Arabic: the language is set before the activity is created. */
@RunWith(AndroidJUnit4::class)
class RealProfileShotArabicTest {

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @get:Rule(order = 0)
    val arabic: org.junit.rules.ExternalResource = object : org.junit.rules.ExternalResource() {
        override fun before() {
            DebugFlags.previewAccount = true
            LocaleStore.write(context, LocaleStore.ARABIC)
        }

        override fun after() {
            DebugFlags.previewAccount = false
            LocaleStore.write(context, LocaleStore.ENGLISH)
        }
    }

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    private fun mode(): String {
        val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        return if (night) "dark" else "light"
    }

    @Test
    fun profilePageInArabic() {
        val share = context.getString(R.string.profile_share)
        val deadline = System.currentTimeMillis() + 20_000L
        while (System.currentTimeMillis() < deadline) {
            rule.waitForIdle()
            if (rule.onAllNodesWithText(share).fetchSemanticsNodes().isNotEmpty()) break
            Thread.sleep(150)
        }
        rule.waitForIdle()
        Thread.sleep(600)
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            ?: throw AssertionError("the device refused a screenshot")
        File(context.filesDir, "profile-ar-" + mode() + ".png").outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
    }
}

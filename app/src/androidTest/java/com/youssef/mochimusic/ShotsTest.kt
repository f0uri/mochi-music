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

/**
 * One screenshot of the installed app, chosen by instrumentation arguments.
 *
 * `-e shot entry|profile -e lang en|ar`. Each run is a cold process with one language and one
 * screen, because two passes in one process was how an Arabic frame ended up under an English
 * name. The picture is the platform's own screen capture.
 */
@RunWith(AndroidJUnit4::class)
class ShotsTest {

    private val args get() = InstrumentationRegistry.getArguments()
    private val what get() = args.getString("shot") ?: "profile"
    private val lang get() = args.getString("lang") ?: "en"

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @get:Rule(order = 0)
    val prepare: org.junit.rules.ExternalResource = object : org.junit.rules.ExternalResource() {
        override fun before() {
            DebugFlags.previewAccount = true
            DebugFlags.forceEntry = what == "entry"
            DebugFlags.forceHome = what == "home"
            LocaleStore.write(context, if (lang == "ar") LocaleStore.ARABIC else LocaleStore.ENGLISH)
        }

        override fun after() {
            DebugFlags.previewAccount = false
            DebugFlags.forceEntry = false
            DebugFlags.forceHome = false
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
    fun photograph() {
        val label = when (what) {
            "entry" -> context.getString(R.string.entry_continue_guest)
            // Home is the only screen whose wash carries artwork, so it is the one that shows
            // whether the glass is actually frosting it. The tab label is always there; the
            // catalog needs a moment after it.
            "home" -> context.getString(R.string.tab_home)
            else -> context.getString(R.string.profile_share)
        }
        val deadline = System.currentTimeMillis() + 12_000L
        while (System.currentTimeMillis() < deadline) {
            rule.waitForIdle()
            if (rule.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()) break
            Thread.sleep(150)
        }
        rule.waitForIdle()
        Thread.sleep(if (what == "home") 4_000 else 800)
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            ?: throw AssertionError("the device refused a screenshot")
        File(context.filesDir, "shot-$what-$lang-${mode()}.png").outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
    }
}

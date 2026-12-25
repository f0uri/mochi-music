package com.youssef.mochimusic

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * His words: "الازرار في تعديل الحساب مكايستجبوش" - the buttons in the edit-profile sheet do not
 * respond to taps.
 *
 * This reproduces his screen rather than the emulator's: 720x1600 at density 320 is 360x800dp,
 * which is what the TECNO KM6 reports, and it is shorter and narrower than the emulator's default
 * profile. The sheet is opened in Arabic, with the badge and the emoji in the name, because that is
 * the content in his screenshot.
 *
 * Three questions, asked separately so the answer cannot be ambiguous:
 * 1. does a tap reach the sheet's top row at all (the Done pill),
 * 2. does a tap on one of the two picture buttons reach the picker,
 * 3. is the sheet's last row reachable by scrolling, or is the content laid out past its bounds.
 */
@RunWith(AndroidJUnit4::class)
class EditSheetTapTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    /** His phone's screen, set before the activity launches. */
    @get:Rule(order = 0)
    val phone: org.junit.rules.ExternalResource = object : org.junit.rules.ExternalResource() {
        override fun before() {
            shell("wm size 720x1600")
            shell("wm density 320")
            DebugFlags.previewAccount = true
            DebugFlags.openEditProfile = true
            // The content in his frame: a name with the droplet, and the mark.
            DebugFlags.previewDisplayName = "Youssef Mansouri \uD83D\uDCA7"
            DebugFlags.previewVerified = true
            LocaleStore.write(context, LocaleStore.ARABIC)
        }

        override fun after() {
            DebugFlags.previewAccount = false
            DebugFlags.openEditProfile = false
            DebugFlags.previewDisplayName = null
            DebugFlags.previewVerified = false
            LocaleStore.write(context, LocaleStore.ENGLISH)
            shell("wm size reset")
            shell("wm density reset")
        }
    }

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    private fun shell(command: String) {
        val out = java.io.FileOutputStream("/dev/null")
        instrumentation.uiAutomation.executeShellCommand(command).use { fd ->
            java.io.FileInputStream(fd.fileDescriptor).copyTo(out)
        }
    }

    private fun label(id: Int) = rule.activity.getString(id)

    private fun exists(text: String): Boolean =
        rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(what: String, timeoutMs: Long = 12_000L, block: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            rule.waitForIdle()
            if (block()) return
            Thread.sleep(150)
        }
        throw AssertionError("timed out waiting for $what")
    }

    private fun openTheSheet() {
        waitFor("the edit sheet to open") { exists(label(R.string.edit_profile_title)) }
    }

    @Test
    fun theDonePillClosesTheSheet() {
        openTheSheet()
        val pill = rule.onNodeWithText(label(R.string.action_done)).fetchSemanticsNode()
        rule.onNodeWithText(label(R.string.action_done)).performClick()
        val closed = runCatching {
            waitFor("the sheet to close after Done", timeoutMs = 4_000L) {
                !exists(label(R.string.edit_profile_title))
            }
            true
        }.getOrDefault(false)
        assertTrue(
            "the Done tap did not close the sheet.\n" +
                "pill bounds in root: ${pill.boundsInRoot}\n" +
                "clickable nodes, in draw order:\n" + clickables(),
            closed,
        )
    }

    /** A node's own bounds and every ancestor's, in dp, so a container cannot hide behind a child. */
    private fun describe(text: String, density: Float): String {
        val node = runCatching { rule.onNodeWithText(text).fetchSemanticsNode() }.getOrNull()
            ?: return "no node with text '$text'"
        val parts = ArrayList<String>()
        var current: androidx.compose.ui.semantics.SemanticsNode? = node
        var level = 0
        while (current != null && level < 12) {
            val b = current.boundsInRoot
            parts += "L" + level + "[" + (b.left / density) + "," + (b.top / density) + ".." +
                (b.right / density) + "," + (b.bottom / density) + "]"
            current = current.parent
            level += 1
        }
        return parts.joinToString(" ")
    }

    /** Every node that can take a tap, with where it sits. The topmost one wins the touch. */
    private fun clickables(): String {
        val nodes = rule.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        return nodes.joinToString("\n") { node ->
            val text = node.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)
                ?.joinToString(" ") { it.text }
            "  ${node.boundsInRoot}  ${text ?: "(no text)"}"
        }
    }

    @Test
    fun thePictureButtonOpensThePicker() {
        openTheSheet()
        rule.onNodeWithText(label(R.string.edit_profile_change_cover)).performClick()
        // The picker is another app's activity - com.google.android.providers.media.module - and
        // ActivityLifecycleMonitorRegistry only knows about activities in this process, so asking
        // it made this test fail while the picker was on screen. The device knows what is in front.
        val device = androidx.test.uiautomator.UiDevice.getInstance(instrumentation)
        val deadline = System.currentTimeMillis() + 10_000L
        while (System.currentTimeMillis() < deadline) {
            val front = runCatching { device.currentPackageName }.getOrNull()
            if (front != null && front != "com.youssef.mochimusic") return
            Thread.sleep(200)
        }
        throw AssertionError(
            "tapping '${label(R.string.edit_profile_change_cover)}' did not open the picker: " +
                "the app is still in front",
        )
    }

    /**
     * The same tap a finger makes, through the window manager.
     *
     * A Compose test tap fires the node's own click action, so it cannot tell whether anything is
     * over the sheet: it would pass on a phone where every human tap is swallowed. `input tap`
     * goes through the system's touch dispatch, so this is the only test here that answers the
     * question he is actually asking.
     */
    @Test
    fun theDonePillTakesAFingerTap() {
        openTheSheet()
        rule.waitForIdle()
        val pill = rule.onNodeWithText(label(R.string.action_done)).fetchSemanticsNode()
        // input tap takes pixels, and boundsInRoot is in pixels: no density conversion here.
        val centre = pill.boundsInRoot.center
        val x = centre.x.toInt()
        val y = centre.y.toInt()
        println("EDIT-SHEET-FINGER tapping ($x,$y)px")
        instrumentation.uiAutomation.executeShellCommand("input tap $x $y").close()
        val closed = runCatching {
            waitFor("the sheet to close after a finger tap", timeoutMs = 5_000L) {
                !exists(label(R.string.edit_profile_title))
            }
            true
        }.getOrDefault(false)
        assertTrue(
            "a finger tap at ($x,$y)px did not close the sheet: something is over it.\n" +
                "pill bounds in root: ${pill.boundsInRoot}\n" +
                "clickable nodes, in draw order:\n" + clickables(),
            closed,
        )
    }

    @Test
    fun theLastRowIsInsideTheSheet() {
        openTheSheet()
        // The handle row is the sheet's last line. It is found by the "@" every handle carries,
        // and taken as the last match rather than the only one: the name field may hold one too.
        val matches = rule.onAllNodesWithText("@", substring = true)
        val count = matches.fetchSemanticsNodes().size
        assertTrue("no handle row on the sheet", count > 0)
        val handle = matches[count - 1]
        // Scrolls the sheet's own column to the handle row; if the content is laid out beyond the
        // sheet's bounds this throws instead of pretending the row is reachable.
        handle.performScrollTo()
        val bounds = handle.getUnclippedBoundsInRoot()
        val screen = rule.activity.resources.displayMetrics
        val heightDp = screen.heightPixels / screen.density
        assertTrue(
            "the handle row sits at ${bounds.bottom.value}dp, past the $heightDp dp screen",
            bounds.bottom.value <= heightDp,
        )
    }

    /**
     * The frame the parent needs beside his: the sheet at his screen size, so the question "does
     * its bottom edge land inside the screen" is answered by pixels rather than by reasoning about
     * insets. Written to the app's external files dir, which the probe workflow pulls.
     */
    @Test
    fun theSheetAtHisSize() {
        openTheSheet()
        rule.waitForIdle()
        Thread.sleep(800)
        val shot = instrumentation.uiAutomation.takeScreenshot()
        // Two places on purpose: the external files dir is the obvious one and adb could not stat
        // it on API 35, and the internal dir is reachable with run-as, which is how the probe pulls
        // the frame now.
        val external = context.getExternalFilesDir(null)
        val internal = context.filesDir
        val name = "edit-sheet-" + android.os.Build.VERSION.SDK_INT + ".png"
        var written = 0L
        for (dir in listOf(external, internal)) {
            if (dir == null) continue
            val file = java.io.File(dir, name)
            file.outputStream().use { shot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            written = maxOf(written, file.length())
        }
        assertTrue("no screenshot written", written > 0)
        val handle = rule.onAllNodesWithText("@", substring = true)
        val count = handle.fetchSemanticsNodes().size
        assertTrue("no handle row on the sheet", count > 0)
        val bounds = handle[count - 1].getUnclippedBoundsInRoot()
        val metrics = rule.activity.resources.displayMetrics
        val heightDp = metrics.heightPixels / metrics.density
        // Reported, not asserted: the point of this probe is the number and the picture, and a
        // hard assertion here would decide the question before the parent has seen it.
        val navMode = runCatching {
            android.provider.Settings.Secure.getInt(context.contentResolver, "navigation_mode", -1)
        }.getOrDefault(-1)
        val line = "sdk=" + android.os.Build.VERSION.SDK_INT +
            " screen=" + metrics.widthPixels + "x" + metrics.heightPixels +
            " density=" + metrics.density + " (" + heightDp + "dp tall)" +
            " fontScale=" + rule.activity.resources.configuration.fontScale +
            " navMode=" + navMode +
            " handleRowBottom=" + bounds.bottom.value + "dp" +
            " sheetTitleTop=" +
            (rule.onNodeWithText(label(R.string.edit_profile_title))
                .fetchSemanticsNode().boundsInRoot.top / metrics.density) + "dp"
        // The number goes to logcat as well as to the files: the log is the one thing the probe
        // is guaranteed to get back, and last run the files never left the device.
        println("EDIT-SHEET-BOUNDS " + line)
        // The bar is drawn over the open sheet, which is visible in the frame: the capsule covers
        // the sheet's last row. Two numbers say whether it is only the capsule or a full-width
        // container that swallows taps there, and one more says how far the sheet reaches.
        println("EDIT-SHEET-BAR " + describe(label(R.string.tab_home), metrics.density))
        println("EDIT-SHEET-CLICKABLES\n" + clickables())
        // Is the bar in its own window? A popup window intercepts touches across its whole
        // rectangle, which would make every human tap on the sheet dead while a Compose test tap
        // still lands. Asked on the device, with the sheet open, not from reading code.
        val dump = runCatching {
            val pfd = instrumentation.uiAutomation.executeShellCommand("dumpsys window windows")
            android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().readText()
        }.getOrDefault("")
        for (line in dump.lineSequence()) {
            if (line.contains("Window{") || line.contains("popup", true) ||
                line.contains("mochimusic") || line.contains("mAttrs")
            ) {
                println("EDIT-SHEET-WINDOW " + line.trim().take(400))
            }
        }
        for (dir in listOf(external, internal)) {
            if (dir == null) continue
            runCatching { java.io.File(dir, "windows.txt").writeText(dump) }
        }
        for (dir in listOf(external, internal)) {
            if (dir == null) continue
            java.io.File(dir, "edit-sheet-bounds.txt").writeText(line + "\n")
        }
    }

    private fun resumedActivity(): android.app.Activity? {
        var found: android.app.Activity? = null
        val latch = CountDownLatch(1)
        instrumentation.runOnMainSync {
            val activities = ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED)
            found = activities.firstOrNull()
            latch.countDown()
        }
        latch.await(5, TimeUnit.SECONDS)
        return found
    }
}

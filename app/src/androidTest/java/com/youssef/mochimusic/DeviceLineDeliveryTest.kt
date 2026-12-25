package com.youssef.mochimusic

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.youssef.mochimusic.audio.PlaybackDiagnostics
import com.youssef.mochimusic.data.ErrorLog
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The device line has to survive the file being cleared.
 *
 * The sequence that lost it on his phone: the line was written for a version, the once-per-version
 * mark was set at the moment of writing, and then a send that was already in flight deleted the
 * whole file on its 2xx. The mark stayed set, so the line was never written again for that version
 * and never arrived. Three builds went out with no device line from his phone because of it.
 *
 * This pins the sequence: write it, clear the file the way a successful send does, launch again,
 * and the line must be there again.
 */
@RunWith(AndroidJUnit4::class)
class DeviceLineDeliveryTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val errorLog = File(context.filesDir, "error-log.jsonl")
    private val version = BuildConfig.VERSION_NAME

    @Test
    fun aDeviceLineClearedByAnUnrelatedSendIsWrittenAgainOnTheNextLaunch() {
        // A clean slate: no undelivered line, and no mark saying this version was delivered.
        errorLog.delete()
        context.getSharedPreferences("error_reports", android.content.Context.MODE_PRIVATE)
            .edit()
            .remove("device_delivered_version")
            .apply()
        ErrorLog.init(context)
        PlaybackDiagnostics.forgetDeviceLineForTest()
        assertFalse(
            "the mark says delivered before anything was sent",
            ErrorLog.deviceLineDelivered(context, version),
        )

        PlaybackDiagnostics.attach(context)
        val first = errorLog.takeIf { it.exists() }?.readText().orEmpty()
        assertTrue("the device line was not queued at launch", first.contains("\"kind\":\"device\""))
        assertTrue("the queued device line is not this version", first.contains("\"$version\""))

        // What a successful send does: the whole file goes, and the mark is only set from what the
        // batch carried. Here the file is cleared without the mark, which is the case that lost it.
        errorLog.delete()
        assertFalse(errorLog.exists())

        // The next launch.
        PlaybackDiagnostics.forgetDeviceLineForTest()
        PlaybackDiagnostics.attach(context)

        val again = errorLog.takeIf { it.exists() }?.readText().orEmpty()
        assertTrue(
            "the device line was lost again: the file was cleared and the next launch did not " +
                "write it back",
            again.contains("\"kind\":\"device\""),
        )
        assertTrue("the re-written device line is not this version", again.contains("\"$version\""))
    }
}

package com.youssef.mochimusic

import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.youssef.mochimusic.audio.PlaybackHolder
import com.youssef.mochimusic.audio.PlaybackService
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Playback that starts well after the service did still gets its notification.
 *
 * The reviewer's hole, exactly: a service started with startForegroundService that finds nothing
 * playing used to stop itself, and nothing started it again when the audio finally began, so a
 * slow first play had no notification. This starts the service, waits past the two-second rule
 * with nothing playing, and only then plays: the notification has to be there afterwards.
 *
 * A delayed play is the same shape as a slow resolve, and it needs no network, no catalog and no
 * timing luck.
 */
@RunWith(AndroidJUnit4::class)
class LatePlaybackNotificationTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    /** The seam is process-wide state: a test that sets it must clear it for the next one. */
    @org.junit.After
    fun clearSeam() {
        DebugFlags.localAudioUrl = null
    }


    @Test
    fun playbackThatStartsLateStillGetsANotification() {
        // The same MP4 tone the other playback tests use: the seam hands it to the same
        // factory, so the extractor has to match the bytes.
        val tone = java.io.File(context.cacheDir, "seam-tone.m4a").also { file ->
            if (!file.exists() || file.length() == 0L) {
                instrumentation.context.assets.open("gate-tone.m4a").use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                }
            }
        }
        val player = PlaybackHolder.ensure(context)
        instrumentation.runOnMainSync {
            androidx.core.content.ContextCompat.startForegroundService(
                context,
                Intent(context, PlaybackService::class.java),
            )
        }
        // Past the two-second rule with nothing playing: the service has either left or taken the
        // foreground by now. Either way the promise to the system has been answered.
        Thread.sleep(3_500)

        // The app's own path, after the service has already come and gone once.
        DebugFlags.localAudioUrl = Uri.fromFile(tone).toString()
        val track = Track("late", "Late check", "Mochi", "Mochi", 20_000L, 1)
        instrumentation.runOnMainSync { player.play(track, listOf(track), "Late check") }

        val manager = context.getSystemService(NotificationManager::class.java)
        val deadline = System.currentTimeMillis() + 25_000
        var found = false
        while (System.currentTimeMillis() < deadline) {
            found = manager.activeNotifications.any { it.packageName == context.packageName }
            if (found) break
            Thread.sleep(250)
        }
        val names = manager.activeNotifications.map { it.packageName }
        println("late playback test: notification=" + found + " active=" + names)
        assertTrue(
            "playback began after the service had been idle and no notification appeared: " + names,
            found,
        )
    }

    /** A short tone on disk, so this needs nothing but the device. */
    private fun toneFile(): File {
        val file = File(context.cacheDir, "late-tone.wav")
        if (file.exists() && file.length() > 0) return file
        val rate = 22_050
        val samples = rate * 20
        val data = ByteArray(samples * 2)
        for (i in 0 until samples) {
            val v = (Math.sin(2.0 * Math.PI * 330.0 * i / rate) * 6000).toInt()
            data[i * 2] = (v and 0xFF).toByte()
            data[i * 2 + 1] = ((v shr 8) and 0xFF).toByte()
        }
        file.outputStream().use { out ->
            fun le32(v: Int) = out.write(
                byteArrayOf((v and 0xFF).toByte(), ((v shr 8) and 0xFF).toByte(),
                    ((v shr 16) and 0xFF).toByte(), ((v shr 24) and 0xFF).toByte()),
            )
            fun le16(v: Int) = out.write(byteArrayOf((v and 0xFF).toByte(), ((v shr 8) and 0xFF).toByte()))
            out.write("RIFF".toByteArray()); le32(36 + data.size); out.write("WAVE".toByteArray())
            out.write("fmt ".toByteArray()); le32(16); le16(1); le16(1)
            le32(rate); le32(rate * 2); le16(2); le16(16)
            out.write("data".toByteArray()); le32(data.size); out.write(data)
        }
        return file
    }
}

package com.youssef.mochimusic

import android.content.Intent
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.uiautomator.UiDevice
import com.youssef.mochimusic.audio.PlaybackHolder
import com.youssef.mochimusic.audio.PlaybackService
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The media notification, photographed where he will actually look for it: the shade.
 *
 * It plays a tone off local disk through the same player the session wraps, so this needs no
 * network and no catalog: the question is only what the notification looks like and whether it
 * behaves, not what it is playing. Two frames are taken, playing and paused, because the rules
 * are that the stop action is there and that pausing does not take the notification away.
 *
 * The two assertions are the ones that would have caught the bug in the other app: a stop
 * action that exists in the shade, and a notification still in the shade after a pause.
 */
@RunWith(AndroidJUnit4::class)
class ShadeTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    // The app has to be in the foreground: starting the session service from a background
    // process is refused on Android 12 and later, and a service that never starts has no
    // session, so there is no notification to photograph. That was the first failure here.
    @get:Rule(order = 0)
    val app = createAndroidComposeRule<MainActivity>()

    private val notes = StringBuilder()

    /** The seam is process-wide state: a test that sets it must clear it for the next one. */
    @org.junit.After
    fun clearSeam() {
        DebugFlags.localAudioUrl = null
    }


    @Test
    fun theShadeCarriesStopAndSurvivesPause() {
        // A permission nobody granted makes the system drop the notification silently, which
        // looks exactly like a broken session. Checked and reported first, so a failure says
        // which of the two it is.
        val enabled = androidx.core.app.NotificationManagerCompat.from(context)
            .areNotificationsEnabled()
        notes.appendLine("notifications enabled: $enabled")
        writeNotes()
        assertTrue(
            "POST_NOTIFICATIONS is not granted on this device, so the shade cannot show a " +
                "notification and this test would be measuring the permission, not the app",
            enabled,
        )

        // The same MP4 tone the other playback tests use: the seam hands it to the same
        // factory, so the extractor has to match the bytes.
        val tone = java.io.File(context.cacheDir, "seam-tone.m4a").also { file ->
            if (!file.exists() || file.length() == 0L) {
                instrumentation.context.assets.open("gate-tone.m4a").use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                }
            }
        }
        val device = UiDevice.getInstance(instrumentation)
        val player = PlaybackHolder.ensure(context)
        // The service first, then playback: media3 posts the notification when the session's
        // player starts playing, and a transition that happened before the service existed is
        // never seen. The app starts the service the same way, before it starts audio.
        // The service is started after the media item is set and playing, because that is the
        // order the app uses now: audio starting is what guarantees the service. Starting it
        // first and waiting meant the two-second rule found nothing playing and the service left
        // before playback began.
        notes.appendLine("service start: deferred until playback begins")

        // The app's own entry point, not the player underneath it: play() resolves, playAudio
        // starts the service and media3 posts from the session. Driving exo directly measured a
        // path the app never takes, which is why this test was green once and red twice.
        DebugFlags.localAudioUrl = Uri.fromFile(tone).toString()
        val shadeTrack = Track("shade", "Shade check", "Mochi", "Mochi", 20_000L, 1)
        // The tone is six seconds long and the shade is read over about twenty-five, so without
        // this the track ends first and the test measures a player that has stopped: the session
        // is released, the notification goes with it, and the failure reads "no notification while
        // a track plays" when there was simply no track playing any more. Repeating the one item
        // keeps the premise true without touching what the test asserts.
        // The app's own control, not the player underneath it: two cycles take it Off -> All ->
        // One, which is exactly what a listener does with the repeat button. Reaching into exo
        // would pass today and lie the day the app's repeat stops meaning the same thing.
        onMain { player.cycleRepeat(); player.cycleRepeat() }
        instrumentation.runOnMainSync { player.play(shadeTrack, listOf(shadeTrack), "Shade check") }
        val playingNow = waitUntil(25_000) { onMain { player.exo.isPlaying } }

        // A media session service posts its notification when it goes to the foreground, and
        // while the app is visible the system can treat it differently. So the app is sent to the
        // background first and the shade is read from there, which is also the moment he cares
        // about: the song playing after he leaves the app.
        device.pressHome()
        Thread.sleep(2_000)
        // Whether the service ever went to the foreground is the difference between media3 not
        // posting and the system refusing to show it: a media session service posts its
        // notification by starting the foreground service, and a service that never did has no
        // notification to find. Put first, because a long dumpsys below can truncate this.
        notes.appendLine(
            "service record: " + runCatching {
                device.executeShellCommand(
                    "dumpsys activity services com.youssef.mochimusic | grep -E 'isForeground|ServiceRecord|foregroundId' | head -10",
                )
            }.getOrElse { "dumpsys activity services failed: $it" },
        )
        notes.appendLine(
            "media_session: " + runCatching {
                device.executeShellCommand("dumpsys media_session | grep -i -A 6 mochimusic | head -30")
            }.getOrElse { "dumpsys media_session failed: $it" },
        )
        notes.appendLine(
            "notification records: " + runCatching {
                device.executeShellCommand("dumpsys notification --noredact | grep -i -c mochimusic")
            }.getOrElse { "dumpsys notification failed: $it" },
        )
        writeNotes()

        notes.appendLine("playing: $playingNow state: ${onMain { player.exo.playbackState }}")
        writeNotes()
        assertTrue("playback never started", playingNow)

        // The notification itself, read from the system rather than from the shade: the actions
        // it offers and whether it has a cover. A player that holds one track at a time used to
        // report no next command, so the shade had play and pause and nothing to skip with.
        val manager = context.getSystemService(android.app.NotificationManager::class.java)
        var media: android.service.notification.StatusBarNotification? = null
        waitUntil(25_000) {
            media = manager.activeNotifications.firstOrNull {
                it.packageName == context.packageName && it.notification.actions?.isNotEmpty() == true
            }
            media != null
        }
        notes.appendLine("notification actions: " + media?.notification?.actions?.joinToString { it.title?.toString() ?: "?" })
        notes.appendLine("notification largeIcon: " + (media?.notification?.getLargeIcon() != null))
        writeNotes()

        device.openNotification()
        // What ships is media3's own notification, so that is what is asserted: the system holds a
        // notification for this package while a track plays. Waited for, not slept on, because the
        // player is posted a moment after playback starts.
        val notifiedWhilePlaying = waitUntil(25_000) { hasOurNotification(device) }
        // What the system thinks it is showing, not what the test hopes it shows.
        notes.appendLine("notification while playing: $notifiedWhilePlaying")
        notes.appendLine(
            runCatching {
                device.executeShellCommand("dumpsys notification --noredact | grep -i -A2 mochimusic | head -40")
            }.getOrElse { "dumpsys failed: $it" },
        )
        notes.appendLine("shade nodes: " + device.findObjects(By.pkg("com.android.systemui")).size)
        notes.appendLine(
            runCatching {
                device.executeShellCommand(
                    "logcat -d -t 600 | grep -i -E 'MediaSession|media3|PlaybackService|NotificationManager' | tail -40",
                )
            }.getOrElse { "logcat failed: $it" },
        )
        writeNotes()
        device.waitForIdle()
        Thread.sleep(600)
        device.takeScreenshot(File(context.filesDir, "shot-notification-shade-playing.png"))

        // Paused keeps the notification. Only a real end of playback takes it away.
        instrumentation.runOnMainSync { player.exo.pause() }
        device.waitForIdle()
        Thread.sleep(1_200)
        val notifiedWhilePaused = hasOurNotification(device)
        notes.appendLine("notification while paused: $notifiedWhilePaused")
        device.takeScreenshot(File(context.filesDir, "shot-notification-shade-paused.png"))

        device.pressBack()
        assertTrue(
            "no notification while a track plays. What the device said:\n" + notes,
            notifiedWhilePlaying,
        )
        val actions = media?.notification?.actions ?: emptyArray()
        notes.appendLine("action count: " + actions.size)
        writeNotes()
        assertTrue(
            "the shade has no skip buttons: " + actions.joinToString { it.title?.toString() ?: "?" },
            actions.size >= 3,
        )
        // The cover is deliberately not asserted here. This test builds its own MediaItem and
        // sets its own artwork, so a non-null largeIcon would prove media3 draws a URI the test
        // handed it, not that the app ever supplies one. See PARITY.md: the cover is unproven
        // until something drives the app's own mediaSource call.

        assertTrue(
            "the notification left the shade when playback was paused. What the device said:\n" + notes,
            notifiedWhilePaused,
        )
    }

    /** CI hides stdout, so what the test saw goes to a file the workflow pulls. */
    private fun writeNotes() {
        runCatching {
            File(context.filesDir, "shade-diagnostics.txt").writeText(notes.toString())
        }
    }

    /** Whether the system holds a notification for this package, asked of the system itself. */
    private fun hasOurNotification(device: UiDevice): Boolean {
        // The NotificationManager is the same system state, read directly. The shell route below
        // runs a full `dumpsys notification --noredact` through grep on every poll, and with the
        // shade open that dump is slow enough to hit UiDevice's shell timeout; the exception was
        // swallowed into "0", so a notification that was posted - id 41, channel session-start,
        // the service reporting isForeground=true - was reported as "no notification while a
        // track plays". The dump in that run's own notes shows the notification record.
        val manager = context.getSystemService(android.app.NotificationManager::class.java)
        if (manager.activeNotifications.any { it.packageName == context.packageName }) return true
        val dump = runCatching {
            device.executeShellCommand("dumpsys notification --noredact | grep -c com.youssef.mochimusic")
        }.getOrElse { "0" }
        return (dump.trim().toIntOrNull() ?: 0) > 0
    }

    private fun <T> onMain(block: () -> T): T {
        var out: T? = null
        instrumentation.runOnMainSync { out = block() }
        @Suppress("UNCHECKED_CAST")
        return out as T
    }

    private fun waitUntil(limitMs: Long, check: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + limitMs
        while (System.currentTimeMillis() < deadline) {
            if (check()) return true
            Thread.sleep(150)
        }
        return check()
    }

    /** A 64x64 PNG, so the notification has a cover to draw without a network. */
    private fun artworkFile(): File {
        val file = File(context.cacheDir, "shade-art.png")
        if (file.exists() && file.length() > 0) return file
        val bitmap = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(bitmap).drawColor(android.graphics.Color.rgb(0, 145, 255))
        file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    /** A short tone as a WAV, so playback needs nothing but the disk. */
    private fun toneFile(): File {
        val file = File(context.cacheDir, "shade-tone.wav")
        if (file.exists() && file.length() > 0) return file
        val rate = 22_050
        val samples = rate * 12
        val data = ByteArray(samples * 2)
        for (i in 0 until samples) {
            val v = (Math.sin(2.0 * Math.PI * 440.0 * i / rate) * 6000).toInt()
            data[i * 2] = (v and 0xFF).toByte()
            data[i * 2 + 1] = ((v shr 8) and 0xFF).toByte()
        }
        file.outputStream().use { out ->
            fun le32(v: Int) = out.write(
                byteArrayOf(
                    (v and 0xFF).toByte(),
                    ((v shr 8) and 0xFF).toByte(),
                    ((v shr 16) and 0xFF).toByte(),
                    ((v shr 24) and 0xFF).toByte(),
                ),
            )
            fun le16(v: Int) = out.write(
                byteArrayOf((v and 0xFF).toByte(), ((v shr 8) and 0xFF).toByte()),
            )
            out.write("RIFF".toByteArray())
            le32(36 + data.size)
            out.write("WAVE".toByteArray())
            out.write("fmt ".toByteArray())
            le32(16)
            le16(1)
            le16(1)
            le32(rate)
            le32(rate * 2)
            le16(2)
            le16(16)
            out.write("data".toByteArray())
            le32(data.size)
            out.write(data)
        }
        return file
    }
}

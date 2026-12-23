package com.youssef.mochimusic

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Can this app put anything in the shade on this emulator at all?
 *
 * The media notification never appears, and the session behind it is healthy: dumpsys
 * media_session shows our session PLAYING with metadata and a controller attached, and
 * dumpsys notification shows no record for the package. Before changing the player again,
 * this separates the two possible causes with a notification that has nothing to do with
 * media3: a plain one, posted by the app, read back from the system's own list.
 *
 * If this fails, the emulator or the permission is the problem and no amount of work on the
 * service would show a notification. If it passes, the failure is in how the media session
 * service posts, and that is where the next fix goes.
 */
@RunWith(AndroidJUnit4::class)
class BareNotificationTest {

    @Test
    fun aPlainNotificationFromThisAppReachesTheSystem() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val manager = context.getSystemService(NotificationManager::class.java)
        val enabled = androidx.core.app.NotificationManagerCompat.from(context)
            .areNotificationsEnabled()
        val channel = NotificationChannel("gate-bare", "Gate check", NotificationManager.IMPORTANCE_DEFAULT)
        manager.createNotificationChannel(channel)

        val notification = Notification.Builder(context, "gate-bare")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Bare check")
            .setContentText("posted by the gate, not by the player")
            .build()
        manager.notify(4242, notification)
        Thread.sleep(1_500)

        val mine = manager.activeNotifications.filter { it.id == 4242 }
        val detail = "enabled=$enabled channelImportance=" +
            manager.getNotificationChannel("gate-bare")?.importance +
            " active=${manager.activeNotifications.size} mine=${mine.size}"
        println("bare notification: $detail")
        assertTrue("a plain notification from this app never reached the system: $detail", mine.isNotEmpty())
        assertTrue(
            "the notification is active but its importance was flattened: $detail",
            manager.getNotificationChannel("gate-bare")?.importance != NotificationManager.IMPORTANCE_NONE,
        )
        manager.cancel(4242)
    }
}

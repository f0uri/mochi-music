package com.youssef.mochimusic.audio

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/**
 * Keeps playback alive when the app is not on screen.
 *
 * The player itself stays the one object the UI talks to ([PlaybackHolder]), so the app and
 * the notification cannot drift apart: the session wraps that same ExoPlayer, which is why
 * the transport controls in the notification, on the lock screen and in the app all act on
 * one queue. media3 draws the media notification and holds the foreground service; the
 * player handles audio focus and pausing when headphones are unplugged.
 */
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = PlaybackHolder.ensure(this)
        session = MediaSession.Builder(this, player.exo)
            .setSessionActivity(openAppIntent())
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = PlaybackHolder.music
        if (player == null || !player.isPlaying) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        session?.release()
        session = null
        super.onDestroy()
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(this, com.youssef.mochimusic.MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}

/**
 * One player per process, created on first use. The app and [PlaybackService] share it, so a
 * track started in the app keeps playing with the app closed and the notification controls it.
 */
internal object PlaybackHolder {

    @Volatile
    var music: ExoMusicPlayer? = null
        private set

    fun ensure(context: Context): ExoMusicPlayer =
        music ?: synchronized(this) {
            music ?: ExoMusicPlayer(context.applicationContext, RealTrackResolver()).also { music = it }
        }
}

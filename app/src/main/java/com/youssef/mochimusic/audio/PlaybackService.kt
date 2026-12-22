package com.youssef.mochimusic.audio

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.graphics.drawable.IconCompat
import androidx.media3.common.Player
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.youssef.mochimusic.R
import com.google.common.util.concurrent.ListenableFuture

/**
 * Keeps playback alive when the app is not on screen.
 *
 * The player itself stays the one object the UI talks to ([PlaybackHolder]), so the app and
 * the notification cannot drift apart: the session wraps that same ExoPlayer, which is why
 * the transport controls in the notification, on the lock screen and in the app all act on
 * one queue. media3 draws the media notification and holds the foreground service; the
 * player handles audio focus and pausing when headphones are unplugged.
 *
 * There is exactly one thing that builds the notification and it is media3's own provider,
 * fed from this session's current commands. Nothing in the app posts a notification of its
 * own, so no code path exists that can replace a full set of transport buttons with a bare
 * one on a playback tick: every update is the same builder reading the same session.
 *
 * Two behaviours are decided here rather than left to defaults:
 *
 * - Paused keeps the notification. Only a real end of playback takes it away: the queue ran
 *   out with repeat off, or the user pressed the stop action. Stopping the service is what
 *   removes it, so the shade never shows a dead player.
 * - Stop is a button in the notification's action row, not just a word. It is a custom
 *   session command because the platform has no stop action of its own.
 */
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private var endWatcher: Player.Listener? = null

    override fun onCreate() {
        super.onCreate()
        val music = PlaybackHolder.ensure(this)
        val stop = SessionCommand(STOP_ACTION, Bundle.EMPTY)
        val built = MediaSession.Builder(this, music.exo)
            .setSessionActivity(openAppIntent())
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                ): MediaSession.ConnectionResult {
                    val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                        .buildUpon()
                        .add(stop)
                        .build()
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(commands)
                        .build()
                }

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle,
                ): ListenableFuture<SessionResult> {
                    if (customCommand.customAction == STOP_ACTION) {
                        stopPlayback()
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    return Futures.immediateFuture(
                        SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED),
                    )
                }
            })
            .build()
        // The stop button sits at the end of the action row: previous, play/pause, next, stop.
        built.setCustomLayout(
            listOf(
                CommandButton.Builder()
                    .setSessionCommand(stop)
                    .setDisplayName(getString(R.string.notif_stop))
                    .setIcon(IconCompat.createWithResource(this, R.drawable.ic_stop))
                    .build(),
            ),
        )
        session = built

        val watcher = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                // Pausing is not an ending. The queue running out with repeat off is, and so is
                // the last item finishing while repeat is off: both leave the player ended with
                // nothing after it, which is when the notification should go.
                if (state == Player.STATE_ENDED &&
                    !music.exo.hasNextMediaItem() &&
                    music.repeatMode == RepeatMode.Off
                ) {
                    stopPlayback()
                }
            }
        }
        music.exo.addListener(watcher)
        endWatcher = watcher
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = PlaybackHolder.music
        if (player == null || !player.isPlaying) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        endWatcher?.let { PlaybackHolder.music?.exo?.removeListener(it) }
        endWatcher = null
        session?.release()
        session = null
        super.onDestroy()
    }

    /** Ends playback for real: the player stops and the service, and with it the shade, goes. */
    private fun stopPlayback() {
        PlaybackHolder.music?.exo?.stop()
        stopSelf()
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

    private companion object {
        const val STOP_ACTION = "com.youssef.mochimusic.STOP"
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

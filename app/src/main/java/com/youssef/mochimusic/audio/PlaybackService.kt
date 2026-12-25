package com.youssef.mochimusic.audio

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.media3.common.Player
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.youssef.mochimusic.R
import com.youssef.mochimusic.data.ErrorLog
import dev.f0uri.ytmusic.net.UrlConnectionHttp
import dev.f0uri.ytmusic.playback.PoTokens
import dev.f0uri.ytmusic.playback.YouTubeAudioResolver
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
 * The notification he sees is media3's own provider, fed from this session's current commands,
 * so every update is the same builder reading the same session and a playback tick cannot
 * replace a full set of transport buttons with a bare one.
 *
 * The app does post one notification of its own, and it is not a second player: it is a silent
 * IMPORTANCE_LOW placeholder on the `session-start` channel, which carries the track that is
 * playing (its title and artist) and exists for one reason. A
 * service started with startForegroundService owes the system a startForeground within about five
 * seconds, and media3 only calls it once it has a real notification to post, which needs something
 * playing. Started for a player that is still resolving, or for one that never starts, media3 may
 * not have posted in time, and the system throws ForegroundServiceDidNotStartInTimeException in
 * whatever runs next. So the service takes the foreground itself with the placeholder two seconds
 * in, whichever way it is going, and the placeholder never outlives the reason for it: media3
 * posting the real notification cancels it in [onUpdateNotification], and the branch that has
 * nothing to play removes it and stops in the same breath.
 *
 * Two behaviours are decided here rather than left to defaults:
 *
 * - Paused keeps the notification. Only a real end of playback takes it away: the queue ran out
 *   with repeat off, or the user pressed stop. Stopping the service is what removes it, so the
 *   shade never shows a dead player.
 * - Stop is a session command, not a button. The session accepts `com.youssef.mochimusic.STOP`
 *   from a controller, and the service stops on a real end of playback. No custom action row is
 *   shipped: one was tried, nothing has ever seen it render, and an unproven button in the shade
 *   is worse than none.
 */
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private var endWatcher: Player.Listener? = null
    /** Whether the stand-in foreground notification is up, waiting for media3's own. */
    private var placeholderShown = false
    /** The provider named in the log, so a run says which one built the notification. */
    private var providerName = "media3 default"

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        // The record comes first, so a failure anywhere below is readable from his phone instead
        // of having to be reasoned about from a gate log.
        PlaybackDiagnostics.attach(this)
        // logcat, because the diagnostics file the gate pulls has been arriving empty and these
        // are the lines that say whether the service, the session and the player ever meet.
        android.util.Log.i("MochiShade", "service onCreate")
        // The foreground promise is armed before anything that can throw. startForegroundService
        // leaves the service owing the system a startForeground within about five seconds, and
        // nothing cancels that debt: not stopping, and not an onCreate that throws half way. The
        // timer used to be armed at the end of this method, after the player and the session were
        // built, so a throw in either of them left the debt unpaid and the system threw
        // ForegroundServiceDidNotStartInTimeException three seconds later. Its body reads the
        // player null-safely, so it does not care how far the setup got.
        // The provider is named explicitly. media3's update path is invoked - the log shows it
        // twice with startInForeground=true - and nothing appears in the shade, so the default
        // provider is being lost somewhere between the service and the session. In 1.5.1 the
        // provider is set on the service, not on the session builder. If this still posts
        // nothing, the next step is a provider of our own.
        runCatching {
            setMediaNotificationProvider(
                androidx.media3.session.DefaultMediaNotificationProvider(this),
            )
            providerName = "DefaultMediaNotificationProvider"
        }.onFailure {
            PlaybackDiagnostics.record(
                "session service | provider refused: ${it.javaClass.simpleName}: ${it.message?.take(120)}",
            )
        }
        armForegroundDeadline()
        try {
            buildSession()
        } catch (error: Throwable) {
            // No session to serve, and the debt is still owed: take the foreground and leave.
            PlaybackDiagnostics.record(
                "session service | onCreate failed: " +
                    "${error.javaClass.simpleName}: ${error.message?.take(160)}",
            )
            leaveQuietly()
        }
    }

    /** The player and the media session. Split out so a throw in here cannot skip the deadline. */
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun buildSession() {
        val music = PlaybackHolder.ensure(this)
        val stop = SessionCommand(STOP_ACTION, Bundle.EMPTY)
        val built = MediaSession.Builder(this, SessionPlayer(music))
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
        // No custom layout: the notification is media3's own provider fed from this session, so
        // every control in it is one the session actually supports. A stop button was tried and is
        // not shipped: nothing has ever seen it render, and an unproven button is worse than none.
        session = built
        // media3 only posts a notification for a session it knows about. MediaNotificationManager's
        // update path returns on its first line unless `isSessionAdded(session)` is true, and a
        // session is added either by a controller binding to the service (onGetSession) or by this
        // call. Nothing binds on the emulator - the log has no onGetSession at all - so the session
        // was never added, media3's update was refused before it built anything, and the shade only
        // ever held our own placeholder. That is the whole of the missing-notification bug: not the
        // provider, not the commands, one call that was never made.
        runCatching { addSession(built) }
            .onFailure {
                PlaybackDiagnostics.record(
                    "session service | addSession refused: ${it.javaClass.simpleName}: ${it.message?.take(120)}",
                )
            }
        runCatching {
            val wrapper = built.player
            android.util.Log.i(
                "MochiShade",
                "session added=${isSessionAdded(built)} provider=${providerName} " +
                    "commands=${wrapper.availableCommands.size()} " +
                    "nextItem=${wrapper.availableCommands.contains(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)} " +
                    "prevItem=${wrapper.availableCommands.contains(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)}",
            )
        }
        // The service is often created while a track is already playing - the test starts audio
        // and then leaves the app - and in that case isPlaying never changes again, so the
        // listener below never fires. The notification is asked for once here for that case.
        if (music.exo.isPlaying) {
            runCatching { onUpdateNotification(built, true) }
                .onFailure {
                    PlaybackDiagnostics.record(
                        "session service | update on build threw: ${it.javaClass.simpleName}",
                    )
                }
        }
        android.util.Log.i(
            "MochiShade",
            "session built playing=${built.player.isPlaying} state=${built.player.playbackState} " +
                "commands=${built.player.availableCommands.size()}",
        )

        val watcher = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                // Pausing is not an ending. The queue running out with repeat off is, and so is
                // the last item finishing while repeat is off: both leave the player ended with
                // nothing after it, which is when the notification should go.
                // The player holds one media source, so asking it for a next item always says
                // no, including on the way to the track it just advanced to. The player decides
                // when the queue really ran out; this reads that.
                if (state == Player.STATE_ENDED &&
                    music.reachedEnd &&
                    music.repeatMode == RepeatMode.Off
                ) {
                    stopPlayback()
                }
            }
        }
        music.exo.addListener(watcher)
        // media3 has never called onUpdateNotification on this service: the log across a whole
        // gate run contains our onCreate, our start commands, the session built and every
        // playAudio, and not one onUpdateNotification. So the media notification was never posted
        // and the shade only ever held our placeholder. The session's own trigger is what posts
        // it, and it is idempotent, so it is called here when playback actually starts.
        music.exo.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!isPlaying) return
                val live = session ?: return
                runCatching { onUpdateNotification(live, true) }
                    .onFailure {
                        PlaybackDiagnostics.record(
                            "session service | onUpdateNotification threw: ${it.javaClass.simpleName}",
                        )
                    }
            }
        })
        endWatcher = watcher
    }

    /**
     * The deadline, two seconds out: the one thing that must happen on every path.
     *
     * A service started with startForegroundService has five seconds to call startForeground, and
     * media3 only does that when it has a notification to post, which needs something playing.
     * Started for a player that never starts, it throws ForegroundServiceDidNotStartInTimeException
     * in whatever runs next, which is how a scroll test crashed. If nothing is playing shortly
     * after the start, the service leaves instead of waiting to be killed.
     *
     * One rule for both branches, two seconds after the start rather than four: the service
     * guarantees its own foreground state whichever way it is going. Playing, or resolving and
     * about to play, it takes the foreground itself and keeps it until media3 replaces the
     * placeholder with the real notification; with nothing on the way it leaves. Four seconds was
     * too late: the system's deadline is about five, and ShadeTest showed media3 can still not
     * have posted by then even with audio running.
     */
    private fun armForegroundDeadline() {
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            val player = PlaybackHolder.music
            if (player?.isPlaying == true || player?.resolving == true) {
                takeForegroundPlaceholder()
            } else {
                leaveQuietly()
            }
        }, 2_000L)
    }

    /**
     * The foreground state the system is owed, taken by the service itself.
     *
     * Silent and minimal, and it exists only until media3 posts the real notification: the moment
     * media3 does, [onUpdateNotification] takes the placeholder away, so it can never outlive the
     * track it was standing in for.
     */
    private fun takeForegroundPlaceholder() {
        try {
            val manager = getSystemService(android.app.NotificationManager::class.java)
            // media3 may have posted the real notification already, and this placeholder then
            // replaced it: startForeground with our own id overwrites whatever the service is
            // showing. That is the shade he saw - the track playing, and a bare "Mochi" card with
            // no transport buttons, on our channel, id 41 - because the placeholder went up after
            // the real notification and nothing posted again. If anything of ours is already in
            // the shade, there is nothing to stand in for.
            val alreadyPosted = manager.activeNotifications.any {
                it.packageName == packageName && it.id != PLACEHOLDER_NOTIFICATION_ID
            }
            PlaybackDiagnostics.record(
                "session service | placeholder decision alreadyPosted=$alreadyPosted " +
                    "active=${manager.activeNotifications.map { it.id to it.packageName }}",
            )
            if (alreadyPosted) return
            val channelId = PLACEHOLDER_CHANNEL
            if (manager.getNotificationChannel(channelId) == null) {
                manager.createNotificationChannel(
                    android.app.NotificationChannel(
                        channelId,
                        "Playback",
                        android.app.NotificationManager.IMPORTANCE_LOW,
                    ),
                )
            }
            // What the shade shows is the track, not the app. media3's own notification carries
            // the title and the artist from the MediaItem, but this placeholder is what the shade
            // shows until media3 posts, and it used to read "Mochi" - the app's name where the
            // song should be. Read from the player at the moment it is posted.
            val playing = PlaybackHolder.music?.current
            val builder = android.app.Notification.Builder(this, channelId)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(playing?.title?.takeIf { it.isNotBlank() } ?: "Mochi")
                // Silent by channel: it is created at IMPORTANCE_LOW. setSilent is on the compat
                // builder, not on the platform one this uses.
                .setOnlyAlertOnce(true)
            playing?.artist?.takeIf { it.isNotBlank() }?.let { builder.setContentText(it) }
            val placeholder = builder.build()
            startForeground(PLACEHOLDER_NOTIFICATION_ID, placeholder)
            placeholderShown = true
        } catch (error: Throwable) {
            // startForeground itself refused: the start did not come while the app was visible
            // (ForegroundServiceStartNotAllowedException), or the system would not take the
            // notification. Swallowing this was the original bug, because "started" and "never
            // took the foreground" then looked identical from outside. It is recorded, and the
            // service leaves rather than staying up owing the system the call.
            PlaybackDiagnostics.record(
                "session service | startForeground refused: " +
                    "${error.javaClass.simpleName}: ${error.message?.take(160)}",
            )
            stopSelf()
        }
    }

    /** media3 has posted the real notification: the stand-in goes. */
    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        // Recorded because a shade with only our placeholder in it means media3 never posted, and
        // nothing in the app could say whether this was called at all. The gate pulls the file.
        PlaybackDiagnostics.record(
            "session service | onUpdateNotification startInForeground=$startInForegroundRequired " +
                "placeholder=$placeholderShown",
        )
        android.util.Log.i(
            "MochiShade",
            "onUpdateNotification startInForeground=$startInForegroundRequired placeholder=$placeholderShown",
        )
        super.onUpdateNotification(session, startInForegroundRequired)
        // What the system holds right after media3 was asked to post. This is the one fact that
        // separates "media3 posted nothing" from "media3 posted and the test cannot see it".
        runCatching {
            val manager = getSystemService(android.app.NotificationManager::class.java)
            val held = manager.activeNotifications
                .filter { it.packageName == packageName }
                .joinToString { "id=${it.id} actions=${it.notification.actions?.size ?: 0}" }
            val p = session.player
            android.util.Log.i(
                "MochiShade",
                "after update: [$held] commands=${p.availableCommands.size()} " +
                    "next=${p.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)} " +
                    "prev=${p.isCommandAvailable(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)} " +
                    "playing=${p.isPlaying}",
            )
        }
        if (placeholderShown) {
            runCatching {
                getSystemService(android.app.NotificationManager::class.java)
                    .cancel(PLACEHOLDER_NOTIFICATION_ID)
            }
            placeholderShown = false
        }
    }

    /**
     * Leaves when there is nothing to play, without breaking the promise a foreground service start
     * makes.
     *
     * startForegroundService obliges the service to call startForeground within about five seconds,
     * and stopping first does not cancel that obligation: the system throws
     * ForegroundServiceDidNotStartInTimeException into whatever runs next, which is exactly what
     * the gate caught in ShadeTest. So the service takes the foreground with a silent placeholder
     * and removes it in the same breath. Nothing is left in the shade.
     */
    private fun leaveQuietly() {
        try {
            val channelId = PLACEHOLDER_CHANNEL
            val manager = getSystemService(android.app.NotificationManager::class.java)
            if (manager.getNotificationChannel(channelId) == null) {
                manager.createNotificationChannel(
                    android.app.NotificationChannel(
                        channelId,
                        "Playback",
                        android.app.NotificationManager.IMPORTANCE_LOW,
                    ),
                )
            }
            val leaving = PlaybackHolder.music?.current
            val builder = android.app.Notification.Builder(this, channelId)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(leaving?.title?.takeIf { it.isNotBlank() } ?: "Mochi")
            leaving?.artist?.takeIf { it.isNotBlank() }?.let { builder.setContentText(it) }
            val placeholder = builder.build()
            startForeground(PLACEHOLDER_NOTIFICATION_ID, placeholder)
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (error: Throwable) {
            // Nothing left to do about the debt here, but it is not silent: the reason reaches
            // the diagnostics file, which is what makes it readable off his phone.
            PlaybackDiagnostics.record(
                "session service | startForeground refused on the way out: " +
                    "${error.javaClass.simpleName}: ${error.message?.take(160)}",
            )
        }
        stopSelf()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        android.util.Log.i("MochiShade", "onGetSession hasSession=${session != null}")
        return session
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        android.util.Log.i("MochiShade", "onStartCommand startId=$startId")
        return super.onStartCommand(intent, flags, startId)
    }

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

    /**
     * The player the session sees.
     *
     * ExoPlayer holds one track at a time here: the next track's URL does not exist until it is
     * resolved, so there is no playlist to hand it. A player with one item has no next command,
     * which is why the shade had play and pause but no skip buttons, and why a skip from the
     * notification did nothing. This reports the skip commands as available and forwards them to
     * the same next() and previous() the screen's buttons use, so the queue moves either way.
     */
    private class SessionPlayer(private val music: ExoMusicPlayer) :
        androidx.media3.common.ForwardingPlayer(music.exo) {

        override fun getAvailableCommands(): Player.Commands =
            super.getAvailableCommands().buildUpon()
                .addAll(
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                )
                .build()

        // The notification's buttons come from isCommandAvailable, not from the command set:
        // the log shows commands=30 with next=false and prev=false while a track plays, and that
        // is why media3 posts a notification with zero actions. Answering the question directly
        // is what gives the shade its skip buttons.
        override fun isCommandAvailable(command: Int): Boolean = when (command) {
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
            -> true
            else -> super.isCommandAvailable(command)
        }

        override fun hasNextMediaItem(): Boolean = music.queue.isNotEmpty()
        override fun hasPreviousMediaItem(): Boolean = music.queue.isNotEmpty()
        override fun seekToNext(): Unit = music.next()
        override fun seekToNextMediaItem(): Unit = music.next()
        override fun seekToPrevious(): Unit = music.previous()
        override fun seekToPreviousMediaItem(): Unit = music.previous()
    }

    private companion object {
        const val STOP_ACTION = "com.youssef.mochimusic.STOP"
        const val PLACEHOLDER_NOTIFICATION_ID = 41
        const val PLACEHOLDER_CHANNEL = "session-start"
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

    fun ensure(context: Context): ExoMusicPlayer {
        // The diagnostics go to a file as well as to the player's copy button, so a run nobody was
        // watching can still say what happened.
        PlaybackDiagnostics.attach(context)
        return music ?: synchronized(this) {
            // One resolver, one failure map. Two of them is what made the rotation invisible:
            // the player recorded the dead source where the resolver that resolves never looked.
            music ?: run {
                val audio = YouTubeAudioResolver(
                    UrlConnectionHttp(),
                    poTokens = PoTokens(context.applicationContext, UrlConnectionHttp()),
                    // The resolver's recovery side - a mint that failed, a resolve that succeeded
                    // after refusals - goes where the failures go, or it is invisible from a phone.
                    note = { line ->
                        PlaybackDiagnostics.record(line)
                        ErrorLog.record("playback", line)
                    },
                )
                ExoMusicPlayer(
                    context.applicationContext,
                    RealTrackResolver(context.applicationContext, audio = audio),
                    audioResolver = audio,
                ).also { music = it }
            }
        }
    }
}

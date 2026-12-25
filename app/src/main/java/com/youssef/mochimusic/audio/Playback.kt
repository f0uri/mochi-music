package com.youssef.mochimusic.audio

import com.youssef.mochimusic.data.ErrorLog
import android.content.Context
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.youssef.mochimusic.R
import com.youssef.mochimusic.Track
import dev.f0uri.ytmusic.catalog.DeezerCatalog
import dev.f0uri.ytmusic.exo.YtMusicPlayerFactory
import dev.f0uri.ytmusic.model.ResolvedAudio
import dev.f0uri.ytmusic.net.UrlConnectionHttp
import dev.f0uri.ytmusic.playback.PoTokens
import dev.f0uri.ytmusic.playback.ResolveException
import dev.f0uri.ytmusic.playback.StreamProbe
import dev.f0uri.ytmusic.playback.YouTubeAudioResolver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


/**
 * Where the time between a tap and sound actually goes.
 *
 * Four marks, all on the elapsed-realtime clock so nothing depends on wall time: the tap, the
 * moment resolution starts, the moment a URL exists, the moment the player is prepared, and
 * the two ends of playback (READY, first frame rendered). The gaps between them are printed as
 * one line, so a slow start can be attributed instead of guessed at.
 */
internal object PlaybackTrace {

    private var tapAt = 0L
    private var resolveStartAt = 0L
    private var resolvedAt = 0L
    private var preparedAt = 0L
    private var readyAt = 0L
    private var firstFrameAt = 0L
    private var cacheHit = false

    /** A transport press, logged so a press that never reaches the player is visible. */
    fun press(label: String) {
        android.util.Log.i("PlaybackTrace", "press:" + label)
    }

    fun tap() {
        tapAt = android.os.SystemClock.elapsedRealtime()
        resolveStartAt = 0L
        resolvedAt = 0L
        preparedAt = 0L
        readyAt = 0L
        firstFrameAt = 0L
        cacheHit = false
    }

    fun resolveStart() {
        if (resolveStartAt == 0L) resolveStartAt = android.os.SystemClock.elapsedRealtime()
    }

    fun resolved(fromCache: Boolean) {
        resolvedAt = android.os.SystemClock.elapsedRealtime()
        cacheHit = fromCache
    }

    fun prepared() {
        preparedAt = android.os.SystemClock.elapsedRealtime()
    }

    fun ready() {
        if (readyAt == 0L) readyAt = android.os.SystemClock.elapsedRealtime()
    }

    fun firstFrame() {
        if (firstFrameAt == 0L) firstFrameAt = android.os.SystemClock.elapsedRealtime()
        android.util.Log.i("PlaybackTrace", summary)
    }

    val summary: String
        get() {
            fun gap(from: Long, to: Long): String =
                if (from == 0L || to == 0L) "-" else (to - from).toString() + "ms"
            return "tap->resolveStart=" + gap(tapAt, resolveStartAt) +
                " resolve=" + gap(resolveStartAt, resolvedAt) +
                " resolved->prepared=" + gap(resolvedAt, preparedAt) +
                " prepared->ready=" + gap(preparedAt, readyAt) +
                " ready->firstFrame=" + gap(readyAt, firstFrameAt) +
                " total=" + gap(tapAt, firstFrameAt) +
                " cacheHit=" + cacheHit
        }
}

internal enum class RepeatMode { Off, All, One }

/**
 * A playback failure the UI can explain, in the user's language.
 *
 * These are separate on purpose. "No connection" is reserved for a real transport failure;
 * a bot check, an expired stream URL, a rate limit and an unavailable video each say what
 * they are, so the phone being online never gets blamed for YouTube's answer.
 */
internal enum class PlaybackProblem {
    BotGate,
    Expired,
    RateLimited,
    /**
     * YouTube answered and refused the request: a 400 "Precondition check failed", a 403, a 5xx.
     * The transport worked. This is separate from [Network] because telling someone his
     * connection is broken when the server simply refused is a lie he can check in a second.
     */
    Refused,
    Network,
    Unavailable,
    RegionBlocked,
    PaidOnly,
    NoMatch,
    Other;

    /**
     * Whether trying again can produce a different answer.
     *
     * The card used to draw its retry for all ten of these, including the four where the answer is
     * decided and a retry only reproduces it: a dead control, which he has called out before. A
     * refusal is retryable because the retry asks a different client for the URL - that is the
     * rotation, and it is the one case where the same track can play on the second ask.
     */
    val retryable: Boolean
        get() = when (this) {
            Network, RateLimited, BotGate, Expired, Refused, Other -> true
            Unavailable, RegionBlocked, PaidOnly, NoMatch -> false
        }

    /**
     * What the control says. A refusal is not "try the same thing again": it is a different client
     * that gets asked, and the label has to be honest about that.
     */
    val retryLabelRes: Int
        get() = if (this == Refused) R.string.try_another_source else R.string.retry
}

/**
 * THE SEAM.
 *
 * The only place audio comes from. The real implementation resolves the track
 * through the catalog and YouTube; nothing above this interface knows that.
 */
internal interface TrackResolver {
    suspend fun resolve(track: Track): ResolvedAudio?
}

internal class RealTrackResolver(
    context: Context? = null,
    private val catalog: DeezerCatalog = DeezerCatalog(UrlConnectionHttp()),
    private val audio: YouTubeAudioResolver = YouTubeAudioResolver(
        UrlConnectionHttp(),
        // The token minter needs a Context, so it is built here and handed in. With none the
        // resolver keeps the order it had.
        poTokens = context?.let { PoTokens(it.applicationContext, UrlConnectionHttp()) },
    ),
) : TrackResolver {
    override suspend fun resolve(track: Track): ResolvedAudio? = withContext(Dispatchers.IO) {
        val real = catalog.track(track.id)
        audio.resolveTrack(real)
    }
}

internal interface PlayerApi {
    val queue: List<Track>
    val current: Track?
    /**
     * What is actually being served, once the stream is resolved. Null until then: the screen
     * shows nothing rather than a claim, which is what the "Lossless" chip was.
     */
    val currentAudio: ResolvedAudio? get() = null
    val isPlaying: Boolean
    val positionMs: Long
    val durationMs: Long
    val shuffle: Boolean
    val repeatMode: RepeatMode
    val sourceName: String
    val problem: PlaybackProblem?
    /** True from the moment a track starts resolving until there is audio or a failure. */
    val resolving: Boolean

    fun play(track: Track, queue: List<Track> = listOf(track), sourceName: String = "Queue")
    fun toggle()
    fun next()
    fun previous()
    fun seekTo(ms: Long)
    fun toggleShuffle()
    fun cycleRepeat()
    fun upNext(): List<Track>
    fun retry()
}

/**
 * Real playback: ExoPlayer reading the resolved YouTube audio through the
 * module's cache and URL refresh.
 */
@OptIn(UnstableApi::class)
internal class ExoMusicPlayer(
    context: Context,
    private val resolver: TrackResolver,
    // Injectable so a test can own its own cache folder: media3 allows only one SimpleCache
    // per directory in a process, and two test players would otherwise collide.
    cacheDir: java.io.File = java.io.File(context.applicationContext.cacheDir, "ytmusic-media"),
    /**
     * The same resolver the track resolver resolves through, handed in rather than built here.
     *
     * It used to be built here while [resolver] built its own, so this one recorded the dead
     * source on a failure map that the other one never read: the rotation asked the same client
     * again and his phone showed attempt 1, 2 and 3 all `source=newpipe:VISIONOS`.
     */
    private val audioResolver: YouTubeAudioResolver = YouTubeAudioResolver(
        UrlConnectionHttp(),
        poTokens = PoTokens(context.applicationContext, UrlConnectionHttp()),
    ),
) : PlayerApi {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    /**
     * The session service wraps this player, so it is exposed. Audio focus is handled by
     * the player itself and headphones being unplugged pauses playback: both are what make
     * leaving the app safe.
     */
    internal val exo: ExoPlayer = ExoPlayer.Builder(appContext)
        .setAudioAttributes(
            androidx.media3.common.AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            /* handleAudioFocus = */ true,
        )
        .setHandleAudioBecomingNoisy(true)
        // Without this the network stack sleeps with the screen and the stream dies in the
        // background, which is the other half of "the song cuts after a while". Every player
        // this one is measured against sets it; WAKELOCK is already in the manifest.
        .setWakeMode(androidx.media3.common.C.WAKE_MODE_NETWORK)
        .build()
    private val factory = YtMusicPlayerFactory(appContext, audioResolver, cacheDir = cacheDir)
    private var ticker: Job? = null
    /** The resolve in flight, so a newer tap can cancel it rather than race it. */
    private var resolveJob: Job? = null
    /**
     * Tracks that would not resolve in this session. A queue that stops on the first track that
     * fails is the bug he reported as "next does not advance": the button moved, the audio did
     * not, and the old track stayed on screen behind an error. The player now walks past them.
     */
    private val failedTracks = mutableSetOf<String>()
    /**
     * True when playback ended at the end of the queue rather than between two tracks. The
     * service reads this instead of asking the player for a next item: the player holds one
     * media source, so it always answers "no next item" and would stop the session on the way
     * to the track it just advanced to.
     */
    @Volatile
    internal var reachedEnd = false
        private set
    /** Resolved URLs kept per track while they are still valid, so a replay does not re-resolve. */
    private val resolvedByTrack = mutableMapOf<String, ResolvedAudio>()

    /**
     * How many times this track has been tried, across resolution and playback.
     *
     * The record used to compare the track id with the last retried one, so it could only ever say
     * 1 or 2: his phone showed four entries on one track reading 1, 2, 2, 2 while three clients
     * were asked. A count says how many things were tried, which is the number that tells you
     * whether the rotation is moving.
     */
    private val attemptsByTrack = mutableMapOf<String, Int>()

    /**
     * Tell the resolver which client minted the URL that just failed.
     *
     * This used to read the dead resolution out of [resolvedByTrack], and the parallel probe
     * removes that entry - so when the probe got there first, no failure was recorded, the cache
     * kept the URL, and the retry asked the same client again. His phone showed exactly that:
     * four entries on one track, every one of them source=newpipe:VISIONOS. The audio that failed
     * is in hand at both call sites, so it is named directly instead of looked up.
     */
    private fun noteDeadSource(trackId: String, dead: ResolvedAudio?) {
        if (dead == null) return
        audioResolver.noteFailure(dead.videoId, dead.source)
        resolvedByTrack.remove(trackId)
    }

    private fun nextAttempt(trackId: String): Int {
        val n = (attemptsByTrack[trackId] ?: 0) + 1
        attemptsByTrack[trackId] = n
        return n
    }

    override var queue by mutableStateOf<List<Track>>(emptyList())
        private set
    override var current by mutableStateOf<Track?>(null)
        private set
    override var currentAudio by mutableStateOf<ResolvedAudio?>(null)
        private set
    override var isPlaying by mutableStateOf(false)
        private set
    override var positionMs by mutableStateOf(0L)
        private set
    override var durationMs by mutableStateOf(0L)
        private set
    override var shuffle by mutableStateOf(false)
        private set
    override var repeatMode by mutableStateOf(RepeatMode.Off)
        private set
    override var sourceName by mutableStateOf("")
        private set
    override var problem by mutableStateOf<PlaybackProblem?>(null)
        private set
    override var resolving by mutableStateOf(false)
        private set

    init {
        exo.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    PlaybackTrace.ready()
                    durationMs = exo.duration.takeIf { it > 0 && it != C.TIME_UNSET } ?: durationMs
                }
                // A track that reaches its end moves the queue on. Nothing used to: the player
                // holds one media source, so the player itself has no next item, and the only
                // end handler in the app stopped the service. Every track therefore ended in
                // silence and took the session with it. With repeat off, the next track in
                // queue order takes over here; only a queue with nothing after the current
                // track is a real end, and that is what the service is told.
                if (state == Player.STATE_ENDED) {
                    val next = if (repeatMode == RepeatMode.Off) following() else null
                    reachedEnd = next == null
                    if (next != null) {
                        PlaybackTrace.press("auto-next")
                        play(next, queue, sourceName)
                    }
                }
            }

            override fun onRenderedFirstFrame() {
                PlaybackTrace.firstFrame()
            }

            override fun onPlayerError(error: PlaybackException) {
                // The variable parts of a failure, recorded before it is interpreted: position,
                // whether it was playing or waiting, the buffer, the code, and how long the URL
                // had been alive. He will hit this three times and hand over three records.
                // Read once and used by both records: the diagnostics file the gate pulls, and
                // the line that leaves the phone.
                val audio = current?.let { resolvedByTrack[it.id] }
                runCatching {
                    PlaybackDiagnostics.record(
                        buildString {
                            append("at ").append(nowIso())
                            append(" | track=").append(current?.id ?: "?")
                            append(" | pos=").append(exo.currentPosition).append("ms")
                            append(" | playing=").append(exo.isPlaying)
                            append(" | state=").append(exo.playbackState)
                            append(" | buffered=").append(exo.bufferedPercentage).append("%")
                            append(" | errCode=").append(error.errorCode)
                            append(" | errName=").append(error.errorCodeName)
                            append(" | msg=").append(error.message?.take(160))
                            append(" | cause=").append(error.cause?.javaClass?.simpleName)
                            append(" | causeMsg=").append(error.cause?.message?.take(160))
                            append(" | urlAgeMs=").append(
                                audio?.let { System.currentTimeMillis() - it.resolvedAtMs } ?: -1,
                            )
                            append(" | urlExpiresInMs=").append(
                                audio?.let { it.expiresAtMs - System.currentTimeMillis() } ?: -1,
                            )
                            append(" | itag=").append(audio?.itag ?: -1)
                            // Which client minted the URL. Without it a 403 cannot be blamed on
                            // a client, and rotating clients is a guess.
                            append(" | source=").append(audio?.source ?: "?")
                            // YouTube's newer URLs carry a poToken and a playback nonce. Their
                            // presence is what separates "this client is not trusted" from "this
                            // URL was minted without the token the client needs".
                            append(" | pot=").append(audio?.url?.contains("pot=") ?: false)
                            append(" | cpn=").append(audio?.url?.contains("cpn=") ?: false)
                            // YouTube's own words for the refusal. A 403 is otherwise a guess
                            // between attestation, a stale signature and a missing token.
                            append(" | body=").append(refusalBody(error))
                            append(" | mime=").append(audio?.mimeType ?: "?")
                            append(" | bitrateKbps=").append(audio?.bitrateKbps ?: -1)
                            append(" | throttled=").append(audio?.hasThrottleParam ?: false)
                        },
                    )
                }
                // The HTTP status can sit anywhere in the chain: media3 wraps a bad response in
                // a source exception before it reaches here. Reading only the first cause missed
                // it, and a 403 on the audio URL then fell through to "IOException = Network",
                // which is how a refused stream told the user his connection was broken while he
                // was online. The whole chain is walked now.
                val code = httpCodeIn(error)
                val reason = error.cause
                problem = when {
                    // 410 is gone, and a link that is gone is what "expired" means. 403 is not:
                    // his record from 12:31 today carried urlAgeMs=14059 and urlExpiresInMs=21584316
                    // - a fourteen-second-old URL with six hours left - and the app called it
                    // expired. That label sent two people looking at URL lifetime for a day, and
                    // the refusal it actually was is already a problem type of its own.
                    code == 410 -> PlaybackProblem.Expired
                    code == 403 -> PlaybackProblem.Refused
                    code == 429 -> PlaybackProblem.RateLimited
                    // A server that answered and refused is not a broken connection.
                    code != null && code >= 400 -> PlaybackProblem.Refused
                    reason is java.io.IOException -> PlaybackProblem.Network
                    else -> PlaybackProblem.Other
                }
                // A dead stream URL is the one failure we can fix on the spot: drop the
                // cached resolution and resolve the same track again, once.
                // The record leaves the phone on its own now, so the next cut reports itself
                // instead of waiting for him to paste diagnostics by hand.
                // The record leaves the phone now, so the message must not carry the exception's
                // own text: for a data-source failure that text can contain the signed stream URL,
                // which is a working link to the track. The problem, the HTTP code, the track, the
                // source and the cause are what made the cut diagnosable, and none of them is a
                // URL. The response body is the one exception, and it goes through refusalBody,
                // which strips URLs out of it before it is stored.
                val failing = current?.id
                // Which attempt this is. A second failure on the same track reads as a retry
                // rather than as a duplicate of the first, which is what the log showed: two
                // identical lines five seconds apart with no way to tell them apart.
                val attempt = failing?.let { nextAttempt(it) } ?: 0
                ErrorLog.record(
                    "playback",
                    "problem=$problem code=$code track=$failing attempt=$attempt " +
                        "source=${audio?.source ?: "?"} " +
                        "pot=${audio?.url?.contains("pot=") ?: false} " +
                        "cpn=${audio?.url?.contains("cpn=") ?: false} " +
                        "body=${refusalBody(error)} " +
                        "cause=${error::class.java.simpleName}",
                )
                // Both of these are answered by asking again with a fresh resolution: a dead
                // link because the URL is stale, a refusal because the retry names the client
                // that minted it and the resolver skips that client. The condition is deliberately
                // tied to the two problem types rather than to "anything retryable": if the
                // classification above changes and this does not, the retry stops happening in
                // silence, which is worse than the mislabel was.
                val refreshable = problem == PlaybackProblem.Expired || problem == PlaybackProblem.Refused
                if (refreshable && failing != null && refreshedTrackId != failing) {
                    refreshedTrackId = failing
                    scope.launch {
                        val track = current ?: return@launch
                        // Where the listener actually was. Re-preparing the same track used to
                        // start it at zero, so a stream that hiccuped halfway felt like the song
                        // died and restarted. The retry resumes where it stopped.
                        val resumeAt = positionMs
                        // The resolver keeps its own cache, keyed by video id, and play() below
                        // goes through it: without this the "retry" handed back the very URL that
                        // had just been refused, which is why the second entry five seconds later
                        // was the same 403 on the same track. A retry after Expired is a fresh
                        // resolution or it is nothing.
                        // The source that minted the dead URL is named, so the retry asks a
                        // different client instead of replaying the same order: a client-level
                        // rejection would otherwise produce the same refusal every time.
                        noteDeadSource(track.id, audio)
                        problem = null
                        play(track, queue, sourceName, startAtMs = resumeAt)
                    }
                }
            }
        })
        startTicker()
    }

    override fun play(track: Track, queue: List<Track>, sourceName: String) {
        play(track, queue, sourceName, startAtMs = 0L)
    }

    /**
     * The same, resuming at a position. Used by the retry after a dead stream URL: the listener
     * was somewhere in the track, and starting over is the difference between a hiccup and the
     * song dying.
     */
    private fun play(track: Track, queue: List<Track>, sourceName: String, startAtMs: Long) {
        PlaybackTrace.tap()
        // The record of what he listened to is written where listening starts, not in one
        // button: an album, a genre, the queue and the shade all come through here.
        runCatching { com.youssef.mochimusic.data.PlayLog.record(appContext, track) }
        // The session service is started off the tap path. Its onCreate builds the media session
        // on the main thread, and doing that before the state changed meant the first frame of
        // the new screen waited for it: the tap looked dead for as long as it took.
        //
        // startForegroundService, not startService. A media session service posts its
        // notification by going to the foreground, and the dumpsys of the failing run shows this
        // one created, started and never promoted: startForegroundCount=0. The failure used to be
        // swallowed by a runCatching, so "started" and "never started" looked the same from
        // outside; the outcome is recorded now instead.
        scope.launch(Dispatchers.IO) {
            // Only the shared player has a session behind it. A player a test built for itself has
            // none, so starting the foreground service for it gives the system a service that can
            // never post and dies with ForegroundServiceDidNotStartInTimeException.
            if (PlaybackHolder.music !== this@ExoMusicPlayer) return@launch
            val started = try {
                androidx.core.content.ContextCompat.startForegroundService(
                    appContext,
                    android.content.Intent(appContext, PlaybackService::class.java),
                )
                "startForegroundService"
            } catch (error: Throwable) {
                "startForegroundService failed: ${error.javaClass.simpleName}: ${error.message?.take(120)}"
            }
            PlaybackDiagnostics.record("session service | $started")
        }
        this.queue = queue.ifEmpty { listOf(track) }
        this.sourceName = sourceName
        reachedEnd = false
        // A different track is a fresh chance at one retry; the same track keeps its budget.
        if (current?.id != track.id) refreshedTrackId = null
        current = track
        positionMs = startAtMs.coerceAtLeast(0L)
        durationMs = track.durationMs
        problem = null

        // A tap supersedes whatever was resolving. Without this, a second tap's audio could land
        // after the first one's and the player would end up on the track nobody asked for last,
        // which is what made next and previous look unresponsive.
        resolveJob?.cancel()

        val cached = resolvedByTrack[track.id]?.takeIf { !it.expiresSoon() }
        if (cached != null) {
            resolving = false
            PlaybackTrace.resolved(fromCache = true)
            playAudio(cached, startAtMs)
            return
        }

        // Set before anything suspends, so the button reads as working on the very next frame
        // rather than five seconds later when the resolve returns.
        resolving = true
        resolveJob = scope.launch {
            try {
                PlaybackTrace.resolveStart()
                var failure: Throwable? = null
                val audio = try {
                    // The debug seam: a test hands back a local file here so play() runs exactly as
                    // it does on a tap. Null in every release run.
                    com.youssef.mochimusic.DebugFlags.localAudioUrl
                        ?.let { local -> localResolved(track, local) }
                        ?: resolver.resolve(track)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    failure = error
                    null
                }
                // A newer tap owns the player now: neither its audio nor its failure may land
                // here. This is what kept a cancelled resolve from painting an error over a
                // track that was playing fine.
                if (current?.id != track.id) return@launch
                if (audio == null) {
                    // Until now this path wrote nothing at all. A rotation could ask every client,
                    // be refused by all of them, and the phone kept no record: the card said the
                    // track could not be played and the log said nothing, which is how an evening
                    // gets spent guessing. One line per client, in the order they were asked.
                    recordResolution(track, failure)
                    failedTracks.add(track.id)
                    val next = nextUntried(track)
                    if (next != null) {
                        // The queue keeps moving instead of parking on a song that will never
                        // play. No card goes on the next track: it is working, and the ring
                        // says so. Only a queue with nothing left says why it stopped.
                        play(next, queue, sourceName)
                        return@launch
                    }
                    // Nothing left that has not already failed: this is where it stops, and the
                    // card says why.
                    problem = problemFor(failure)
                    return@launch
                }
                PlaybackTrace.resolved(fromCache = false)
                resolvedByTrack[track.id] = audio
                failedTracks.remove(track.id)
                playAudio(audio, startAtMs)
            } finally {
                if (current?.id == track.id) resolving = false
            }
        }
    }

    /** A resolved stream backed by a local file, for the debug seam above and nothing else. */
    private fun localResolved(track: Track, url: String): ResolvedAudio {
        val now = System.currentTimeMillis()
        return ResolvedAudio(
            videoId = "local-" + track.id,
            title = track.title,
            uploader = track.artist,
            durationSec = track.durationMs / 1000L,
            url = url,
            itag = 140,
            // The mime type follows the file the seam was given: media3 picks its extractor from
            // it, and an explicit type that does not match the bytes fails to open.
            mimeType = when {
                url.endsWith(".m4a", true) || url.endsWith(".mp4", true) -> "audio/mp4"
                url.endsWith(".wav", true) -> "audio/wav"
                else -> "audio/mp4"
            },
            bitrateKbps = 352,
            codec = "aac",
            source = "debug:local",
            resolvedAtMs = now,
            expiresAtMs = now + 3_600_000L,
            hasThrottleParam = false,
        )
    }

    /**
     * The track after the current one in listening order, or null at the end of the queue.
     * No wrap: reaching the last track is the end of playback, which is what stops the service.
     * The end of a track uses this rather than [next], whose wrap is right for the button and
     * wrong for the queue running out.
     */
    internal fun following(): Track? {
        val c = current ?: return null
        if (queue.size <= 1) return null
        val i = queue.indexOfFirst { it.id == c.id }
        if (i < 0) return null
        return if (shuffle) {
            queue.indices.filter { it != i }.randomOrNull()?.let { queue[it] }
        } else {
            queue.getOrNull(i + 1)
        }
    }

    /**
     * The next track in queue order that has not already failed this session, or null when the
     * queue has been walked to the end. Repeat and shuffle do not apply: this is about finding
     * something that plays, not about the listening order.
     */
    private fun nextUntried(from: Track): Track? {
        if (queue.size <= 1) return null
        val start = queue.indexOfFirst { it.id == from.id }
        if (start < 0) return queue.firstOrNull { it.id !in failedTracks && it.id != from.id }
        for (step in 1 until queue.size) {
            val candidate = queue[(start + step) % queue.size]
            if (candidate.id != from.id && candidate.id !in failedTracks) return candidate
        }
        return null
    }

    /** One place that decides which failure the screen shows. */
    /**
     * What every client answered, one line each, for a resolve that never produced a URL.
     *
     * The label is the same string that would have ended up as the source, so a record from this
     * path reads like one from playback. The detail is the client's own message, sanitized the way
     * a refusal body is: a resolver message can carry a URL, and a URL to the track is the one
     * thing that must not leave the phone.
     */
    private fun recordResolution(track: Track, failure: Throwable?) {
        val resolve = generateSequence(failure) { it.cause }
            .filterIsInstance<ResolveException>()
            .firstOrNull { it.attempts.isNotEmpty() }
        val tried = resolve?.attempts.orEmpty()
        if (tried.isEmpty()) {
            ErrorLog.record(
                "resolve",
                "problem=${problemFor(failure)} track=${track.id} attempt=1 source=? " +
                    "body=${refusalBody(failure)} " +
                    "cause=${failure?.let { it::class.java.simpleName } ?: "-"}",
            )
            return
        }
        // The counter continues from the number of clients that were actually asked.
        attemptsByTrack[track.id] = tried.size
        tried.forEachIndexed { index, attempt ->
            ErrorLog.record(
                "resolve",
                "problem=${problemFor(failure)} track=${track.id} attempt=${index + 1} " +
                    "source=${attempt.label} status=${attempt.status} " +
                    "body=${sanitizeBody(attempt.detail)}",
            )
        }
    }

    private fun problemFor(error: Throwable?): PlaybackProblem = when (error) {
        is ResolveException.BotGate -> PlaybackProblem.BotGate
        is ResolveException.RateLimited -> PlaybackProblem.RateLimited
        is ResolveException.RegionBlocked -> PlaybackProblem.RegionBlocked
        is ResolveException.PaidOnly -> PlaybackProblem.PaidOnly
        is ResolveException.LowConfidence -> PlaybackProblem.NoMatch
        is ResolveException.Unavailable, is ResolveException.AgeRestricted -> PlaybackProblem.Unavailable
        is ResolveException.Http -> PlaybackProblem.Refused
        is ResolveException.Network -> PlaybackProblem.Network
        else -> PlaybackProblem.Other
    }

    /**
     * One line, no URLs, at most 200 characters. Everything that leaves the phone through the
     * error log goes through this: a refusal body can echo the signed stream link back, and that
     * link is a working URL to the track.
     */
    private fun sanitizeBody(raw: String): String = raw
        .replace(Regex("https?://\\S+"), "<url>")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(200)

    /**
     * YouTube's own words for a refused request, one line, stripped of anything that looks like a
     * URL. For a 403 on a googlevideo URL the body is a short text naming the reason, and it is
     * the only place the actual cause is written down; but the response can echo the signed link
     * back, and that link is a working URL to the track, so URLs never survive this.
     */
    private fun refusalBody(error: Throwable?): String {
        var node: Throwable? = error
        var depth = 0
        while (node != null && depth < 8) {
            val body = (node as? androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)
                ?.responseBody
            if (body != null && body.isNotEmpty()) {
                val text = sanitizeBody(String(body, Charsets.UTF_8))
                return if (text.isEmpty()) "-" else text
            }
            node = node.cause
            depth++
        }
        return "-"
    }

    /** The HTTP status anywhere in an error chain, or null when the failure never got an answer. */
    private fun httpCodeIn(error: Throwable?): Int? {
        var node: Throwable? = error
        var depth = 0
        while (node != null && depth < 8) {
            val code = (node as? androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)
                ?.responseCode
            if (code != null && code > 0) return code
            node = node.cause
            depth++
        }
        return null
    }

    private fun playAudio(audio: ResolvedAudio, startAtMs: Long = 0L) {
        // The chip on the player reads this: the codec and the bitrate that are actually being
        // served, from the resolved stream, instead of the "Lossless" the app used to print over
        // a 128-256 kbps YouTube stream.
        currentAudio = audio
        android.util.Log.i(
            "MochiShade",
            "playAudio codec=${audio.codec} bitrate=${audio.bitrateKbps} source=${audio.source}",
        )
        // The service is started at the tap, but a resolve can take longer than the four seconds
        // the service waits before stopping itself when nothing is playing. So the moment audio
        // really starts is the moment that has to guarantee a running service: without this, a
        // slow first play would have no session and no notification, which is the bug coming back
        // in a narrower form. startForegroundService on a service that is already running only
        // delivers another start command.
        if (PlaybackHolder.music === this) {
            runCatching {
                androidx.core.content.ContextCompat.startForegroundService(
                    appContext,
                    android.content.Intent(appContext, PlaybackService::class.java),
                )
            }
        }
        runCatching {
            // A player that has already failed holds its error state: handing it a new source
            // without stopping first leaves it there, and the retry after a 403 never played and
            // never failed again, which is why the screen went quiet instead of saying "expired".
            if (exo.playbackState == Player.STATE_IDLE || exo.playerError != null) exo.stop()
            // The cover the catalog already has goes with the audio, so the shade and the lock
            // screen show the album instead of an empty square.
            exo.setMediaSource(factory.mediaSource(audio, current?.artUrl))
            exo.prepare()
            // The seek has to come after prepare: before it the player has no timeline and the
            // position is dropped.
            if (startAtMs > 0L) exo.seekTo(startAtMs)
            PlaybackTrace.prepared()
            exo.playWhenReady = true
            // Beside the preparation that just started, never in front of it. The tap has to
            // start something immediately, and a round trip of dead time is the one thing he has
            // already complained about.
            probeBesidePreparation(audio, startAtMs)
        }.onFailure { problem = PlaybackProblem.Other }
    }

    /**
     * Ask the URL for two bytes while the player is already preparing it, and cancel that
     * preparation if the URL is refused.
     *
     * The same check the resolver would have made, moved off the path to first sound: a 403 is
     * still caught before he hears anything, the client is still rotated, and the player's
     * preparation is stopped rather than waited on.
     */
    private fun probeBesidePreparation(audio: ResolvedAudio, startAtMs: Long) {
        val trackId = current?.id ?: return
        scope.launch {
            val probe = withContext(Dispatchers.IO) {
                runCatching { audioResolver.probeStream(audio.url) }.getOrDefault(StreamProbe(-1))
            }
            // No verdict: not a YouTube stream host, or the probe's own request failed. The
            // player's answer stands.
            if (probe.code < 0 || probe.code == 206 || probe.code == 200) return@launch
            if (current?.id != trackId) return@launch
            // The player got there first and is really playing: the probe was stricter than the
            // thing that matters, so it does not get to interrupt a track that works.
            if (exo.isPlaying && exo.playbackState == Player.STATE_READY) return@launch

            val body = sanitizeBody(probe.body)
            PlaybackDiagnostics.record(
                "probe | refused code=${probe.code} track=$trackId source=${audio.source} " +
                    "pot=${audio.url.contains("pot=")} cpn=${audio.url.contains("cpn=")} body=$body",
            )
            // The preparation in flight is cancelled rather than left to fail on its own: it
            // would take a timeout to say what the probe already knows.
            runCatching { exo.stop() }
            val retried = refreshedTrackId == trackId
            val attempt = nextAttempt(trackId)
            ErrorLog.record(
                "playback",
                "problem=Refused code=${probe.code} track=$trackId attempt=$attempt " +
                    "source=${audio.source} pot=${audio.url.contains("pot=")} " +
                    "cpn=${audio.url.contains("cpn=")} body=$body cause=probe",
            )
            if (retried) {
                // The retry is spent and the next client's URL is refused too. That is the one
                // case he has to be told, because there is nothing left to try.
                problem = PlaybackProblem.Refused
                return@launch
            }
            refreshedTrackId = trackId
            noteDeadSource(trackId, audio)
            problem = null
            // The recovery side of the record. Without it "the retry worked" and "the retry never
            // ran" both leave one line behind, which is exactly what his phone showed: two
            // refusals twelve minutes apart, both at attempt 1, and no way to tell them apart.
            PlaybackDiagnostics.record("retry | rotating from=${audio.source} attempt=$attempt")
            ErrorLog.record(
                "playback",
                "retry | rotating from=${audio.source} attempt=$attempt track=$trackId",
            )
            val track = current ?: return@launch
            play(track, queue, sourceName, startAtMs = startAtMs)
        }
    }

    override fun toggle() {
        // After a failure, or while a resolve is still in flight, there is no media in the
        // player: exo.play() would be a no-op and the button would look dead. Ask again instead.
        if (exo.playbackState == Player.STATE_IDLE) {
            val track = current
            if (track != null && !resolving) play(track, queue, sourceName)
            return
        }
        if (exo.isPlaying) exo.pause() else exo.play()
    }

    override fun next() {
        PlaybackTrace.press("next")
        val c = current ?: return
        val i = queue.indexOfFirst { it.id == c.id }
        if (i < 0) {
            // The queue does not know the current track (it was replaced under us). Starting the
            // queue is better than a button that does nothing.
            queue.firstOrNull()?.let { play(it, queue, sourceName) }
            return
        }
        val target = if (shuffle) {
            queue.indices.filter { it != i }.randomOrNull() ?: i
        } else {
            (i + 1) % queue.size
        }
        play(queue[target], queue, sourceName)
    }

    override fun previous() {
        PlaybackTrace.press("previous")
        if (positionMs > 3_000L) {
            seekTo(0L)
            return
        }
        val c = current ?: return
        val i = queue.indexOfFirst { it.id == c.id }
        if (i <= 0) {
            seekTo(0L)
            return
        }
        play(queue[i - 1], queue, sourceName)
    }

    override fun seekTo(ms: Long) {
        positionMs = ms.coerceAtLeast(0L)
        exo.seekTo(positionMs)
    }

    override fun toggleShuffle() {
        shuffle = !shuffle
    }

    override fun cycleRepeat() {
        repeatMode = when (repeatMode) {
            RepeatMode.Off -> RepeatMode.All
            RepeatMode.All -> RepeatMode.One
            RepeatMode.One -> RepeatMode.Off
        }
        exo.repeatMode = when (repeatMode) {
            RepeatMode.Off -> Player.REPEAT_MODE_OFF
            RepeatMode.All -> Player.REPEAT_MODE_ALL
            RepeatMode.One -> Player.REPEAT_MODE_ONE
        }
    }

    override fun upNext(): List<Track> {
        val c = current ?: return queue
        val i = queue.indexOfFirst { it.id == c.id }
        if (i < 0 || i + 1 >= queue.size) return emptyList()
        return queue.subList(i + 1, queue.size)
    }

    override fun retry() {
        val track = current ?: return
        play(track, queue, sourceName)
    }

    /** Releases the player and the cache. Called when the service goes away. */
    fun release() {
        ticker?.cancel()
        exo.release()
        factory.release()
        scope.cancel()
    }

    /**
     * The track a dead URL has already been re-resolved for. It used to be a boolean that play()
     * reset, so a retry cleared the flag it had just set and the app retried the same dead URL
     * forever: the screen kept being wiped back to "nothing wrong" and the card never settled.
     * Keyed on the track instead, so each track gets exactly one retry.
     */
    private var refreshedTrackId: String? = null

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                positionMs = exo.currentPosition.coerceAtLeast(0L)
                val d = exo.duration
                if (d > 0 && d != C.TIME_UNSET) durationMs = d
                delay(250)
            }
        }
    }
}

/**
 * Static player used by the JVM screenshot renders: same interface, no
 * ExoPlayer, no device.
 */
internal class PreviewPlayer(
    initialQueue: List<Track> = emptyList(),
    index: Int = 0,
    playing: Boolean = true,
    position: Long = 92_000L,
    initialShuffle: Boolean = false,
    initialRepeat: RepeatMode = RepeatMode.All,
    initialSource: String = "Late Night Drive",
) : PlayerApi {
    override var queue: List<Track> = initialQueue
        private set
    override var current: Track? = initialQueue.getOrNull(index)
        private set
    override var isPlaying: Boolean = playing
        private set
    override var positionMs: Long = position
        private set
    override var durationMs: Long = initialQueue.getOrNull(index)?.durationMs ?: 222_000L
        private set
    override var shuffle: Boolean = initialShuffle
        private set
    override var repeatMode: RepeatMode = initialRepeat
        private set
    override var sourceName: String = initialSource
        private set
    override var problem: PlaybackProblem? = null
    override val resolving: Boolean = false

    override fun play(track: Track, queue: List<Track>, sourceName: String) {
        this.queue = queue
        this.sourceName = sourceName
        current = track
        positionMs = 0L
        durationMs = track.durationMs
        isPlaying = true
    }

    override fun toggle() {
        isPlaying = !isPlaying
    }

    override fun next() {
        val i = queue.indexOfFirst { it.id == current?.id }
        current = queue[(i + 1).coerceIn(0, queue.lastIndex.coerceAtLeast(0))]
        positionMs = 0L
    }

    override fun previous() {
        positionMs = 0L
    }

    override fun seekTo(ms: Long) {
        positionMs = ms
    }

    override fun toggleShuffle() {
        shuffle = !shuffle
    }

    override fun cycleRepeat() {
        repeatMode = when (repeatMode) {
            RepeatMode.Off -> RepeatMode.All
            RepeatMode.All -> RepeatMode.One
            RepeatMode.One -> RepeatMode.Off
        }
    }

    override fun upNext(): List<Track> {
        val i = queue.indexOfFirst { it.id == current?.id }
        if (i < 0 || i + 1 >= queue.size) return emptyList()
        return queue.subList(i + 1, queue.size)
    }

    override fun retry() = Unit
}

/** Local time to the second, for the failure record. */
private fun nowIso(): String =
    java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
        .format(java.util.Date())

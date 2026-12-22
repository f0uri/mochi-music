package com.youssef.mochimusic.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.youssef.mochimusic.Catalog
import com.youssef.mochimusic.R
import com.youssef.mochimusic.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal enum class RepeatMode { Off, All, One }

internal data class ResolvedAudio(val uri: String)

/**
 * THE SEAM.
 *
 * This is the only place a real audio source plugs in. The app ships with
 * [BundledSampleResolver], which returns one bundled loop for every track so the
 * player, the scrubber and the queue can be exercised end to end. A real
 * resolver (for example a YouTube-backed one) implements this interface and is
 * passed to [SamplePlayer] instead. Nothing above this line knows where audio
 * comes from, and no key, URL or token lives in the app.
 */
internal interface TrackResolver {
    suspend fun resolve(track: Track): ResolvedAudio?
}

internal class BundledSampleResolver(private val context: Context) : TrackResolver {
    private val sampleUri: String by lazy {
        "android.resource://${context.packageName}/${R.raw.sample_loop}"
    }

    override suspend fun resolve(track: Track): ResolvedAudio = ResolvedAudio(sampleUri)
}

internal interface PlayerApi {
    val queue: List<Track>
    val current: Track?
    val isPlaying: Boolean
    val positionMs: Long
    val durationMs: Long
    val shuffle: Boolean
    val repeatMode: RepeatMode
    val liked: Set<String>
    val sourceName: String

    fun play(track: Track, queue: List<Track> = listOf(track), sourceName: String = "Queue")
    fun toggle()
    fun next()
    fun previous()
    fun seekTo(ms: Long)
    fun toggleShuffle()
    fun cycleRepeat()
    fun toggleLike(id: String)
    fun upNext(): List<Track>
}

/** Real playback of the bundled loop through MediaPlayer. */
internal class SamplePlayer(
    private val context: Context,
    private val resolver: TrackResolver,
) : PlayerApi {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mp: MediaPlayer? = null
    private var ticker: Job? = null

    override var queue by mutableStateOf<List<Track>>(emptyList())
        private set
    override var current by mutableStateOf<Track?>(null)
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
    override var liked by mutableStateOf(setOf("t1", "t5"))
        private set
    override var sourceName by mutableStateOf("Queue")
        private set

    override fun play(track: Track, queue: List<Track>, sourceName: String) {
        this.queue = queue.ifEmpty { listOf(track) }
        this.sourceName = sourceName
        current = track
        positionMs = 0L
        durationMs = track.durationMs
        startTicker()
        scope.launch {
            val audio = runCatching { resolver.resolve(track) }.getOrNull() ?: return@launch
            load(audio.uri)
        }
    }

    private fun load(uri: String) {
        release()
        val player = MediaPlayer()
        mp = player
        runCatching {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            player.setDataSource(context, Uri.parse(uri))
            player.setOnPreparedListener {
                durationMs = it.duration.toLong().takeIf { d -> d > 0 } ?: durationMs
                it.start()
                isPlaying = true
            }
            player.setOnCompletionListener { onEnded() }
            player.prepareAsync()
        }.onFailure { isPlaying = false }
    }

    private fun onEnded() {
        when (repeatMode) {
            RepeatMode.One -> current?.let { play(it, queue, sourceName) }
            else -> {
                val atEnd = queue.lastOrNull()?.id == current?.id
                if (atEnd && repeatMode == RepeatMode.Off) {
                    isPlaying = false
                    positionMs = durationMs
                } else {
                    next()
                }
            }
        }
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                val p = mp
                if (p != null && isPlaying) {
                    positionMs = runCatching { p.currentPosition.toLong() }.getOrDefault(positionMs)
                }
                delay(250)
            }
        }
    }

    override fun toggle() {
        val p = mp
        if (p == null) {
            current?.let { play(it, queue, sourceName) }
            return
        }
        if (isPlaying) {
            runCatching { p.pause() }
            isPlaying = false
        } else {
            runCatching { p.start() }
            isPlaying = true
        }
    }

    override fun next() {
        val c = current ?: return
        val i = queue.indexOfFirst { it.id == c.id }
        if (i < 0) return
        val target = if (shuffle) {
            queue.indices.filter { it != i }.randomOrNull() ?: i
        } else {
            (i + 1) % queue.size
        }
        play(queue[target], queue, sourceName)
    }

    override fun previous() {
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
        runCatching { mp?.seekTo(positionMs.toInt()) }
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

    override fun toggleLike(id: String) {
        liked = if (id in liked) liked - id else liked + id
    }

    override fun upNext(): List<Track> {
        val c = current ?: return queue
        val i = queue.indexOfFirst { it.id == c.id }
        if (i < 0 || i + 1 >= queue.size) return emptyList()
        return queue.subList(i + 1, queue.size)
    }

    private fun release() {
        runCatching { mp?.release() }
        mp = null
        isPlaying = false
    }
}

/**
 * Static player used for the JVM screenshot renders: same interface, no
 * MediaPlayer, no device. It renders the paused/playing state exactly as the
 * real player would.
 */
internal class PreviewPlayer(
    initialQueue: List<Track> = Catalog.tracks.take(5),
    index: Int = 0,
    playing: Boolean = true,
    position: Long = 92_000L,
    initialShuffle: Boolean = false,
    initialRepeat: RepeatMode = RepeatMode.All,
    initialLiked: Set<String> = setOf("t1"),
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
    override var liked: Set<String> = initialLiked
        private set
    override var sourceName: String = initialSource
        private set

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
        current = queue[(i + 1).coerceIn(0, queue.lastIndex)]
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

    override fun toggleLike(id: String) {
        liked = if (id in liked) liked - id else liked + id
    }

    override fun upNext(): List<Track> {
        val i = queue.indexOfFirst { it.id == current?.id }
        if (i < 0 || i + 1 >= queue.size) return emptyList()
        return queue.subList(i + 1, queue.size)
    }
}

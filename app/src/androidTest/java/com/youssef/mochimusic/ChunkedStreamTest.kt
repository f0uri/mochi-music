package com.youssef.mochimusic

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.youssef.mochimusic.audio.ExoMusicPlayer
import com.youssef.mochimusic.audio.TrackResolver
import dev.f0uri.ytmusic.model.ResolvedAudio
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Is one request allowed to carry the whole song?
 *
 * It was. Every open asked for the entire track from one URL, so a single socket carried the
 * song and anything that happened to that socket ended it: that is what he hears as the song
 * cutting after a while. InnerTune, OuterTune and ViMusic all cut each request to a chunk.
 *
 * This plays a 45 second local WAV through the real player and the real data source chain, and
 * records what the server was actually asked for. If the requests are still one unbounded range,
 * the chunking is not in the path the player uses, whatever the source says.
 */
@RunWith(AndroidJUnit4::class)
class ChunkedStreamTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    @Test
    fun thePlayerAsksForChunksNotTheWholeTrack() {
        val context = instrumentation.targetContext
        val file = toneFile()
        val server = RecordingServer(file.readBytes())
        val url = "http://127.0.0.1:" + server.port + "/tone.wav"

        val resolver = object : TrackResolver {
            override suspend fun resolve(track: Track): ResolvedAudio {
                val now = System.currentTimeMillis()
                return ResolvedAudio(
                    videoId = "chunk-" + track.id,
                    title = track.title,
                    uploader = track.artist,
                    durationSec = 45,
                    url = url,
                    itag = 140,
                    mimeType = "audio/wav",
                    bitrateKbps = 352,
                    codec = "pcm",
                    source = "chunk:local",
                    resolvedAtMs = now,
                    expiresAtMs = now + 3_600_000L,
                    hasThrottleParam = false,
                )
            }
        }

        val track = Track("c1", "Long", "Gate", "Gate", 45_000L, 1)
        lateinit var player: ExoMusicPlayer
        instrumentation.runOnMainSync {
            player = ExoMusicPlayer(context, resolver, File(context.cacheDir, "chunk-cache"))
        }
        instrumentation.runOnMainSync { player.play(track, listOf(track), "Chunk test") }

        val deadline = System.currentTimeMillis() + 30_000
        while (System.currentTimeMillis() < deadline && player.positionMs < 4_000L) Thread.sleep(200)
        val ranges = server.ranges()
        val played = player.positionMs
        // The player belongs to the main thread: touching it from the instrumentation thread
        // throws "Player is accessed on the wrong thread".
        instrumentation.runOnMainSync { player.exo.release() }
        server.close()

        println("chunk test: position=$played requests=${ranges.size} ranges=$ranges")
        assertTrue("playback never started, so nothing was requested", ranges.isNotEmpty())
        val whole = ranges.filter { it.second - it.first + 1 > 512L * 1024L }
        assertTrue(
            "the player asked for more than a chunk in one request: $whole (all requests: $ranges)",
            whole.isEmpty(),
        )
        // The claim that matters is the bound: no request may carry more than a chunk. How many
        // requests follow depends on how far ExoPlayer read ahead in the time this test allows,
        // which is timing, not the app.
        assertTrue(
            "the first request did not ask for a bounded chunk: $ranges",
            ranges.first().second - ranges.first().first + 1 <= 512L * 1024L,
        )
    }

    /**
     * The regression test for the cut he reported.
     *
     * A 512 KiB chunk at this bitrate is about eleven seconds of audio. The old source told the
     * player the file ended at every chunk edge, so playback died just past eleven seconds with
     * EOFException and never reached the end. Nothing here misbehaves: the server answers exactly
     * what was asked for. Only a source that keeps the stream open past its own chunk survives.
     */
    @Test
    fun playbackRunsPastTheFirstChunkToTheEndOfTheTrack() {
        val played = playThrough(RecordingServer(toneFile().readBytes()))
        assertTrue(
            "playback stopped at ${played}ms, which is inside the first chunk: the source ended the " +
                "stream at a chunk edge instead of asking for the next one",
            played > 15_000L,
        )
    }

    /**
     * A short body at the chunk boundary: the server returns less than it was asked for, which a
     * real CDN does. Playback must ask for the rest and carry on, not treat the short read as the
     * end of the track.
     */
    @Test
    fun aShortBodyAtAChunkBoundaryDoesNotEndPlayback() {
        val bytes = toneFile().readBytes()
        val played = playThrough(RecordingServer(bytes, shortFirstBody = 128 * 1024))
        assertTrue(
            "playback stopped at ${played}ms after the server returned a short body: a short read " +
                "was taken as the end of the track instead of a reason to ask for the rest",
            played > 15_000L,
        )
    }

    /**
     * A range answered with 416: the server refuses the range the player asked for. The read has
     * to resume at the position rather than end the song.
     */
    @Test
    fun aRangeAnsweredWith416DoesNotEndPlayback() {
        val bytes = toneFile().readBytes()
        val played = playThrough(RecordingServer(bytes, four16FirstRange = true))
        assertTrue(
            "playback stopped at ${played}ms after a 416: a refused range ended the track instead " +
                "of being retried at the position",
            played > 5_000L,
        )
    }

    /** Plays the tone through the real player and the real chain, and reports how far it got. */
    private fun playThrough(server: RecordingServer): Long {
        val context = instrumentation.targetContext
        val url = "http://127.0.0.1:" + server.port + "/tone.wav"
        val resolver = object : TrackResolver {
            override suspend fun resolve(track: Track): ResolvedAudio {
                val now = System.currentTimeMillis()
                return ResolvedAudio(
                    videoId = "chunk-" + track.id,
                    title = track.title,
                    uploader = track.artist,
                    durationSec = 45,
                    url = url,
                    itag = 140,
                    mimeType = "audio/wav",
                    bitrateKbps = 352,
                    codec = "pcm",
                    source = "chunk:local",
                    resolvedAtMs = now,
                    expiresAtMs = now + 3_600_000L,
                    hasThrottleParam = false,
                )
            }
        }
        val track = Track("c2", "Long", "Gate", "Gate", 45_000L, 1)
        lateinit var player: ExoMusicPlayer
        instrumentation.runOnMainSync {
            player = ExoMusicPlayer(context, resolver, File(context.cacheDir, "chunk-cache-" + server.port))
        }
        instrumentation.runOnMainSync { player.play(track, listOf(track), "Chunk test") }
        val deadline = System.currentTimeMillis() + 40_000
        var best = 0L
        val at = LongArray(1)
        val failed = BooleanArray(1)
        while (System.currentTimeMillis() < deadline && best < 20_000L) {
            Thread.sleep(200)
            // runOnMainSync returns Unit, so the values come back through these.
            instrumentation.runOnMainSync {
                at[0] = player.positionMs
                failed[0] = player.problem != null
            }
            if (at[0] > best) best = at[0]
            if (failed[0] && best < 15_000L) break
        }
        println("chunk playback: position=${best}ms ranges=${server.ranges()}")
        instrumentation.runOnMainSync { player.exo.release() }
        server.close()
        return best
    }

    /** A 45 second mono 16-bit WAV: big enough that chunking has to show up in the requests. */
    private fun toneFile(): File {
        val context = instrumentation.targetContext
        val file = File(context.cacheDir, "chunk-tone.wav")
        if (file.exists() && file.length() > 1_000_000L) return file
        val rate = 22_050
        val samples = rate * 45
        val data = ByteArray(samples * 2)
        for (i in 0 until samples) {
            val v = (Math.sin(2.0 * Math.PI * 220.0 * i / rate) * 5000).toInt()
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

/**
 * Serves one file over HTTP and records every byte range it was asked for.
 *
 * [shortFirstBody] cuts the first response short of what was asked for, and [four16FirstRange]
 * answers the first ranged request with 416. Both are things a real CDN does, and both used to end
 * the song, because the source above them treated either as the end of the file.
 */
private class RecordingServer(
    private val bytes: ByteArray,
    private val shortFirstBody: Int = 0,
    private val four16FirstRange: Boolean = false,
) : Closeable {

    private var first = true

    private val socket = ServerSocket(0, 20, InetAddress.getByName("127.0.0.1"))
    private val seen = Collections.synchronizedList(mutableListOf<Pair<Long, Long>>())
    val port: Int get() = socket.localPort

    private val worker = Thread {
        while (!socket.isClosed) {
            val client = try {
                socket.accept()
            } catch (_: IOException) {
                break
            }
            Thread { serve(client) }.apply { isDaemon = true }.start()
        }
    }.apply { isDaemon = true; start() }

    fun ranges(): List<Pair<Long, Long>> = synchronized(seen) { seen.toList() }

    private fun serve(client: Socket) {
        client.use { sock ->
            val reader = sock.getInputStream().bufferedReader()
            reader.readLine() ?: return
            var start = 0L
            var end = bytes.size.toLong() - 1
            var ranged = false
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                if (line.startsWith("Range:", ignoreCase = true)) {
                    val spec = line.substringAfter("bytes=").trim()
                    spec.substringBefore('-').trim().toLongOrNull()?.let {
                        start = it
                        ranged = true
                    }
                    spec.substringAfter('-', "").trim().toLongOrNull()?.let {
                        end = minOf(it, bytes.size.toLong() - 1)
                    }
                }
            }
            if (ranged) synchronized(seen) { seen.add(start to end) }
            val isFirst = synchronized(this) { val was = first; first = false; was }
            if (ranged && isFirst && four16FirstRange) {
                val out = sock.getOutputStream()
                out.write(
                    ("HTTP/1.1 416 Range Not Satisfiable\r\n" +
                        "Content-Range: bytes */" + bytes.size + "\r\n" +
                        "Content-Length: 0\r\nConnection: close\r\n\r\n").toByteArray(),
                )
                out.flush()
                return
            }
            var length = (end - start + 1).toInt().coerceAtLeast(0)
            if (isFirst && shortFirstBody > 0) length = minOf(length, shortFirstBody)
            val header = buildString {
                append(if (ranged) "HTTP/1.1 206 Partial Content\r\n" else "HTTP/1.1 200 OK\r\n")
                append("Content-Type: audio/wav\r\n")
                append("Accept-Ranges: bytes\r\n")
                append("Content-Length: ").append(length).append("\r\n")
                if (ranged) {
                    // The short body says so in its own header: a Content-Range that promises
                    // more than the body carries is a different bug from the one under test.
                    append("Content-Range: bytes ").append(start).append('-')
                        .append(start + length - 1).append('/').append(bytes.size).append("\r\n")
                }
                append("Connection: close\r\n\r\n")
            }
            val out = sock.getOutputStream()
            out.write(header.toByteArray())
            if (length > 0) out.write(bytes, start.toInt(), length)
            out.flush()
        }
    }

    override fun close() {
        runCatching { socket.close() }
    }
}

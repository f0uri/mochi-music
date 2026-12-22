package com.youssef.mochimusic

import androidx.media3.common.Player
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.youssef.mochimusic.audio.ExoMusicPlayer
import com.youssef.mochimusic.audio.PlaybackTrace
import com.youssef.mochimusic.audio.TrackResolver
import dev.f0uri.ytmusic.model.ResolvedAudio
import java.io.Closeable
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Where the seconds between a tap and sound go, measured on a device.
 *
 * YouTube will not resolve from a cloud IP, so the resolve itself cannot be timed here. What
 * this can do is time everything the app owns, with a resolver that takes a known 700 ms: the
 * tap to resolve start (should be ~0 if the app is not doing anything before it asks), the
 * player prepare, READY, and the first rendered frame. Whatever is left over in his five
 * seconds is the resolve leg plus the network, which is what prefetching has to remove.
 */
@RunWith(AndroidJUnit4::class)
class PlaybackTimingTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    @Test
    fun tapToFirstFrameWithAKnownResolverDelay() {
        val context = instrumentation.targetContext
        val tone = instrumentation.context.assets.open("gate-tone.m4a").use { it.readBytes() }
        val server = TimingToneServer(tone)
        val url = "http://127.0.0.1:" + server.port + "/tone.m4a"

        val slowResolver = object : TrackResolver {
            override suspend fun resolve(track: Track): ResolvedAudio {
                kotlinx.coroutines.delay(700)
                val now = System.currentTimeMillis()
                return ResolvedAudio(
                    videoId = "timing",
                    title = track.title,
                    uploader = track.artist,
                    durationSec = 6,
                    url = url,
                    itag = 140,
                    mimeType = "audio/mp4",
                    bitrateKbps = 64,
                    codec = "aac",
                    source = "timing:local",
                    resolvedAtMs = now,
                    expiresAtMs = now + 3_600_000L,
                    hasThrottleParam = false,
                )
            }
        }

        // ExoPlayer has to be built on a thread with a looper.
        lateinit var player: ExoMusicPlayer
        instrumentation.runOnMainSync { player = ExoMusicPlayer(context, slowResolver, java.io.File(context.cacheDir, "timing-cache")) }
        val track = Track("timing-1", "Timing", "Gate", "Gate", 6_000L, 1)

        instrumentation.runOnMainSync { player.play(track, listOf(track), "Timing") }

        val deadline = System.currentTimeMillis() + 40_000
        while (System.currentTimeMillis() < deadline && player.positionMs < 1_000L) {
            Thread.sleep(100)
        }
        val summary = PlaybackTrace.summary
        println("playback timing (first play): " + summary)
        assertTrue("playback never started: " + summary, player.positionMs >= 1_000L)

        // Second play of the same track: the resolved URL is still valid, so this is the
        // segment a repeat tap costs.
        instrumentation.runOnMainSync { player.play(track, listOf(track), "Timing") }
        val again = System.currentTimeMillis() + 20_000
        while (System.currentTimeMillis() < again && player.positionMs < 500L) {
            Thread.sleep(50)
        }
        println("playback timing (repeat play): " + PlaybackTrace.summary)

        server.close()
    }
}

/** Minimal single-file HTTP server with Range support, counting nothing. */
private class TimingToneServer(private val bytes: ByteArray) : Closeable {

    private val socket = ServerSocket(0, 20, InetAddress.getByName("127.0.0.1"))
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
                    val from = spec.substringBefore('-').trim().toLongOrNull()
                    val to = spec.substringAfter('-', "").trim().toLongOrNull()
                    if (from != null) {
                        start = from
                        ranged = true
                    }
                    if (to != null) end = minOf(to, bytes.size.toLong() - 1)
                }
            }
            val length = (end - start + 1).toInt().coerceAtLeast(0)
            val header = buildString {
                append(if (ranged) "HTTP/1.1 206 Partial Content\r\n" else "HTTP/1.1 200 OK\r\n")
                append("Content-Type: audio/mp4\r\n")
                append("Accept-Ranges: bytes\r\n")
                append("Content-Length: ").append(length).append("\r\n")
                if (ranged) {
                    append("Content-Range: bytes ").append(start).append('-').append(end)
                        .append('/').append(bytes.size).append("\r\n")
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
        try {
            socket.close()
        } catch (_: IOException) {
        }
        worker.interrupt()
    }
}

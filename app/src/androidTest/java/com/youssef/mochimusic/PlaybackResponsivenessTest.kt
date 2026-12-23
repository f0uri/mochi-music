package com.youssef.mochimusic

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.youssef.mochimusic.audio.ExoMusicPlayer
import com.youssef.mochimusic.audio.TrackResolver
import dev.f0uri.ytmusic.model.ResolvedAudio
import dev.f0uri.ytmusic.playback.ResolveException
import java.io.Closeable
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlinx.coroutines.delay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The three things a tap has to do immediately, and the one thing it must never say wrongly.
 *
 * YouTube cannot be resolved from a cloud IP, so the real fetch is not in here: what is tested is
 * everything the app owns around it, with resolvers whose timing is chosen by the test. That is
 * enough to prove the button is not dead, that a second tap wins over a slow first one, and that
 * a refusal from YouTube is not reported as a broken connection. It does not prove the real
 * resolve is fast, which only his phone can show.
 */
@RunWith(AndroidJUnit4::class)
class PlaybackResponsivenessTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    private fun audio(track: Track, url: String): ResolvedAudio {
        val now = System.currentTimeMillis()
        return ResolvedAudio(
            videoId = "resp-" + track.id,
            title = track.title,
            uploader = track.artist,
            durationSec = 6,
            url = url,
            itag = 140,
            mimeType = "audio/mp4",
            bitrateKbps = 64,
            codec = "aac",
            source = "responsiveness:local",
            resolvedAtMs = now,
            expiresAtMs = now + 3_600_000L,
            hasThrottleParam = false,
        )
    }

    private fun playerWith(resolver: TrackResolver, cache: String): ExoMusicPlayer {
        lateinit var player: ExoMusicPlayer
        instrumentation.runOnMainSync {
            player = ExoMusicPlayer(context, resolver, java.io.File(context.cacheDir, cache))
        }
        return player
    }

    private fun waitUntil(label: String, limitMs: Long, block: () -> Boolean) {
        val deadline = System.currentTimeMillis() + limitMs
        while (System.currentTimeMillis() < deadline) {
            if (block()) return
            Thread.sleep(50)
        }
        throw AssertionError("timed out waiting for $label")
    }

    @Test
    fun aTapShowsItsStateBeforeTheAudioArrives() {
        val tone = instrumentation.context.assets.open("gate-tone.m4a").use { it.readBytes() }
        val server = ResponsivenessToneServer(tone)
        val slow = object : TrackResolver {
            override suspend fun resolve(track: Track): ResolvedAudio {
                delay(5_000)
                return audio(track, "http://127.0.0.1:" + server.port + "/tone.m4a")
            }
        }
        val player = playerWith(slow, "resp-cache-1")
        val track = Track("slow-1", "Slow", "Gate", "Gate", 6_000L, 1)

        val started = System.currentTimeMillis()
        instrumentation.runOnMainSync { player.play(track, listOf(track), "Responsiveness") }
        val returned = System.currentTimeMillis() - started

        // Read on the same thread straight after the call: this is what the next frame draws.
        assertEquals("the player did not take the track on the tap", "slow-1", player.current?.id)
        assertTrue("the button has nothing to show as working", player.resolving)
        assertTrue("play() blocked the caller for ${returned}ms", returned < 200)

        waitUntil("audio to arrive", 20_000) { player.positionMs >= 500L }
        assertTrue("the button never stopped working", !player.resolving)
        server.close()
    }

    @Test
    fun aSecondTapWinsOverASlowFirstOne() {
        val tone = instrumentation.context.assets.open("gate-tone.m4a").use { it.readBytes() }
        val server = ResponsivenessToneServer(tone)
        val resolver = object : TrackResolver {
            override suspend fun resolve(track: Track): ResolvedAudio {
                return if (track.id == "slow-a") {
                    // Slow, and it fails. If the app applied this after the second tap, the
                    // screen would show a problem over a track that is playing fine.
                    delay(1_500)
                    throw ResolveException.Http(400, "refused")
                } else {
                    delay(100)
                    audio(track, "http://127.0.0.1:" + server.port + "/tone.m4a")
                }
            }
        }
        val player = playerWith(resolver, "resp-cache-2")
        val slow = Track("slow-a", "Slow A", "Gate", "Gate", 6_000L, 1)
        val quick = Track("quick-b", "Quick B", "Gate", "Gate", 6_000L, 2)

        instrumentation.runOnMainSync { player.play(slow, listOf(slow, quick), "Responsiveness") }
        instrumentation.runOnMainSync { player.next() }

        assertEquals("next did not move to the next track", "quick-b", player.current?.id)
        waitUntil("the second track to play", 20_000) { player.positionMs >= 500L }
        // Past the slow one's failure, which must never reach the screen.
        Thread.sleep(2_000)
        assertEquals("the stale resolve took the player", "quick-b", player.current?.id)
        assertNull("a cancelled resolve reported a problem: " + player.problem, player.problem)
        server.close()
    }

}

/** Minimal single-file HTTP server with Range support, so a local tone can be played. */
private class ResponsivenessToneServer(private val bytes: ByteArray) : Closeable {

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

package com.youssef.mochimusic

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.youssef.mochimusic.audio.ExoMusicPlayer
import com.youssef.mochimusic.audio.TrackResolver
import dev.f0uri.ytmusic.model.ResolvedAudio
import java.io.Closeable
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Does the queue actually advance when next and previous are pressed?
 *
 * The buttons call ExoMusicPlayer.next() and previous() directly, so this exercises the same
 * code the two transport surfaces reach, with a resolver that serves a local tone instead of
 * YouTube (which will not resolve from a cloud IP). It proves the player has somewhere to go
 * and that a press moves playback; it cannot prove a tap lands on the button, which is a
 * layout question, and it cannot prove anything about his phone.
 */
@RunWith(AndroidJUnit4::class)
class QueueNavigationTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    @Test
    fun nextAndPreviousMoveThroughTheQueue() {
        val context = instrumentation.targetContext
        val tone = instrumentation.context.assets.open("gate-tone.m4a").use { it.readBytes() }
        val server = QueueToneServer(tone)
        val url = "http://127.0.0.1:" + server.port + "/tone.m4a"

        val resolver = object : TrackResolver {
            override suspend fun resolve(track: Track): ResolvedAudio {
                val now = System.currentTimeMillis()
                return ResolvedAudio(
                    videoId = "queue-" + track.id,
                    title = track.title,
                    uploader = track.artist,
                    durationSec = 6,
                    url = url,
                    itag = 140,
                    mimeType = "audio/mp4",
                    bitrateKbps = 64,
                    codec = "aac",
                    source = "queue:local",
                    resolvedAtMs = now,
                    expiresAtMs = now + 3_600_000L,
                    hasThrottleParam = false,
                )
            }
        }

        val one = Track("q1", "One", "Gate", "Gate", 6_000L, 1)
        val two = Track("q2", "Two", "Gate", "Gate", 6_000L, 2)
        val three = Track("q3", "Three", "Gate", "Gate", 6_000L, 3)
        val queue = listOf(one, two, three)

        lateinit var player: ExoMusicPlayer
        instrumentation.runOnMainSync { player = ExoMusicPlayer(context, resolver, java.io.File(context.cacheDir, "queue-cache")) }

        instrumentation.runOnMainSync { player.play(one, queue, "Queue test") }
        assertTrue("the first track never started", waitForAudio(player))
        assertEquals("q1", player.current?.id)

        instrumentation.runOnMainSync { player.next() }
        assertTrue("next did not start the second track", waitForTrack(player, "q2"))
        assertTrue("the second track never made sound", waitForAudio(player))
        println("queue test: next moved to " + player.current?.id + " at " + player.positionMs + " ms")

        instrumentation.runOnMainSync { player.next() }
        assertTrue("next did not start the third track", waitForTrack(player, "q3"))
        assertTrue("the third track never made sound", waitForAudio(player))
        println("queue test: next moved to " + player.current?.id + " at " + player.positionMs + " ms")

        // At the end of the queue next wraps to the first track rather than hanging.
        instrumentation.runOnMainSync { player.next() }
        assertTrue("next at the end of the queue did not wrap", waitForTrack(player, "q1"))

        // At the first track there is nothing before it, so previous restarts it. That is the
        // wired behaviour: the queue walks forward and wraps, and back only as far as the start.
        assertTrue("the wrapped track never made sound", waitForAudio(player))
        instrumentation.runOnMainSync { player.previous() }
        Thread.sleep(400)
        val restartedAtStart = player.current?.id == "q1" && player.positionMs < 2_500L
        println(
            "queue test: previous at the first track -> " + player.current?.id +
                " at " + player.positionMs + " ms",
        )
        assertTrue("previous at the first track did not restart it", restartedAtStart)

        // From the second track, previous steps back to the first.
        instrumentation.runOnMainSync { player.next() }
        assertTrue("next from the first track did not move", waitForTrack(player, "q2"))
        instrumentation.runOnMainSync { player.previous() }
        assertTrue("previous did not step back", waitForTrack(player, "q1"))

        // Past three seconds, previous restarts the track instead of stepping back.
        assertTrue("no audio before the restart check", waitForAudio(player))
        Thread.sleep(3_200)
        instrumentation.runOnMainSync { player.previous() }
        Thread.sleep(600)
        val restarted = player.current?.id == "q1" && player.positionMs < 2_500L
        println("queue test: previous after 3 s -> track " + player.current?.id + " at " + player.positionMs + " ms")
        assertTrue("previous past three seconds did not restart the track", restarted)

        // A single track with nothing behind it stays put and does not crash.
        instrumentation.runOnMainSync { player.play(one, listOf(one), "Solo") }
        assertTrue("the solo track never started", waitForAudio(player))
        instrumentation.runOnMainSync { player.next() }
        Thread.sleep(400)
        assertEquals("next on a solo queue should stay on the same track", "q1", player.current?.id)
        println("queue test: solo queue stayed on " + player.current?.id)

        server.close()
    }

    private fun waitForTrack(player: ExoMusicPlayer, id: String): Boolean {
        val deadline = System.currentTimeMillis() + 20_000
        while (System.currentTimeMillis() < deadline) {
            if (player.current?.id == id) return true
            Thread.sleep(100)
        }
        return false
    }

    private fun waitForAudio(player: ExoMusicPlayer): Boolean {
        val deadline = System.currentTimeMillis() + 25_000
        while (System.currentTimeMillis() < deadline) {
            if (player.positionMs > 300L) return true
            Thread.sleep(100)
        }
        return false
    }
}

/** Minimal single-file HTTP server with Range support. */
internal class QueueToneServer(private val bytes: ByteArray) : Closeable {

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

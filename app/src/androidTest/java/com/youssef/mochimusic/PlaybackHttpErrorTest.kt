package com.youssef.mochimusic

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.youssef.mochimusic.audio.ExoMusicPlayer
import com.youssef.mochimusic.audio.PlaybackProblem
import com.youssef.mochimusic.audio.TrackResolver
import dev.f0uri.ytmusic.model.ResolvedAudio
import java.io.Closeable
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A stream the server refuses is not a broken connection.
 *
 * This is the real path, not a mock of it: ExoPlayer is given a URL that answers 403 or 500 and
 * the app's own error mapping decides what the screen says. Before this, media3's
 * InvalidResponseCodeException arrives wrapped, the mapping only looked at the first cause, the
 * status was never seen, and the IOException underneath turned the message into "No connection"
 * on a phone that was perfectly online. YouTube needs no part in this test, so it runs anywhere.
 */
@RunWith(AndroidJUnit4::class)
class PlaybackHttpErrorTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    private fun audio(track: Track, url: String): ResolvedAudio {
        val now = System.currentTimeMillis()
        return ResolvedAudio(
            videoId = "http-" + track.id,
            title = track.title,
            uploader = track.artist,
            durationSec = 6,
            url = url,
            itag = 140,
            mimeType = "audio/mp4",
            bitrateKbps = 64,
            codec = "aac",
            source = "httperror:local",
            resolvedAtMs = now,
            expiresAtMs = now + 3_600_000L,
            hasThrottleParam = false,
        )
    }

    private fun waitForProblem(player: ExoMusicPlayer, limitMs: Long = 20_000): PlaybackProblem? {
        val deadline = System.currentTimeMillis() + limitMs
        while (System.currentTimeMillis() < deadline) {
            player.problem?.let { return it }
            Thread.sleep(50)
        }
        return null
    }

    private fun playerAgainst(
        url: String,
        cache: String,
        resolutions: java.util.concurrent.atomic.AtomicInteger? = null,
    ): ExoMusicPlayer {
        val resolver = object : TrackResolver {
            override suspend fun resolve(track: Track): ResolvedAudio {
                resolutions?.incrementAndGet()
                return audio(track, url)
            }
        }
        lateinit var player: ExoMusicPlayer
        instrumentation.runOnMainSync {
            player = ExoMusicPlayer(context, resolver, java.io.File(context.cacheDir, cache))
        }
        return player
    }

    @Test
    fun aRefusedStreamIsNotShownAsNoConnection() {
        val server = StatusServer(500)
        val player = playerAgainst("http://127.0.0.1:" + server.port + "/audio.m4a", "http-cache-500")
        val track = Track("http-500", "Refused", "Gate", "Gate", 6_000L, 1)
        instrumentation.runOnMainSync { player.play(track, listOf(track), "HttpError") }

        val problem = waitForProblem(player)
        assertEquals(
            "a 500 from the stream server was shown as a connection failure",
            PlaybackProblem.Refused,
            problem,
        )
        server.close()
    }

    @Test
    fun a403OnAFreshUrlIsARefusalAndStillAsksForAFreshOne() {
        val server = StatusServer(403)
        val resolutions = java.util.concurrent.atomic.AtomicInteger()
        val player = playerAgainst(
            "http://127.0.0.1:" + server.port + "/audio.m4a",
            "http-cache-403",
            resolutions,
        )
        val track = Track("http-403", "Refused", "Gate", "Gate", 6_000L, 1)
        instrumentation.runOnMainSync { player.play(track, listOf(track), "HttpError") }

        // A 403 is a refusal, not an expiry: his own record had a fourteen-second-old URL with
        // six hours left on it. The verdict and the retry are two different lines, and this test
        // holds both: the card must say refused, and the player must still resolve again so the
        // retry can name a different client.
        val problem = waitForProblem(player)
        assertEquals(
            "a 403 on the audio URL was shown as an expiry",
            PlaybackProblem.Refused,
            problem,
        )
        val deadline = System.currentTimeMillis() + 10_000L
        while (System.currentTimeMillis() < deadline && resolutions.get() < 2) Thread.sleep(50)
        assertEquals(
            "a 403 did not trigger a fresh resolution, so the retry never asked anyone else",
            2,
            resolutions.get(),
        )
        server.close()
    }

    @Test
    fun aRealTransportFailureStillSaysNoConnection() {
        // A port nothing listens on: this one really is the connection.
        val dead = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val port = dead.localPort
        dead.close()

        val player = playerAgainst("http://127.0.0.1:$port/audio.m4a", "http-cache-dead")
        val track = Track("http-dead", "Offline", "Gate", "Gate", 6_000L, 1)
        instrumentation.runOnMainSync { player.play(track, listOf(track), "HttpError") }

        val problem = waitForProblem(player)
        assertEquals(
            "a connection that never opened must still say no connection",
            PlaybackProblem.Network,
            problem,
        )
    }
}

/** Answers every request with one HTTP status and no body. */
private class StatusServer(private val status: Int) : Closeable {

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
            // Drain the request headers so the client is not left mid-write.
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
            }
            val reason = when (status) {
                403 -> "Forbidden"
                500 -> "Internal Server Error"
                else -> "Error"
            }
            val out = sock.getOutputStream()
            out.write("HTTP/1.1 $status $reason\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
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

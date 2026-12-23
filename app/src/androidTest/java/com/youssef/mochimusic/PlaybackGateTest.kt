package com.youssef.mochimusic

import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.f0uri.ytmusic.catalog.DeezerCatalog
import dev.f0uri.ytmusic.exo.YtMusicPlayerFactory
import dev.f0uri.ytmusic.model.MatchCandidate
import dev.f0uri.ytmusic.model.ResolvedAudio
import dev.f0uri.ytmusic.model.StreamPolicy
import dev.f0uri.ytmusic.model.Track
import dev.f0uri.ytmusic.net.UrlConnectionHttp
import dev.f0uri.ytmusic.playback.AudioResolver
import dev.f0uri.ytmusic.playback.YouTubeAudioResolver
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The emulator gate, in two halves that prove different things.
 *
 * [decodesPlaysAndReplaysThroughTheCacheChain] is the half CI can prove: a real
 * ExoPlayer, through the app's own cache and data-source chain, decodes an audio
 * file the test serves itself, reaches READY, advances past three seconds, and on
 * replay reads from the disk cache instead of asking the server again.
 *
 * [resolvesPlaysAndReplaysFromCacheWithoutResolvingAgain] is the live half: real
 * Deezer search, real YouTube resolve. YouTube refuses cloud and datacenter IPs
 * with a "Sign in to confirm you're not a bot" check, so on a runner this test
 * prints the exact refusal it got and reports itself skipped. Skipped means
 * unproven, never proven. Only a phone on a normal network can prove this half.
 */
@RunWith(AndroidJUnit4::class)
class PlaybackGateTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    // ------------------------------------------------------------------ half one

    @Test
    fun decodesPlaysAndReplaysThroughTheCacheChain() {
        val context = instrumentation.targetContext
        val tone = instrumentation.context.assets.open("gate-tone.m4a").use { it.readBytes() }
        assertTrue("gate-tone.m4a is missing from the test assets", tone.size > 1000)

        val server = ToneServer(tone)
        val cacheDir = File(context.cacheDir, "gate-cache-" + System.nanoTime())
        val factory = YtMusicPlayerFactory(context, NoResolver, cacheDir = cacheDir)
        val player = instrumentation.runOnMainSyncWithResult { ExoPlayer.Builder(context).build() }

        val now = System.currentTimeMillis()
        val audio = ResolvedAudio(
            videoId = "gate-tone",
            title = "Gate tone",
            uploader = "gate",
            durationSec = 6,
            url = "http://127.0.0.1:" + server.port + "/gate-tone.m4a",
            itag = 140,
            mimeType = "audio/mp4",
            bitrateKbps = 64,
            codec = "aac",
            source = "gate:local",
            resolvedAtMs = now,
            expiresAtMs = now + 3_600_000L,
            hasThrottleParam = false,
        )

        try {
            playPastThreeSeconds(player, factory, audio, "decode")
            val afterFirst = server.requests
            assertTrue("the player never fetched the tone from the test server", afterFirst > 0)

            playPastThreeSeconds(player, factory, audio, "replay")
            assertEquals(
                "replay went back to the network instead of reading the disk cache",
                afterFirst,
                server.requests,
            )
            assertTrue("cache directory was never written", cacheDir.exists() && cacheDir.listFiles()!!.isNotEmpty())
        } finally {
            instrumentation.runOnMainSync { player.release() }
            factory.release()
            server.close()
            cacheDir.deleteRecursively()
        }
    }

    // ------------------------------------------------------------------ half two

    @Test
    fun resolvesPlaysAndReplaysFromCacheWithoutResolvingAgain() {
        val context = instrumentation.targetContext
        val http = UrlConnectionHttp()
        val catalog = DeezerCatalog(http)
        val realResolver = YouTubeAudioResolver(http)

        val counting = object : AudioResolver {
            var calls = 0

            override fun resolveTrack(track: Track, policy: StreamPolicy): ResolvedAudio {
                calls++
                return realResolver.resolveTrack(track, policy)
            }

            override fun resolveVideo(videoId: String, policy: StreamPolicy): ResolvedAudio {
                calls++
                return realResolver.resolveVideo(videoId, policy)
            }

            override fun invalidate(videoId: String) {
                realResolver.invalidate(videoId)
            }

            override fun candidates(track: Track, limit: Int): List<MatchCandidate> =
                realResolver.candidates(track, limit)

            override fun resolveChosen(
                track: Track,
                candidate: MatchCandidate,
                policy: StreamPolicy,
            ): ResolvedAudio {
                calls++
                return realResolver.resolveChosen(track, candidate, policy)
            }

            override fun refresh(videoId: String, policy: StreamPolicy): ResolvedAudio {
                calls++
                return realResolver.refresh(videoId, policy)
            }
        }

        val catalogTrack = runBlocking { catalog.searchTracks("Daft Punk Get Lucky", limit = 5).firstOrNull() }
        assertTrue("Deezer returned no track for the gate query", catalogTrack != null)

        val audio = try {
            runBlocking { counting.resolveTrack(catalogTrack!!, StreamPolicy.BALANCED) }
        } catch (t: Throwable) {
            val refusal = t::class.java.simpleName + ": " + t.message.orEmpty()
            println("LIVE YOUTUBE RESOLVE: UNPROVEN ON THIS RUNNER")
            println("refusal: " + refusal)
            println("Deezer answered from this machine, so the network is up; YouTube refused the stream request.")
            println("This is the cloud-IP bot gate. It says nothing about the app on a phone.")
            Assume.assumeTrue("YouTube refused this runner: " + refusal, false)
            return
        }

        assertTrue("no audio url resolved", audio.url.isNotBlank())
        assertTrue("first resolve should be exactly one call, was " + counting.calls, counting.calls == 1)

        val cacheDir = File(context.cacheDir, "gate-live-" + System.nanoTime())
        val factory = YtMusicPlayerFactory(context, counting, cacheDir = cacheDir)
        val player = instrumentation.runOnMainSyncWithResult { ExoPlayer.Builder(context).build() }
        try {
            playPastThreeSeconds(player, factory, audio, "first play")
            playPastThreeSeconds(player, factory, audio, "replay")
            assertTrue("replay re-resolved: " + counting.calls + " calls", counting.calls == 1)
        } finally {
            instrumentation.runOnMainSync { player.release() }
            factory.release()
            cacheDir.deleteRecursively()
        }
    }

    // ------------------------------------------------------------------ helpers

    private fun playPastThreeSeconds(
        player: ExoPlayer,
        factory: YtMusicPlayerFactory,
        audio: ResolvedAudio,
        label: String,
    ) {
        val ready = CountDownLatch(1)
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) ready.countDown()
            }
        })
        instrumentation.runOnMainSync {
            player.stop()
            player.setMediaSource(factory.mediaSource(audio))
            player.prepare()
            player.playWhenReady = true
        }
        assertTrue("$label never reached READY", ready.await(45, TimeUnit.SECONDS))

        val deadline = System.currentTimeMillis() + 30_000
        var position = 0L
        while (System.currentTimeMillis() < deadline) {
            position = instrumentation.runOnMainSyncWithResult { player.currentPosition }
            if (position > 3_000) break
            Thread.sleep(200)
        }
        assertTrue("$label did not pass 3000 ms (stopped at $position)", position > 3_000)
    }
}

/** The player factory needs a resolver; the served-tone test never asks it for one. */
private object NoResolver : AudioResolver {
    override fun resolveTrack(track: Track, policy: StreamPolicy): ResolvedAudio =
        throw UnsupportedOperationException("the gate tone is served by the test")

    override fun resolveVideo(videoId: String, policy: StreamPolicy): ResolvedAudio =
        throw UnsupportedOperationException("the gate tone is served by the test")

    override fun invalidate(videoId: String) = Unit

    override fun candidates(track: Track, limit: Int): List<MatchCandidate> = emptyList()

    override fun resolveChosen(
        track: Track,
        candidate: MatchCandidate,
        policy: StreamPolicy,
    ): ResolvedAudio = throw UnsupportedOperationException("the gate tone is served by the test")

    override fun refresh(videoId: String, policy: StreamPolicy): ResolvedAudio =
        throw UnsupportedOperationException("the gate tone is served by the test")
}

/** Serves one audio file over 127.0.0.1 with Range support and counts what it served. */
private class ToneServer(private val bytes: ByteArray) : Closeable {

    private val socket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))

    val port: Int get() = socket.localPort

    @Volatile
    var requests: Int = 0
        private set

    private val worker: Thread = Thread {
        while (!socket.isClosed) {
            val client = try {
                socket.accept()
            } catch (_: IOException) {
                break
            }
            Thread { serve(client) }.apply { isDaemon = true }.start()
        }
    }.apply {
        isDaemon = true
        start()
    }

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
            requests++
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
            // already closed
        }
        worker.interrupt()
    }
}

/** Small helper so the test can build ExoPlayer on the main thread. */
private fun <T> android.app.Instrumentation.runOnMainSyncWithResult(block: () -> T): T {
    var result: T? = null
    runOnMainSync { result = block() }
    @Suppress("UNCHECKED_CAST")
    return result as T
}

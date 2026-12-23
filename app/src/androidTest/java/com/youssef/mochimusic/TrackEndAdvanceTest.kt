package com.youssef.mochimusic

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.youssef.mochimusic.audio.ExoMusicPlayer
import com.youssef.mochimusic.audio.TrackResolver
import dev.f0uri.ytmusic.model.ResolvedAudio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Does a track that reaches its end move the queue on?
 *
 * It did not. The player hands ExoPlayer one media source at a time, so the player itself has
 * no next item, and the only end handler in the app stopped the service: every track ended in
 * silence and took the session with it. This plays a local tone (YouTube will not resolve from
 * a cloud IP), runs it to its end, and requires the second track to take over.
 *
 * What it cannot prove: that the notification survives the handover on a real phone. The
 * service reads the player's own end flag, which is the same flag this test drives through.
 */
@RunWith(AndroidJUnit4::class)
class TrackEndAdvanceTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    @Test
    fun theEndOfATrackStartsTheNextOne() {
        val context = instrumentation.targetContext
        val tone = instrumentation.context.assets.open("gate-tone.m4a").use { it.readBytes() }
        val server = QueueToneServer(tone)
        val url = "http://127.0.0.1:" + server.port + "/tone.m4a"

        val resolver = object : TrackResolver {
            override suspend fun resolve(track: Track): ResolvedAudio {
                val now = System.currentTimeMillis()
                return ResolvedAudio(
                    videoId = "end-" + track.id,
                    title = track.title,
                    uploader = track.artist,
                    durationSec = 6,
                    url = url,
                    itag = 140,
                    mimeType = "audio/mp4",
                    bitrateKbps = 64,
                    codec = "aac",
                    source = "end:local",
                    resolvedAtMs = now,
                    expiresAtMs = now + 3_600_000L,
                    hasThrottleParam = false,
                )
            }
        }

        val one = Track("e1", "One", "Gate", "Gate", 6_000L, 1)
        val two = Track("e2", "Two", "Gate", "Gate", 6_000L, 2)

        lateinit var player: ExoMusicPlayer
        instrumentation.runOnMainSync {
            player = ExoMusicPlayer(context, resolver, java.io.File(context.cacheDir, "end-cache"))
        }

        instrumentation.runOnMainSync { player.play(one, listOf(one, two), "End test") }
        assertTrue("the first track never started", waitForAudio(player))
        assertEquals("e1", player.current?.id)

        // Six seconds is a long time to sit through when the point is the handover, so the
        // track is moved to just before its end and allowed to run out on its own.
        instrumentation.runOnMainSync { player.seekTo(5_400L) }
        val moved = waitForTrack(player, "e2")
        println("end test: after the first track ended, current=" + player.current?.id)
        assertTrue("the first track ended and the queue did not move to the second", moved)
        assertTrue("the second track never made sound", waitForAudio(player))

        // The last track ending is the end of the queue: no wrap back to the first, and the
        // player reports no track after this one, which is what lets the service stop.
        instrumentation.runOnMainSync { player.seekTo(5_400L) }
        Thread.sleep(2_500)
        assertEquals("the queue wrapped at the end instead of stopping", "e2", player.current?.id)
        println("end test: last track ended, current=" + player.current?.id + " playing=" + player.isPlaying)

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

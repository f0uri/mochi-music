package com.youssef.mochimusic

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.youssef.mochimusic.audio.ExoMusicPlayer
import com.youssef.mochimusic.audio.PlaybackProblem
import com.youssef.mochimusic.audio.TrackResolver
import dev.f0uri.ytmusic.model.ResolvedAudio
import dev.f0uri.ytmusic.playback.ResolveException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * "Some songs say no connection when the network is fine."
 *
 * What was measured off a datacenter IP on 2026-12-23: the InnerTube player endpoint answers
 * HTTP 400 `{"error":{"code":400,"message":"Precondition check failed"}}` for the ANDROID client,
 * while the search endpoint on the same key answers 200. The transport works; YouTube refused.
 * The resolver called every non-2xx a Network failure, so the screen said "No connection".
 *
 * This proves the app now reports a refusal as a refusal. It does not prove what YouTube answers
 * from a phone on a normal network, which is his to check.
 */
@RunWith(AndroidJUnit4::class)
class PlaybackRefusalTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    private fun waitUntil(label: String, limitMs: Long, block: () -> Boolean) {
        val deadline = System.currentTimeMillis() + limitMs
        while (System.currentTimeMillis() < deadline) {
            if (block()) return
            Thread.sleep(50)
        }
        throw AssertionError("timed out waiting for $label")
    }

    @Test
    fun aRefusalFromYoutubeIsNotReportedAsNoConnection() {
        val refusing = object : TrackResolver {
            override suspend fun resolve(track: Track): ResolvedAudio {
                throw ResolveException.Http(400, "Precondition check failed")
            }
        }
        lateinit var player: ExoMusicPlayer
        instrumentation.runOnMainSync {
            player = ExoMusicPlayer(context, refusing, java.io.File(context.cacheDir, "refusal-cache"))
        }
        val track = Track("refused-1", "Refused", "Gate", "Gate", 6_000L, 1)
        instrumentation.runOnMainSync { player.play(track, listOf(track), "Refusal") }
        waitUntil("the refusal to be reported", 10_000) { player.problem != null }

        assertEquals(
            "a refusal from YouTube is being shown as a connection failure",
            PlaybackProblem.Refused,
            player.problem,
        )
        assertTrue(
            "the refusal line must not be the connection line",
            context.getString(R.string.playback_refused) != context.getString(R.string.playback_network),
        )
    }
}

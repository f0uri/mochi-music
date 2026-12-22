package com.youssef.mochimusic

import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.f0uri.ytmusic.catalog.DeezerCatalog
import dev.f0uri.ytmusic.exo.YtMusicPlayerFactory
import dev.f0uri.ytmusic.model.ResolvedAudio
import dev.f0uri.ytmusic.net.UrlConnectionHttp
import dev.f0uri.ytmusic.playback.AudioResolver
import dev.f0uri.ytmusic.playback.YouTubeAudioResolver
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The gate: real resolve, real decode, real cache replay. This is the only test
 * that proves the resolver works on a device, so nothing is published until it
 * passes.
 */
@RunWith(AndroidJUnit4::class)
class PlaybackGateTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    @Test
    fun resolvesPlaysAndReplaysFromCacheWithoutResolvingAgain() {
        val context = instrumentation.targetContext
        val http = UrlConnectionHttp()
        val catalog = DeezerCatalog(http)
        val realResolver = YouTubeAudioResolver(http)

        val counting = object : AudioResolver {
            var calls = 0

            override fun resolveTrack(
                track: dev.f0uri.ytmusic.model.Track,
                policy: dev.f0uri.ytmusic.model.StreamPolicy,
            ): ResolvedAudio {
                calls++
                return realResolver.resolveTrack(track, policy)
            }

            override fun resolveVideo(
                videoId: String,
                policy: dev.f0uri.ytmusic.model.StreamPolicy,
            ): ResolvedAudio {
                calls++
                return realResolver.resolveVideo(videoId, policy)
            }

            override fun candidates(
                track: dev.f0uri.ytmusic.model.Track,
                limit: Int,
            ): List<dev.f0uri.ytmusic.model.MatchCandidate> = realResolver.candidates(track, limit)

            override fun resolveChosen(
                track: dev.f0uri.ytmusic.model.Track,
                candidate: dev.f0uri.ytmusic.model.MatchCandidate,
                policy: dev.f0uri.ytmusic.model.StreamPolicy,
            ): ResolvedAudio {
                calls++
                return realResolver.resolveChosen(track, candidate, policy)
            }

            override fun refresh(
                videoId: String,
                policy: dev.f0uri.ytmusic.model.StreamPolicy,
            ): ResolvedAudio {
                calls++
                return realResolver.refresh(videoId, policy)
            }
        }

        val catalogTrack = runBlocking {
            catalog.searchTracks("Daft Punk Get Lucky", limit = 5).firstOrNull()
        }
        assertTrue("catalog returned no track", catalogTrack != null)

        val audio = runBlocking { counting.resolveTrack(catalogTrack!!, dev.f0uri.ytmusic.model.StreamPolicy.BALANCED) }
        assertTrue("no audio url resolved", audio.url.isNotBlank())
        assertTrue("first resolve should be exactly one call", counting.calls == 1)

        val factory = YtMusicPlayerFactory(context, counting)
        val player = instrumentation.runOnMainSyncWithResult { ExoPlayer.Builder(context).build() }

        fun play(audio: ResolvedAudio, label: String) {
            val ready = CountDownLatch(1)
            instrumentation.runOnMainSync {
                player.setMediaSource(factory.mediaSource(audio))
                player.prepare()
                player.playWhenReady = true
            }
            player.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_READY) ready.countDown()
                }
            })
            assertTrue("$label never reached READY", ready.await(30, TimeUnit.SECONDS))

            val deadline = System.currentTimeMillis() + 20_000
            while (System.currentTimeMillis() < deadline && player.currentPosition < 3_000) {
                Thread.sleep(250)
            }
            assertTrue("$label did not pass 3000 ms (was ${player.currentPosition})", player.currentPosition > 3_000)
        }

        play(audio, "first play")

        // Replay the same resolved audio: the bytes come from the disk cache and the
        // resolver must not be called again.
        play(audio, "replay")

        assertTrue("replay re-resolved: ${counting.calls} calls", counting.calls == 1)

        instrumentation.runOnMainSync { player.release() }
        factory.release()
    }
}

/** Small helper so the test can build ExoPlayer on the main thread. */
private fun <T> android.app.Instrumentation.runOnMainSyncWithResult(block: () -> T): T {
    var result: T? = null
    runOnMainSync { result = block() }
    @Suppress("UNCHECKED_CAST")
    return result as T
}

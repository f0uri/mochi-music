package com.youssef.mochimusic

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.f0uri.ytmusic.model.ResolvedAudio
import dev.f0uri.ytmusic.model.StreamPolicy
import dev.f0uri.ytmusic.net.Http
import dev.f0uri.ytmusic.net.HttpResult
import dev.f0uri.ytmusic.playback.PoTokenProvider
import dev.f0uri.ytmusic.playback.ResolutionCache
import dev.f0uri.ytmusic.playback.YouTubeAudioResolver
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The cache rule that lets the token path be reached at all.
 *
 * A stream URL that never carried a token is what the refused clients produce. If the cache keeps
 * serving it once a token can be minted, the new client is never asked, and the build looks exactly
 * like the last two: a 403 on a fresh-looking attempt. That is a silent failure, so it is asserted
 * rather than reasoned about.
 *
 * Two cases, as asked: with a minter, a tokenless cached URL is not served and a fresh resolution
 * is attempted; without a minter, the same URL is still served, because that is the correct answer
 * on a build that cannot mint.
 */
@RunWith(AndroidJUnit4::class)
class PlaybackTokenCacheTest {

    private val videoId = "dQw4w9WgXcQ"

    private fun cached(url: String) = ResolvedAudio(
        videoId = videoId,
        title = "cached",
        uploader = "cached",
        durationSec = 200,
        url = url,
        itag = 251,
        mimeType = "audio/webm",
        bitrateKbps = 160,
        codec = "opus",
        source = "newpipe:VISIONOS",
        resolvedAtMs = System.currentTimeMillis(),
        expiresAtMs = System.currentTimeMillis() + 6 * 60 * 60 * 1000L,
        hasThrottleParam = false,
    )

    /** Counts every request the resolver makes through it, and refuses all of them. */
    private class RefusingHttp : Http {
        @Volatile var calls = 0

        override fun get(url: String, headers: Map<String, String>): HttpResult = fail()
        override fun post(url: String, body: ByteArray, headers: Map<String, String>): HttpResult = fail()
        override fun probe(url: String, headers: Map<String, String>): HttpResult = fail()

        private fun fail(): HttpResult {
            calls += 1
            throw IOException("this test has no network on purpose")
        }
    }

    private class FakeMinter(override val everMinted: Boolean) : PoTokenProvider {
        val asked = ArrayList<String>()
        val invalidated = ArrayList<String>()
        override fun token(videoId: String): String? {
            asked += videoId
            return "TEST-TOKEN"
        }

        override fun visitorData(): String? = "TEST-VISITOR"
        override fun invalidate(videoId: String) {
            invalidated += videoId
        }
    }

    /** Answers with a chosen status and keeps the headers it was asked with. */
    private class AnsweringHttp(private val code: Int) : Http {
        val ranges = ArrayList<String>()
        override fun get(url: String, headers: Map<String, String>) = answer(headers)
        override fun post(url: String, body: ByteArray, headers: Map<String, String>) = answer(headers)
        override fun probe(url: String, headers: Map<String, String>) = answer(headers)
        private fun answer(headers: Map<String, String>): HttpResult {
            headers["Range"]?.let { ranges += it }
            return HttpResult(code, "", "", emptyMap(), "")
        }
    }

    // ------------------------------------------------------------ the rule itself

    @Test
    fun theCacheRefusesATokenlessUrlOnceATokenIsExpected() {
        val cache = ResolutionCache()
        val entry = cached("https://rr1.googlevideo.com/videoplayback?expire=1&itag=251")
        cache.put(entry)

        assertNotNull("a tokenless URL is still a hit while no token can be minted", cache.get(videoId))
        assertNull(
            "a tokenless URL must not be a hit once a token can be minted",
            cache.get(videoId, requireToken = true),
        )
    }

    @Test
    fun aUrlThatCarriesATokenIsStillAHit() {
        val cache = ResolutionCache()
        val entry = cached("https://rr1.googlevideo.com/videoplayback?expire=1&itag=251&pot=TOKEN")
        cache.put(entry)

        assertEquals(
            "a URL that carries pot= is the answer the token path produces and must be served",
            entry,
            cache.get(videoId, requireToken = true),
        )
    }

    // ------------------------------------------------------------ the resolver's use of it

    @Test
    fun withoutAMinterTheCachedUrlIsStillServed() {
        val http = RefusingHttp()
        val cache = ResolutionCache()
        val entry = cached("https://rr1.googlevideo.com/videoplayback?expire=1&itag=251")
        cache.put(entry)
        val resolver = YouTubeAudioResolver(http = http, cache = cache, poTokens = null)

        val served = resolver.resolveVideo(videoId, StreamPolicy.BALANCED)

        assertEquals("the cached URL was not served on a build with no minter", entry, served)
        assertEquals("no request may be made when the cache answers", 0, http.calls)
    }

    @Test
    fun withAMinterTheCachedTokenlessUrlIsNotServed() {
        val http = RefusingHttp()
        val cache = ResolutionCache()
        val entry = cached("https://rr1.googlevideo.com/videoplayback?expire=1&itag=251")
        cache.put(entry)
        val resolver = YouTubeAudioResolver(
            http = http,
            cache = cache,
            poTokens = FakeMinter(everMinted = true),
        )

        // Whatever happens next - a fresh resolution, or every client refusing - the one thing
        // that must not happen is the cached tokenless URL coming back as the answer.
        val served: ResolvedAudio? = try {
            resolver.resolveVideo(videoId, StreamPolicy.BALANCED)
        } catch (_: Throwable) {
            null
        }
        assertNotEquals("the cached tokenless URL was served with a minter present", entry, served)
    }

    // ------------------------------------------------------------ the probe's range

    @Test
    fun theProbeAsksForTheLastByteNotTheFirst() {
        // A rejected token still serves the first megabyte, so the first byte answers 206 for a
        // token that is being refused. The tail is what tells the truth.
        val http = AnsweringHttp(206)
        val resolver = YouTubeAudioResolver(http = http, cache = ResolutionCache(), poTokens = null)

        val probe = resolver.probeStream(
            "https://rr1.googlevideo.com/videoplayback?expire=1&clen=1000&itag=251",
        )

        assertEquals(206, probe.code)
        assertEquals(
            "the probe asked for the wrong bytes: a rejected token still serves the first megabyte",
            "bytes=999-",
            http.ranges.firstOrNull(),
        )
    }

    @Test
    fun theProbeFallsBackToASuffixRangeWhenTheLengthIsNotInTheUrl() {
        val http = AnsweringHttp(206)
        val resolver = YouTubeAudioResolver(http = http, cache = ResolutionCache(), poTokens = null)

        resolver.probeStream("https://rr1.googlevideo.com/videoplayback?expire=1&itag=251")

        assertEquals("bytes=-1", http.ranges.firstOrNull())
    }

    @Test
    fun aRefusedTailByteComesBackAsARefusal() {
        val http = AnsweringHttp(403)
        val resolver = YouTubeAudioResolver(http = http, cache = ResolutionCache(), poTokens = null)

        val probe = resolver.probeStream(
            "https://rr1.googlevideo.com/videoplayback?expire=1&clen=1000&itag=251",
        )

        assertEquals("a refused tail byte must reach the player as a refusal", 403, probe.code)
    }

    @Test
    fun withAMinterTheTokenAttemptIsTheOneThatAsks() {
        val http = RefusingHttp()
        val cache = ResolutionCache()
        cache.put(cached("https://rr1.googlevideo.com/videoplayback?expire=1&itag=251"))
        val minter = FakeMinter(everMinted = true)
        val resolver = YouTubeAudioResolver(http = http, cache = cache, poTokens = minter)

        // The three clients that cannot carry a token have already refused this video, so the only
        // attempt left is the token one. That keeps this test off the network and makes the
        // assertion about the token path alone.
        resolver.noteFailure(videoId, "newpipe:VISIONOS")
        resolver.noteFailure(videoId, "innertube:ANDROID_VR")
        resolver.noteFailure(videoId, "innertube:VISIONOS")

        try {
            resolver.resolveVideo(videoId, StreamPolicy.BALANCED)
        } catch (_: Throwable) {
            // Expected: this test refuses every request on purpose.
        }

        assertTrue("the token minter was never asked for this video", minter.asked.contains(videoId))
        assertTrue("the token attempt made no request at all", http.calls > 0)
    }
}

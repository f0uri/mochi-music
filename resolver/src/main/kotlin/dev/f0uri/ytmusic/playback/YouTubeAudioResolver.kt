package dev.f0uri.ytmusic.playback

import dev.f0uri.ytmusic.match.TrackMatcher
import dev.f0uri.ytmusic.model.MatchCandidate
import dev.f0uri.ytmusic.model.ResolvedAudio
import dev.f0uri.ytmusic.model.StreamPolicy
import dev.f0uri.ytmusic.model.Track
import dev.f0uri.ytmusic.net.Http
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.GeographicRestrictionException
import org.schabi.newpipe.extractor.exceptions.HttpResponseException
import org.schabi.newpipe.extractor.exceptions.PaidContentException
import org.schabi.newpipe.extractor.exceptions.ParsingException
import org.schabi.newpipe.extractor.exceptions.PrivateContentException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException
import org.schabi.newpipe.extractor.exceptions.YoutubeMusicPremiumContentException
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.IOException

/**
 * The playback layer.
 *
 * Track -> YouTube video is a matching problem, video -> audio URL is an extraction problem,
 * and they fail differently, so they are separate steps here.
 *
 * Order of attempts for a video:
 *  1. NewPipe Extractor (VISIONOS client, handles signature and `n` descrambling).
 *  2. InnerTube ANDROID_VR, then VISIONOS directly (plain URLs, no descrambling needed).
 *
 * Measured 2026-12-22: both paths returned real, byte-servable URLs (HTTP 206, audio/webm
 * and audio/mp4) from an ordinary connection. From a hot datacenter IP both failed together
 * with the bot check, which is why the error surface distinguishes [ResolveException.BotGate]
 * from a genuinely unavailable video.
 */
class YouTubeAudioResolver(
    private val http: Http,
    private val cache: ResolutionCache = ResolutionCache(),
    private val innertube: InnertubeClient = InnertubeClient(http),
    languageCode: String = "en",
    /**
     * The proof-of-origin minter, when the app has one. It needs a Context, so it is handed in
     * rather than built here; with none, the web attempt does not exist and the order is what it
     * was. Every other attempt is untouched by this.
     */
    private val poTokens: PoTokenProvider? = null,
    /**
     * Where a failure that would otherwise vanish goes.
     *
     * The store recorded failures and nothing else, so "the retry worked" and "the retry never
     * ran" looked identical from his phone: both produced one line. A mint that failed and fell
     * back was worse - it produced no line at all. These notes are the recovery side of the
     * record, written through the app's own diagnostics so they land beside the failures.
     */
    private val note: ((String) -> Unit)? = null,
) : AudioResolver {

    init {
        synchronized(YouTubeAudioResolver::class.java) {
            if (!initialized) {
                NewPipe.init(NewPipeDownloader(http), Localization(languageCode))
                initialized = true
            }
        }
    }

    // ---------------------------------------------------------------- public API

    override fun resolveTrack(track: Track, policy: StreamPolicy): ResolvedAudio {
        val key = trackKey(track)
        cache.mappedVideo(key)?.let { videoId ->
            cache.get(videoId, requireToken = tokenExpected())?.let { return it.copy(matchScore = 1.0) }
            try {
                return resolveVideo(videoId, policy).copy(matchScore = 1.0)
            } catch (_: ResolveException) {
                // The remembered video stopped working; fall through to a fresh match.
            }
        }

        val ranked = candidates(track, 8)
        val best = ranked.firstOrNull() ?: throw ResolveException.LowConfidence(emptyList())
        if (best.score < TrackMatcher.AUTO_PLAY_THRESHOLD) {
            throw ResolveException.LowConfidence(ranked)
        }
        val audio = resolveVideo(best.videoId, policy)
        cache.mapTrack(key, best.videoId)
        return audio.copy(matchScore = best.score, alternates = ranked.drop(1))
    }

    override fun resolveChosen(
        track: Track,
        candidate: MatchCandidate,
        policy: StreamPolicy
    ): ResolvedAudio {
        val audio = resolveVideo(candidate.videoId, policy)
        cache.mapTrack(trackKey(track), candidate.videoId)
        return audio.copy(matchScore = candidate.score)
    }

    override fun resolveVideo(videoId: String, policy: StreamPolicy): ResolvedAudio {
        val failed = failuresFor(videoId)
        // A client has refused this video, so the cached URL - which came from a client we no
        // longer trust - does not get to answer first. Serving it was the other half of why the
        // rotation looked dead: the failure was recorded and the cache spoke over it.
        if (failed.isEmpty()) cache.get(videoId, requireToken = tokenExpected())?.let { return it }

        var order = attempts().filter { it.label !in failed }
        if (order.isEmpty()) {
            // Every source has refused this video at least once. Asking the whole order again is
            // better than refusing the track for the rest of the session on the strength of one
            // bad minute: a refusal that was really about the network or about YouTube having a
            // bad afternoon has to be able to heal.
            failed.clear()
            order = attempts()
        }

        var firstFailure: ResolveException? = null
        // What every client answered, in order. The first failure alone was not enough: it named
        // one client, and a rotation that asked three of them looked like a single refusal.
        val tried = ArrayList<ClientAttempt>()

        for (attempt in order) {
            try {
                val source = attempt.fetch(videoId)
                val chosen = StreamSelector.select(source.candidates, policy)
                    ?: throw ResolveException.NoAudioStreams(
                        "${attempt.label} returned ${source.candidates.size} audio streams"
                    )
                if (tried.isNotEmpty()) {
                    note?.invoke(
                        "resolved | " + attempt.label + " after=" + tried.size +
                            " refusals from=" + tried.joinToString(",") { it.label },
                    )
                }
                return store(
                    videoId, chosen, source.title, source.uploader, source.durationSec, 1.0, emptyList()
                )
            } catch (t: Throwable) {
                val mapped = mapError(t)
                tried += ClientAttempt(attempt.label, statusOf(mapped), mapped.message.orEmpty())
                // A refusal belongs to the client that got it, not to the video. Remembering it
                // is what makes the next attempt ask a different client instead of replaying the
                // same order and minting the same refusal again - which is exactly what the log
                // showed: a 403 on the first request of a freshly resolved URL, twice.
                if (mapped is ResolveException.BotGate ||
                    (mapped is ResolveException.Http && mapped.code in 400..499)
                ) {
                    failed.add(attempt.label)
                    // A 403 on a URL this token produced is the token being refused, not the
                    // client being unlucky. Keeping it would have the retry ask with the same
                    // rejected token and get the same answer, which is what NeriPlayer calls out
                    // as the thing to invalidate.
                    if (attempt.label == "innertube:${InnertubeClient.WEB.name}" &&
                        mapped is ResolveException.Http && mapped.code == 403
                    ) {
                        poTokens?.invalidate(videoId)
                    }
                }
                if (firstFailure is ResolveException.BotGate && mapped is ResolveException.BotGate) {
                    firstFailure = mapped // keep the newest bot-gate detail
                } else if (firstFailure == null) {
                    firstFailure = mapped
                }
            }
        }

        // The failure carries every answer that led to it, so the app can write one line per
        // client instead of a card with nothing behind it.
        throw (firstFailure ?: ResolveException.Network("No source produced a stream for $videoId"))
            .withAttempts(tried)
    }

    override fun refresh(videoId: String, policy: StreamPolicy): ResolvedAudio {
        cache.invalidate(videoId)
        return resolveVideo(videoId, policy)
    }

    override fun invalidate(videoId: String) {
        cache.invalidate(videoId)
    }

    override fun noteFailure(videoId: String, source: String) {
        if (source.isBlank()) return
        failuresFor(videoId).add(source)
        cache.invalidate(videoId)
    }

    override fun candidates(track: Track, limit: Int): List<MatchCandidate> {
        val query = buildQuery(track)
        val raw = try {
            searchNewPipe(query, limit * 3)
        } catch (t: Throwable) {
            try {
                innertube.search(query, limit * 3)
            } catch (_: Throwable) {
                throw mapError(t)
            }
        }
        val ranked = TrackMatcher.rank(track, raw)
        return (if (ranked.isNotEmpty()) ranked else raw).take(limit)
    }

    // ---------------------------------------------------------------- sources

    private data class Source(
        val candidates: List<AudioCandidate>,
        val title: String,
        val uploader: String,
        val durationSec: Long
    )

    /**
     * One way of asking for a stream. [label] is the same string that ends up on the
     * [ResolvedAudio.source] of whatever it produces, so a refusal the player reports comes back
     * here as the source to skip.
     */
    private class Attempt(val label: String, val fetch: (String) -> Source)

    private fun attempts(): List<Attempt> {
        val order = ArrayList<Attempt>(4)
        // The token attempt goes first when a token can be minted. FreeTube's fix for the same
        // 403 is exactly this rule - do not use a player response that was fetched without a
        // token - and NeriPlayer's is its mirror: the URL a tokenless fetch produces is the one
        // googlevideo refuses. Leading with a tokenless VISIONOS fetch and minting only as a
        // fourth resort is how this build produced `source=newpipe:VISIONOS pot=false` on a URL
        // eight seconds old.
        if (poTokens != null) {
            order += Attempt("innertube:${InnertubeClient.WEB.name}") { id -> viaToken(id) }
        }
        // NewPipe Extractor owns signature and `n` descrambling, so it comes next.
        order += Attempt("newpipe:VISIONOS") { id -> viaNewPipe(id) }
        // Then raw InnerTube, which needs neither, in the order that was measured to work.
        order += Attempt("innertube:${InnertubeClient.ANDROID_VR.name}") { id ->
            val result = innertube.player(id, InnertubeClient.ANDROID_VR)
            Source(result.audio, "", "", 0L)
        }
        order += Attempt("innertube:${InnertubeClient.VISIONOS.name}") { id ->
            val result = innertube.player(id, InnertubeClient.VISIONOS)
            Source(result.audio, "", "", 0L)
        }
        return order
    }

    /**
     * The web client with a proof-of-origin token bound to this video. It is the only attempt that
     * can produce a URL YouTube will serve past its first megabyte, which is why it goes first.
     */
    private fun viaToken(id: String): Source {
        val tokens = poTokens ?: throw ResolveException.Network("no token minter")
        val token = tokens.token(id)
        if (token == null) {
            // Recorded here, where it happens. Caught by resolveVideo and added to `tried`, then
            // thrown away when a later client succeeds - which is why a failed mint left no trace.
            note?.invoke("mint | failed reason=no token for " + id)
            throw ResolveException.BotGate("no proof-of-origin token could be minted")
        }
        val result = innertube.player(id, InnertubeClient.WEB, token, tokens.visitorData())
        return Source(
            result.audio.map { candidate ->
                if (candidate.url.contains(POT_PARAM)) candidate
                else candidate.copy(url = candidate.url + POT_PARAM + token)
            },
            "", "", 0L
        )
    }

    /** True once a token can be minted: from then on a tokenless URL is not a cache hit. */
    private fun tokenExpected(): Boolean = poTokens?.everMinted == true

    /** The sources that have refused a URL for one video, so the next attempt skips them. */
    private val failedSources = java.util.concurrent.ConcurrentHashMap<String, MutableSet<String>>()

    private fun failuresFor(videoId: String): MutableSet<String> =
        failedSources.computeIfAbsent(videoId) { java.util.concurrent.ConcurrentHashMap.newKeySet<String>() }

    /**
     * Ask the stream URL for its **last** byte.
     *
     * The first byte is the wrong question. When googlevideo rejects a proof-of-origin token it
     * still serves roughly the first megabyte and refuses everything past it, so a `bytes=0-1`
     * probe answers 206 for a token that is being rejected - which is what this probe used to ask,
     * and why the app called URLs alive right up to the moment the player asked for a later range
     * and got a 403. The tail byte answers 403 for a rejected token and 206 for an accepted one
     * (measured 5 of 5 against real reads in NeriPlayer's write-up, PR #855).
     *
     * A 403 on the first request of a URL that was just minted is the signature of the client
     * being refused, not of an old URL. The player runs this beside its own preparation and
     * cancels the preparation on a refusal, so the check costs no time in front of first sound
     * and the client is still rotated by the resolver.
     *
     * -1 is "no verdict": a local or debug URL has nothing to prove, and a probe whose own
     * request failed says nothing about the stream.
     */
    override fun probeStream(url: String): StreamProbe {
        if (!url.contains("googlevideo.com")) return StreamProbe(-1)
        return try {
            val res = http.probe(url, mapOf("Range" to lastByteRange(url), "Accept-Encoding" to "identity"))
            if (res.code >= 400) {
                // Both ranges on a refusal, because the two readings of a 403 are very different:
                // a first byte that answers 206 while the tail answers 403 is a refused token,
                // which is the whole reason this probe exists; 403 on both is a URL that was
                // never going to play, and the old probe was passing it. One extra byte, only
                // when there is a refusal to explain.
                val first = runCatching {
                    http.probe(url, mapOf("Range" to "bytes=0-1", "Accept-Encoding" to "identity")).code
                }.getOrDefault(-1)
                return StreamProbe(res.code, "tail=${res.code} first=$first")
            }
            // 206 is what a range request should answer, and what googlevideo answers. A 200
            // means the server ignored the range: the URL is alive and will still play, so the
            // caller accepts it, because refusing it would break a working track over a
            // formality.
            StreamProbe(res.code, res.body)
        } catch (t: Throwable) {
            StreamProbe(-1)
        }
    }

    /**
     * The range that asks for the last byte. googlevideo URLs carry `clen`, the content length, so
     * the last byte has an address; without it, a suffix range asks the same question.
     */
    private fun lastByteRange(url: String): String {
        val length = CLEN.find(url)?.groupValues?.get(1)?.toLongOrNull()
        return if (length != null && length > 0) "bytes=${length - 1}-" else "bytes=-1"
    }

    private fun viaNewPipe(videoId: String): Source {
        val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId")
        val streams = info.audioStreams.mapNotNull { s ->
            if (!s.isUrl) return@mapNotNull null
            val url = s.content
            if (url.isNullOrBlank()) return@mapNotNull null
            AudioCandidate(
                itag = s.itag,
                mimeType = s.format?.mimeType ?: "",
                bitrateKbps = kbpsOf(s.itag, s.averageBitrate, s.bitrate),
                url = url,
                hasThrottleParam = url.contains("&n=") || url.contains("?n="),
                source = "newpipe:VISIONOS"
            )
        }
        return Source(streams, info.name.orEmpty(), info.uploaderName.orEmpty(), info.duration)
    }

    private fun searchNewPipe(query: String, limit: Int): List<MatchCandidate> {
        val extractor = ServiceList.YouTube.getSearchExtractor(query)
        val out = ArrayList<MatchCandidate>(limit)
        var page = extractor.initialPage
        while (true) {
            for (item in page.items) {
                if (item !is StreamInfoItem) continue
                // Live streams report a non-positive duration and never match a studio track.
                if (item.duration <= 0) continue
                val videoId = extractVideoId(item.url) ?: continue
                out.add(
                    MatchCandidate(
                        videoId = videoId,
                        title = item.name.orEmpty(),
                        uploader = item.uploaderName.orEmpty(),
                        durationSec = item.duration,
                        viewCount = item.viewCount,
                        thumbnailUrl = item.thumbnails.firstOrNull()?.url
                    )
                )
                if (out.size >= limit) return out
            }
            if (!page.hasNextPage()) break
            page = extractor.getPage(page.nextPage)
        }
        return out
    }

    // ---------------------------------------------------------------- helpers

    private fun store(
        videoId: String,
        chosen: AudioCandidate,
        title: String,
        uploader: String,
        durationSec: Long,
        matchScore: Double,
        alternates: List<MatchCandidate>
    ): ResolvedAudio {
        val now = System.currentTimeMillis()
        val resolved = ResolvedAudio(
            videoId = videoId,
            title = title,
            uploader = uploader,
            durationSec = durationSec,
            url = chosen.url,
            itag = chosen.itag,
            mimeType = chosen.mimeType,
            bitrateKbps = chosen.bitrateKbps,
            codec = chosen.codec,
            source = chosen.source,
            resolvedAtMs = now,
            expiresAtMs = expiryOf(chosen.url) ?: (now + DEFAULT_TTL_MS),
            hasThrottleParam = chosen.hasThrottleParam,
            matchScore = matchScore,
            alternates = alternates
        )
        cache.put(resolved)
        return resolved
    }

    /** googlevideo URLs carry `expire=<epoch seconds>`; use it instead of guessing a TTL. */
    private fun expiryOf(url: String): Long? =
        EXPIRY.find(url)?.groupValues?.get(1)?.toLongOrNull()?.times(1000)

    /**
     * NewPipe does not always fill in a bitrate for VISIONOS audio streams (observed: itag 251
     * came back with averageBitrate 0), so fall back to the itag's published bitrate.
     */
    private fun kbpsOf(itag: Int, averageBitrate: Int, bitrate: Int): Int {
        val raw = if (averageBitrate > 0) averageBitrate else bitrate
        return when {
            raw >= 1000 -> raw / 1000          // bits per second
            raw > 0 -> raw                     // already kilobits
            else -> ITAG_KBPS[itag] ?: 0
        }
    }

    private fun extractVideoId(url: String?): String? {        if (url == null) return null
        return VIDEO_ID.find(url)?.groupValues?.get(1)
    }

    private fun buildQuery(track: Track): String =
        listOf(track.artistName, track.title).filter { it.isNotBlank() }.joinToString(" ")

    private fun trackKey(track: Track): String = "deezer:${track.id}"

    /**
     * A short kind for the record, not a sentence. The app shows its own words; this only has to
     * be enough to tell one client's refusal from another's in a log line.
     */
    private fun statusOf(e: ResolveException): String = when (e) {
        is ResolveException.Http -> "http ${e.code}"
        is ResolveException.BotGate -> "botgate"
        is ResolveException.RateLimited -> "rate-limited"
        is ResolveException.RegionBlocked -> "region"
        is ResolveException.PaidOnly -> "paid-only"
        is ResolveException.Unavailable -> "unavailable"
        is ResolveException.AgeRestricted -> "age-restricted"
        is ResolveException.NoAudioStreams -> "no-audio"
        is ResolveException.Network -> "network"
        is ResolveException.LowConfidence -> "no-match"
        else -> e::class.java.simpleName
    }

    private fun mapError(t: Throwable): ResolveException {
        if (t is ResolveException) return t
        return when (t) {
            is SignInConfirmNotBotException -> ResolveException.BotGate(t.message.orEmpty())
            is AgeRestrictedContentException -> ResolveException.AgeRestricted(t.message.orEmpty())
            is GeographicRestrictionException -> ResolveException.RegionBlocked(t.message.orEmpty())
            is PaidContentException -> ResolveException.PaidOnly(t.message.orEmpty())
            is YoutubeMusicPremiumContentException -> ResolveException.PaidOnly(t.message.orEmpty())
            is PrivateContentException -> ResolveException.Unavailable(t.message.orEmpty())
            is ContentNotAvailableException -> ResolveException.Unavailable(t.message.orEmpty())
            is ReCaptchaException -> ResolveException.BotGate(t.message.orEmpty())
            // YouTube sometimes answers a cloud or datacenter IP with an HTML block page
            // instead of JSON. That is the same wall as the bot check, so it has to land on
            // the retryable side: a hard error would tell the user to give up when a retry
            // is what actually works.
            is ParsingException -> {
                val detail = t.message.orEmpty()
                // An HTML page where JSON was expected is the block wall. Anything else is an
                // extraction failure: the phone is online, so it is not a connection problem.
                if (detail.contains("Got HTML document", ignoreCase = true)) ResolveException.BotGate(detail)
                else ResolveException.Unknown("could not parse YouTube's answer: $detail", t)
            }
            is HttpResponseException -> {
                val detail = t.message.orEmpty()
                if (detail.contains("429")) {
                    ResolveException.RateLimited(detail)
                } else {
                    val code = Regex("""\b(\d{3})\b""").find(detail)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: -1
                    ResolveException.Http(code, detail)
                }
            }
            is IOException -> ResolveException.Network(t.message.orEmpty(), t)
            else -> ResolveException.Unknown(t::class.java.simpleName + ": " + t.message.orEmpty(), t)
        }
    }

    companion object {
        private const val DEFAULT_TTL_MS = 3 * 60 * 60 * 1000L
        /** The query parameter a stream URL carries when it was minted with a token. */
        private const val POT_PARAM = "&pot="
        private val ITAG_KBPS = mapOf(139 to 48, 140 to 128, 249 to 50, 250 to 70, 251 to 160)
        private val EXPIRY = Regex("[?&]expire=(\\d+)")
        private val CLEN = Regex("[?&]clen=(\\d+)")
        private val VIDEO_ID = Regex("(?:v=|youtu\\.be/|/shorts/|/embed/)([A-Za-z0-9_-]{11})")
        @Volatile private var initialized = false
    }
}

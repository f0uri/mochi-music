package dev.f0uri.ytmusic.playback

import dev.f0uri.ytmusic.model.MatchCandidate
import dev.f0uri.ytmusic.net.Http
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Raw InnerTube access, used only as the second attempt after NewPipe.
 *
 * NewPipe Extractor 0.27.2 fetches the player response with the VISIONOS client only
 * (YoutubeStreamExtractor.onFetchPage -> fetchVisionOsClient). When that response comes
 * back gated, this class can try a different client shape without waiting for a library
 * release.
 *
 * What was measured from this environment on 2026-12-22:
 *  - VISIONOS and ANDROID_VR both returned OK with itags 139/140/249/250/251 and plain,
 *    unencrypted URLs (no `signatureCipher`, no `n` parameter).
 *  - WEB and MWEB returned UNPLAYABLE "The page needs to be reloaded." (poToken path).
 *  - ANDROID and IOS returned HTTP 400 FAILED_PRECONDITION (attestation).
 *  - When the IP got hot, every client returned LOGIN_REQUIRED "Sign in to confirm you're
 *    not a bot". Client choice did not help; only waiting did.
 */
class InnertubeClient(
    private val http: Http,
    private val baseUrl: String = "https://www.youtube.com"
) {

    data class ClientSpec(
        val name: String,
        val id: Int,
        val version: String,
        val userAgent: String,
        val device: Map<String, Any> = emptyMap()
    )

    data class PlayerResult(
        val status: String,
        val reason: String,
        val audio: List<AudioCandidate>
    )

    // ---------------------------------------------------------------- clients

    companion object {
        val VISIONOS = ClientSpec(
            name = "VISIONOS",
            id = 101,
            version = "1.04",
            userAgent = "com.google.visionos.youtube/1.04(RealityDevice17,1; U; CPU visionOS 26_6_0 like Mac OS X; US)",
            device = mapOf(
                "deviceMake" to "Apple",
                "deviceModel" to "RealityDevice17,1",
                "osName" to "visionOS",
                "osVersion" to "26.6.0.23O770"
            )
        )

        val ANDROID_VR = ClientSpec(
            name = "ANDROID_VR",
            id = 28,
            version = "1.62.27",
            userAgent = "com.google.android.apps.youtube.vr.oculus/1.62.27 (Linux; U; Android 12; GB) gzip",
            device = mapOf(
                "androidSdkVersion" to 32,
                "deviceMake" to "Oculus",
                "deviceModel" to "Quest 3",
                "osName" to "Android",
                "osVersion" to "12"
            )
        )

        /**
         * The web client. It is the one client whose player requests take a proof-of-origin token,
         * so it is the attempt that uses [PoTokens]. Without a token it is the client YouTube
         * refuses hardest, which is why it is tried last and only with a token in hand.
         */
        val WEB = ClientSpec(
            name = "WEB",
            id = 1,
            version = WEB_VERSION,
            userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.3"
        )

        /** Public InnerTube key used by the web player. Not a secret and not user-specific. */
        private const val WEB_KEY = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8"

        /**
         * The web client version used for the one request that mints [visitorData]. It only has
         * to be recent enough to be answered; it is not the client that plays anything.
         */
        private const val WEB_VERSION = "2.20261221.00.00"
    }

    /**
     * A visitor id, fetched once per process and then reused.
     *
     * Every client that has a real session carries one, and a player request without it is a
     * request from nobody: the attestation binding YouTube checks is built on the visitor, so a
     * missing one makes a refusal deterministic instead of something that heals on a retry.
     * ViMusic hardcodes one in every player context and NewPipe fetches a fresh one before every
     * player request; this is the same idea, cached because it does not change within a process.
     *
     * Null when YouTube would not give us one, which is not fatal: the request then goes out
     * exactly as it did before, and the log records that the visitor was missing.
     */
    private fun visitorData(): String? {
        visitorDataCache?.let { return it }
        synchronized(visitorLock) {
            visitorDataCache?.let { return it }
            val fetched = fetchVisitorData()
            if (fetched != null) visitorDataCache = fetched
            return fetched
        }
    }

    private fun fetchVisitorData(): String? {
        // The endpoint that exists for this. A WEB context is what it wants; the answer is the
        // visitor in the response context.
        try {
            val client = JSONObject()
                .put("clientName", "WEB")
                .put("clientVersion", WEB_VERSION)
                .put("hl", "en")
                .put("gl", "US")
            val body = JSONObject()
                .put("context", JSONObject().put("client", client))
                .toString()
            val res = http.post(
                "$baseUrl/youtubei/v1/visitor_id?key=$WEB_KEY",
                body.toByteArray(Charsets.UTF_8),
                mapOf(
                    "Content-Type" to "application/json",
                    "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
                    "Origin" to baseUrl,
                    "Accept-Language" to "en-US,en;q=0.9"
                )
            )
            if (res.code in 200..299) {
                val visitor = JSONObject(res.body)
                    .optJSONObject("responseContext")
                    ?.optString("visitorData", "")
                    ?.takeIf { it.isNotBlank() }
                if (visitor != null) return visitor
            }
        } catch (_: Throwable) {
            // Fall through to the page read below.
        }
        // The same value is in the page's own config. Second, because the endpoint above is the
        // one that exists for it and this is the one that can change shape without notice.
        return try {
            val res = http.get(
                "$baseUrl/",
                mapOf(
                    "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
                    "Accept-Language" to "en-US,en;q=0.9"
                )
            )
            if (res.code !in 200..299) return null
            Regex("\"visitorData\"\\s*:\\s*\"([^\"]+)\"")
                .find(res.body)?.groupValues?.get(1)?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
    }

    @Volatile private var visitorDataCache: String? = null
    private val visitorLock = Any()

    // ---------------------------------------------------------------- player

    /**
     * [poToken] is the proof-of-origin token for this video and [visitorOverride] the visitor it
     * was minted for; the two have to travel together or YouTube answers as if neither was sent.
     */
    fun player(
        videoId: String,
        spec: ClientSpec,
        poToken: String? = null,
        visitorOverride: String? = null
    ): PlayerResult {
        val client = JSONObject()
            .put("clientName", spec.name)
            .put("clientVersion", spec.version)
            .put("hl", "en")
            .put("gl", "US")
        spec.device.forEach { (k, v) -> client.put(k, v) }
        // The visitor goes in the client object, beside platform and the device fields, which is
        // where the clients that work put it. Without it the request is from nobody.
        val visitor = visitorOverride ?: visitorData()
        if (visitor != null) client.put("visitorData", visitor)

        val body = JSONObject()
            .put("context", JSONObject().put("client", client))
            .put("videoId", videoId)
            .put("contentCheckOk", true)
            .put("racyCheckOk", true)
        if (!poToken.isNullOrEmpty()) {
            body.put(
                "serviceIntegrityDimensions",
                JSONObject().put("poToken", poToken)
            )
        }
        val payload = body.toString()

        val headers = LinkedHashMap<String, String>()
        headers["Content-Type"] = "application/json"
        headers["User-Agent"] = spec.userAgent
        headers["X-YouTube-Client-Name"] = spec.id.toString()
        headers["X-YouTube-Client-Version"] = spec.version
        headers["Origin"] = baseUrl
        headers["Accept-Language"] = "en-US,en;q=0.9"
        // The same visitor, again as a header: the clients that work send it both ways.
        if (visitor != null) headers["X-Goog-Visitor-Id"] = visitor

        val res = http.post(
            "$baseUrl/youtubei/v1/player",
            payload.toByteArray(Charsets.UTF_8),
            headers
        )

        if (res.code == 429) throw ResolveException.RateLimited("HTTP 429 from InnerTube player")
        if (res.code == 400) {
            // The request was refused, not lost. Measured from a datacenter IP: this endpoint
            // answers 400 "Precondition check failed" for the ANDROID client. Calling that a
            // network failure is what told the user his connection was broken when it was not.
            throw ResolveException.Http(400, "InnerTube rejected the ${spec.name} request")
        }
        if (res.code !in 200..299) {
            throw ResolveException.Http(res.code, "InnerTube refused the ${spec.name} request")
        }

        val json = try {
            JSONObject(res.body)
        } catch (t: org.json.JSONException) {
            // A block page, not a player response. Retryable, not fatal.
            throw ResolveException.BotGate(
                "${spec.name} got an HTML block page where a JSON player response was expected"
            )
        }
        val playability = json.optJSONObject("playabilityStatus") ?: JSONObject()
        val status = playability.optString("status", "UNKNOWN")
        val reason = playability.optString("reason", "")

        if (!status.equals("OK", ignoreCase = true)) {
            throw mapPlayability(status, reason)
        }

        val streaming = json.optJSONObject("streamingData") ?: JSONObject()
        val formats = streaming.optJSONArray("adaptiveFormats") ?: JSONArray()
        val out = ArrayList<AudioCandidate>(4)
        for (i in 0 until formats.length()) {
            val f = formats.optJSONObject(i) ?: continue
            val mime = f.optString("mimeType", "")
            if (!mime.startsWith("audio")) continue
            val url = f.optString("url", "")
            // A cipher-only format would need JS descrambling; NewPipe owns that, not us.
            if (url.isEmpty()) continue
            out.add(
                AudioCandidate(
                    itag = f.optInt("itag", -1),
                    mimeType = mime,
                    bitrateKbps = f.optInt("bitrate", 0) / 1000,
                    url = url,
                    hasThrottleParam = url.contains("&n=") || url.contains("?n="),
                    source = "innertube:${spec.name}"
                )
            )
        }
        if (out.isEmpty()) {
            throw ResolveException.NoAudioStreams("${spec.name} returned no audio-only formats")
        }
        return PlayerResult(status, reason, out)
    }

    private fun mapPlayability(status: String, reason: String): ResolveException {
        val r = reason.lowercase()
        return when {
            status.equals("LOGIN_REQUIRED", true) && r.contains("bot") ->
                ResolveException.BotGate("$status: $reason")
            status.equals("LOGIN_REQUIRED", true) && r.contains("inappropriate") ->
                ResolveException.AgeRestricted("$status: $reason")
            status.equals("LOGIN_REQUIRED", true) ->
                ResolveException.AgeRestricted("$status: $reason")
            r.contains("country") -> ResolveException.RegionBlocked("$status: $reason")
            r.contains("premium") || r.contains("payment") || r.contains("members") ->
                ResolveException.PaidOnly("$status: $reason")
            r.contains("private") || r.contains("terminated") || r.contains("unavailable") ->
                ResolveException.Unavailable("$status: $reason")
            else -> ResolveException.Unavailable("$status: $reason")
        }
    }

    // ---------------------------------------------------------------- search

    /**
     * Fallback search straight against the web InnerTube endpoint. NewPipe's search
     * extractor is the primary path; this exists so a broken extractor does not take
     * search down with it.
     */
    fun search(query: String, limit: Int = 8): List<MatchCandidate> {
        val client = JSONObject()
            .put("clientName", "WEB")
            .put("clientVersion", "2.20261221.00.00")
            .put("hl", "en")
            .put("gl", "US")

        val body = JSONObject()
            .put("context", JSONObject().put("client", client))
            .put("query", query)
            .toString()

        val res = http.post(
            "$baseUrl/youtubei/v1/search?key=$WEB_KEY",
            body.toByteArray(Charsets.UTF_8),
            mapOf(
                "Content-Type" to "application/json",
                "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
                "Origin" to baseUrl,
                "Accept-Language" to "en-US,en;q=0.9"
            )
        )
        if (res.code !in 200..299) throw ResolveException.Http(res.code, "InnerTube refused the search request")

        val root = JSONObject(res.body)
        val renderers = ArrayList<JSONObject>()
        collectVideoRenderers(root, renderers)

        return renderers.mapNotNull { r ->
            val videoId = r.optString("videoId", "")
            if (videoId.length != 11) return@mapNotNull null
            val title = r.optJSONObject("title")
                ?.optJSONArray("runs")?.optJSONObject(0)?.optString("text", "")
                ?: r.optJSONObject("title")?.optString("simpleText", "")
                ?: ""
            val owner = r.optJSONObject("ownerText")
                ?.optJSONArray("runs")?.optJSONObject(0)?.optString("text", "")
                ?: ""
            val lengthText = r.optJSONObject("lengthText")?.optString("simpleText", "") ?: ""
            MatchCandidate(
                videoId = videoId,
                title = title,
                uploader = owner,
                durationSec = parseHms(lengthText),
                viewCount = r.optJSONObject("viewCountText")
                    ?.optString("simpleText", "")?.filter { it.isDigit() }?.toLongOrNull() ?: 0L,
                thumbnailUrl = r.optJSONObject("thumbnail")
                    ?.optJSONArray("thumbnails")?.optJSONObject(0)?.optString("url", ""),
                score = 0.0
            )
        }.take(limit)
    }

    private fun collectVideoRenderers(node: Any?, out: MutableList<JSONObject>) {
        when (node) {
            is JSONObject -> {
                node.optJSONObject("videoRenderer")?.let { out.add(it) }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (k != "videoRenderer") collectVideoRenderers(node.opt(k), out)
                }
            }
            is JSONArray -> for (i in 0 until node.length()) collectVideoRenderers(node.opt(i), out)
        }
    }

    private fun parseHms(text: String): Long {
        if (text.isBlank()) return 0
        val parts = text.split(':').mapNotNull { it.trim().toLongOrNull() }
        return when (parts.size) {
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            2 -> parts[0] * 60 + parts[1]
            1 -> parts[0]
            else -> 0
        }
    }

    fun encode(s: String): String = URLEncoder.encode(s, "UTF-8")
}

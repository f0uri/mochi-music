package dev.f0uri.ytmusic.playback

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import dev.f0uri.ytmusic.net.Http
import java.util.Base64
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.json.JSONArray
import org.json.JSONObject

/**
 * Mints YouTube's proof-of-origin token on the phone.
 *
 * YouTube asks anonymous player requests to prove they came from a real client. The proof is a
 * short token only a browser can produce: Google's BotGuard program has to run in a page, its
 * answer is traded for an integrity token, and that token signs a string tied to one video.
 *
 * Why this exists: his phone has been getting 403 on a URL that was fourteen seconds old with six
 * hours left on it, and every refusal in the store carries `pot=false` - no token. Rotating clients
 * does not produce a token, so the rotation was never going to fix it.
 *
 * The page is local and empty: the app makes the two network calls (challenge and integrity) and
 * hands the strings in, so the WebView never touches the network itself. No account, no cookies.
 *
 * Every call is blocking and belongs on a background thread - the resolver already runs there.
 * A token is bound to the client that asks for it, which is why the caller names the video and the
 * client separately.
 */
/**
 * Where a proof-of-origin token comes from.
 *
 * The rule that matters is [everMinted]: until something has minted a token, a stream URL without
 * one is the best answer there is; from the first mint onwards it is the answer from the clients
 * that keep getting refused, and the cache must not serve it. A test needs that switch without a
 * WebView, which is why the minter is an interface and the BotGuard implementation sits behind it.
 */
interface PoTokenProvider {
    /** True once a token has been minted at least once, which is what the cache rule keys on. */
    val everMinted: Boolean

    /** A token for this video, or null when one cannot be minted right now. */
    fun token(videoId: String): String?

    /** The visitor id the token was minted for; it travels with the token. */
    fun visitorData(): String?

    /**
     * Throw this video's token away. A 403 on a URL the token produced is the token being
     * refused, and asking again with it would get the same answer.
     */
    fun invalidate(videoId: String)
}

class PoTokens(
    context: Context,
    private val http: Http,
) : PoTokenProvider {

    private val app: Context = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val ids = AtomicInteger()
    private val pending = ConcurrentHashMap<Int, CompletableFuture<String>>()
    private val minted = ConcurrentHashMap<String, Pair<String, Long>>()
    private val gate = Any()

    @Volatile private var view: WebView? = null
    @Volatile private var integrity: String? = null
    @Volatile private var integrityExpiry = 0L
    @Volatile private var visitor: String? = null
    @Volatile private var visitorExpiry = 0L

    @Volatile override var everMinted: Boolean = false
        private set

    /**
     * A token for this video, or null when YouTube's own service cannot be reached or the page
     * cannot run the program. Never throws: the caller reports a tokenless resolution instead.
     */
    override fun token(videoId: String): String? {
        cached(videoId)?.let { return it }
        synchronized(gate) {
            cached(videoId)?.let { return it }
            if (!prepare()) return null
            val fresh = mint(videoId) ?: return null
            minted[videoId] = fresh to (System.currentTimeMillis() + MINT_TTL_MS)
            everMinted = true
            return fresh
        }
    }

    /** The visitor id YouTube handed this device, which its apps send back with each request. */
    override fun invalidate(videoId: String) {
        minted.remove(videoId)
    }

    override fun visitorData(): String? {
        val now = System.currentTimeMillis()
        visitor?.let { if (now < visitorExpiry) return it }
        val answer = requestVisitorData() ?: return null
        val data = runCatching {
            JSONObject(answer).optJSONObject("responseContext")?.optString("visitorData")
        }.getOrNull()
        if (data.isNullOrEmpty()) return null
        visitor = data
        visitorExpiry = now + VISITOR_TTL_MS
        return data
    }

    private fun cached(identifier: String): String? {
        val hit = minted[identifier] ?: return null
        return if (System.currentTimeMillis() < hit.second) hit.first else null
    }

    /** Opens the page and gets an integrity token, once per session. */
    private fun prepare(): Boolean {
        val now = System.currentTimeMillis()
        integrity?.let { if (now < integrityExpiry) return true }
        if (!openPage()) return false
        val challenge = createChallenge() ?: return false
        val script = challenge.script ?: challenge.url?.let { fetchScript(it) }
        if (script.isNullOrEmpty()) return false
        val snapshot = eval(
            "mochiRun(" + JSONObject.quote(challenge.program) + "," +
                JSONObject.quote(challenge.globalName) + "," + JSONObject.quote(script) + ")",
            timeoutMs = 15_000,
        )
        if (snapshot.isNullOrEmpty()) return false
        val token = requestIntegrityToken(snapshot) ?: return false
        integrity = token
        integrityExpiry = System.currentTimeMillis() + INTEGRITY_TTL_MS
        return true
    }

    private fun mint(identifier: String): String? {
        val token = integrity ?: return null
        return eval(
            "mochiMint(" + JSONObject.quote(token) + "," + JSONObject.quote(identifier) + ")",
            timeoutMs = 8_000,
        )
    }

    /** Runs one expression in the page and waits for the bridge to answer it. */
    private fun eval(expression: String, timeoutMs: Long): String? {
        val id = ids.incrementAndGet()
        val answer = CompletableFuture<String>()
        pending[id] = answer
        val script = "(function(){try{var v=" + expression + ";" +
            "if(v&&v.then){v.then(function(r){MochiPo.done(" + id + ",String(r));}," +
            "function(e){MochiPo.fail(" + id + ",String((e&&e.stack)||e));});}" +
            "else{MochiPo.done(" + id + ",String(v));}}" +
            "catch(e){MochiPo.fail(" + id + ",String((e&&e.stack)||e));}})()"
        main.post { view?.evaluateJavascript(script, null) }
        return try {
            answer.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (error: Throwable) {
            null
        } finally {
            pending.remove(id)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun openPage(): Boolean {
        if (view != null) return true
        val html = runCatching {
            app.assets.open(ASSET).bufferedReader().use { it.readText() }
        }.getOrNull() ?: return false
        val loaded = CountDownLatch(1)
        main.post {
            runCatching {
                val web = WebView(app)
                web.settings.javaScriptEnabled = true
                // The page needs no network at all: every call it depends on is made here.
                web.settings.blockNetworkLoads = true
                web.settings.allowFileAccess = false
                web.settings.allowContentAccess = false
                web.addJavascriptInterface(Bridge(), BRIDGE)
                web.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(finished: WebView, url: String?) {
                        loaded.countDown()
                    }
                }
                web.loadDataWithBaseURL(ORIGIN, html, "text/html", "utf-8", null)
                view = web
            }.onFailure { loaded.countDown() }
        }
        return runCatching { loaded.await(8, TimeUnit.SECONDS) }.getOrDefault(false)
    }

    /** Asks the BotGuard service for a challenge. */
    private fun createChallenge(): Challenge? {
        val body = JSONArray().put(REQUEST_KEY).toString()
        val answer = post(CREATE_URL, body) ?: return null
        return Challenge.parse(answer)
    }

    /** Trades the program's answer for an integrity token. */
    private fun requestIntegrityToken(snapshot: String): String? {
        val body = JSONArray().put(REQUEST_KEY).put(snapshot).toString()
        val answer = post(INTEGRITY_URL, body) ?: return null
        val array = runCatching { JSONArray(answer) }.getOrNull() ?: return null
        return array.optString(0).takeIf { it.isNotEmpty() }
    }

    /** The interpreter is sometimes handed over as an address instead of as text. */
    private fun fetchScript(url: String): String? {
        val full = if (url.startsWith("//")) "https:$url" else url
        return runCatching {
            http.get(full, mapOf("User-Agent" to DESKTOP_UA)).body
        }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private fun requestVisitorData(): String? {
        val body = JSONObject()
            .put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject()
                        .put("clientName", "WEB")
                        .put("clientVersion", VISITOR_CLIENT_VERSION)
                        .put("hl", "en")
                        .put("gl", "US"),
                ),
            )
            .put("engagementType", "ENGAGEMENT_TYPE_PLAYBACK")
            .toString()
        return runCatching {
            val result = http.post(
                VISITOR_URL,
                body.toByteArray(Charsets.UTF_8),
                mapOf(
                    "Content-Type" to "application/json",
                    "X-YouTube-Client-Name" to "1",
                    "X-YouTube-Client-Version" to VISITOR_CLIENT_VERSION,
                    "User-Agent" to DESKTOP_UA,
                ),
            )
            if (result.code in 200..299) result.body else null
        }.getOrNull()
    }

    private fun post(url: String, body: String): String? = runCatching {
        val result = http.post(url, body.toByteArray(Charsets.UTF_8), JNN_HEADERS)
        if (result.code in 200..299) result.body else null
    }.getOrNull()

    /** The page's way back: it answers by id, so several calls can be in flight. */
    private inner class Bridge {

        @JavascriptInterface
        fun done(id: Int, value: String) {
            pending[id]?.complete(value)
        }

        @JavascriptInterface
        fun fail(id: Int, error: String) {
            pending[id]?.completeExceptionally(IllegalStateException(error.take(160)))
        }
    }

    /** YouTube's BotGuard challenge, decoded. */
    internal data class Challenge(
        val program: String,
        val globalName: String,
        val script: String?,
        val url: String?,
    ) {
        companion object {

            fun parse(body: String): Challenge? {
                val outer = runCatching { JSONArray(body) }.getOrNull() ?: return null

                // The shape the service uses now: [ null, "<scrambled>" ].
                val inner = (outer.opt(1) as? String)
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { scrambled -> runCatching { JSONArray(unscramble(scrambled)) }.getOrNull() }
                if (inner != null) {
                    val program = inner.optString(4)
                    val globalName = inner.optString(5)
                    if (program.isEmpty() || globalName.isEmpty()) return null
                    return Challenge(
                        program = program,
                        globalName = globalName,
                        script = firstString(inner.optJSONArray(1)),
                        url = firstString(inner.optJSONArray(2)),
                    )
                }

                // The older shape, still worth reading in case the service swings back: an object.
                val flat = outer.optJSONObject(0) ?: return null
                val program = flat.optString("program")
                val globalName = flat.optString("globalName")
                if (program.isEmpty() || globalName.isEmpty()) return null
                return Challenge(
                    program = program,
                    globalName = globalName,
                    script = flat.optJSONObject("interpreterJavascript")
                        ?.optString("privateDoNotAccessOrElseSafeScriptWrappedValue"),
                    url = flat.optJSONObject("interpreterUrl")
                        ?.optString("privateDoNotAccessOrElseTrustedResourceUrlWrappedValue"),
                )
            }

            /** Base64, then every byte lifted by 97: the service's own scrambling. */
            internal fun unscramble(scrambled: String): String {
                val bytes = decodeBase64(scrambled) ?: return ""
                val lifted = ByteArray(bytes.size) { index -> (bytes[index].toInt() + 97).toByte() }
                return String(lifted, Charsets.UTF_8)
            }

            private fun decodeBase64(text: String): ByteArray? {
                val padded = when (text.length % 4) {
                    2 -> text + "=="
                    3 -> text + "="
                    0 -> text
                    else -> return null
                }
                return runCatching { Base64.getDecoder().decode(padded) }.getOrNull()
                    ?: runCatching { Base64.getUrlDecoder().decode(padded) }.getOrNull()
            }

            private fun firstString(array: JSONArray?): String? {
                if (array == null) return null
                for (index in 0 until array.length()) {
                    val value = array.opt(index) as? String
                    if (!value.isNullOrEmpty()) return value
                }
                return null
            }
        }
    }

    private companion object {
        const val ASSET = "po_token.html"
        const val BRIDGE = "MochiPo"
        const val ORIGIN = "https://www.youtube.com"

        const val CREATE_URL = "https://www.youtube.com/api/jnn/v1/Create"
        const val INTEGRITY_URL = "https://www.youtube.com/api/jnn/v1/GenerateIT"
        const val VISITOR_URL = "https://www.youtube.com/youtubei/v1/att/get?prettyPrint=false"

        /** BotGuard's public web key and the request key the web player uses. */
        const val GOOGLE_API_KEY = "AIzaSyDyT5W0Jh49F30Pqqtyfdf7pDLFKLJoAnw"
        const val REQUEST_KEY = "O43z0dpjhgX20SCx4KAo"
        const val PROTOBUF = "application/json+protobuf"

        const val VISITOR_CLIENT_VERSION = "2.20260726.00.00"
        const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/131.0.0.0 Safari/537.3"

        val JNN_HEADERS = mapOf(
            "Content-Type" to PROTOBUF,
            "x-goog-api-key" to GOOGLE_API_KEY,
            "x-user-agent" to "grpc-web-javascript/0.1",
            "Accept" to "application/json",
        )

        /** The service said 12 hours; keep a margin so a token is never used as it expires. */
        const val INTEGRITY_TTL_MS = 11 * 60 * 60 * 1000L
        const val MINT_TTL_MS = 30 * 60 * 1000L
        const val VISITOR_TTL_MS = 6 * 60 * 60 * 1000L
    }
}

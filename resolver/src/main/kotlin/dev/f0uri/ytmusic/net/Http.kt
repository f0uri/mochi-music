package dev.f0uri.ytmusic.net

import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

data class HttpResult(
    val code: Int,
    val message: String,
    val body: String,
    val headers: Map<String, List<String>>,
    val url: String
)

/**
 * The whole library talks to the network through this, so the app can swap in OkHttp,
 * a proxy, or a test double without touching catalog or resolver code.
 */
interface Http {
    fun get(url: String, headers: Map<String, String> = emptyMap()): HttpResult
    fun post(url: String, body: ByteArray, headers: Map<String, String> = emptyMap()): HttpResult

    /**
     * A GET that stops at the status line. Used to ask a stream URL whether it will serve bytes
     * without pulling the file: a URL YouTube refuses is then caught in the resolver, where
     * another client can be asked for a fresh one, instead of in the player, where it costs the
     * listener the track.
     *
     * The body is read only when the answer is not 2xx, and only the first 512 bytes of it:
     * that is where YouTube writes the reason for a refusal, and it is a line of text, not a
     * song. A 2xx body is never read, so a probe can never pull the file it is asking about.
     */
    fun probe(url: String, headers: Map<String, String> = emptyMap()): HttpResult
}

/**
 * Plain JDK implementation. No third-party HTTP client, so the resolver adds no
 * dependency that could clash with the app's OkHttp version.
 */
class UrlConnectionHttp(
    private val connectTimeoutMs: Int = 12_000,
    private val readTimeoutMs: Int = 20_000,
    private val userAgent: String = DEFAULT_USER_AGENT
) : Http {

    override fun get(url: String, headers: Map<String, String>): HttpResult =
        request("GET", url, null, headers)

    override fun post(url: String, body: ByteArray, headers: Map<String, String>): HttpResult =
        request("POST", url, body, headers)

    override fun probe(url: String, headers: Map<String, String>): HttpResult {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Range", "bytes=0-1")
            // identity, not gzip: a range of two bytes through a gzip stream is not a range.
            setRequestProperty("Accept-Encoding", "identity")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            val code = conn.responseCode
            val headerMap = LinkedHashMap<String, List<String>>()
            conn.headerFields.forEach { (k, v) -> if (k != null) headerMap[k] = v ?: emptyList() }
            // The refusal's own words, capped. Nothing is read on a success.
            val body = if (code in 200..299) "" else {
                runCatching {
                    val buffer = ByteArray(512)
                    val read = conn.errorStream?.use { it.read(buffer) } ?: -1
                    if (read > 0) String(buffer, 0, read, Charsets.UTF_8) else ""
                }.getOrDefault("")
            }
            HttpResult(code, conn.responseMessage ?: "", body, headerMap, url)
        } finally {
            // Nothing of the body is read: the probe is the status line, and reading further
            // would pull a whole song through his data to learn one number.
            conn.disconnect()
        }
    }

    private fun request(
        method: String,
        url: String,
        body: ByteArray?,
        headers: Map<String, String>
    ): HttpResult {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            setRequestProperty("Accept-Encoding", "gzip")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Length", body.size.toString())
                conn.outputStream.use { it.write(body) }
            }
            val code = conn.responseCode
            val raw = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.let { stream ->
                    val input = if (conn.contentEncoding?.contains("gzip", ignoreCase = true) == true)
                        GZIPInputStream(stream) else stream
                    val out = ByteArrayOutputStream()
                    input.use { it.copyTo(out) }
                    out.toByteArray()
                } ?: ByteArray(0)
            val headerMap = LinkedHashMap<String, List<String>>()
            conn.headerFields.forEach { (k, v) -> if (k != null) headerMap[k] = v ?: emptyList() }
            return HttpResult(code, conn.responseMessage ?: "", String(raw, Charsets.UTF_8), headerMap, url)
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}

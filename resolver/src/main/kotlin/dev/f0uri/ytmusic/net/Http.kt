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

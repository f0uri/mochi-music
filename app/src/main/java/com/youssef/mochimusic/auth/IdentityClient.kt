package com.youssef.mochimusic.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * The account's identity, asked of the service that owns it: the handle and the badge.
 *
 * The app used to derive both itself, which is how his handle became @mansouriyoussef070 and why
 * the badge needed his address hardcoded in the source. The service owns them now. It is asked
 * for the handle, and if the account has none yet it is claimed with no name: the service has
 * f0uri reserved for him and returns it.
 *
 * Every failure path answers null. A 401, a timeout, a body that is not JSON, or a 409 the app
 * cannot resolve all mean "no answer", and the caller keeps the local fallback handle and no
 * badge. Nothing is invented on the client, and no address is ever sent.
 */
internal object IdentityClient {

    /** The Worker on his Cloudflare account. */
    const val BASE_URL = "https://mochi-handles.mansouriyoussef070.workers.dev"

    private const val TIMEOUT_MS = 8_000

    /** What the service says the account is. */
    data class Identity(val handle: String, val verified: Boolean, val displayName: String?)

    suspend fun identity(idToken: String?, baseUrl: String = BASE_URL): Identity? {
        if (idToken.isNullOrBlank() || baseUrl.isBlank()) return null
        return withContext(Dispatchers.IO) {
            val me = call(idToken, baseUrl, "GET", "/v1/handles/me", null)
            if (me != null && me.first == 200) {
                val body = me.second
                val handle = body.optString("handle").takeIf { it.isNotBlank() }
                if (handle != null) {
                    return@withContext Identity(
                        handle = handle,
                        verified = body.optBoolean("verified", false),
                        displayName = body.optString("display_name").takeIf { it.isNotBlank() },
                    )
                }
            }
            if (me != null && me.first != 404) return@withContext null

            // No handle yet: claim with no name, which is what gives his account f0uri.
            val claimed = call(idToken, baseUrl, "POST", "/v1/handles/claim", "{}")
            when {
                claimed == null -> null
                claimed.first == 200 -> {
                    val body = claimed.second
                    val handle = body.optString("handle").takeIf { it.isNotBlank() }
                        ?: return@withContext null
                    Identity(
                        handle = handle,
                        verified = body.optBoolean("verified", false),
                        displayName = body.optString("display_name").takeIf { it.isNotBlank() },
                    )
                }
                // Already his: read it back rather than claiming again.
                claimed.first == 409 && claimed.second.optString("status") == "already_claimed" ->
                    identity(idToken, baseUrl)
                else -> null
            }
        }
    }

    /** The status code and the parsed body, or null when nothing came back at all. */
    private fun call(
        idToken: String,
        baseUrl: String,
        method: String,
        path: String,
        body: String?,
    ): Pair<Int, JSONObject>? = runCatching {
        val connection = (URL(baseUrl + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Authorization", "Bearer $idToken")
            setRequestProperty("Accept", "application/json")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                outputStream.use { it.write(body.toByteArray()) }
            }
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            code to runCatching { JSONObject(text) }.getOrElse { JSONObject() }
        } finally {
            connection.disconnect()
        }
    }.getOrNull()
}

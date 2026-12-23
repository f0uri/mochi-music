package com.youssef.mochimusic.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * The badge, asked of the service that decides it.
 *
 * The app used to answer this itself by comparing the signed-in address to a hardcoded one,
 * which put his email in the source of every build and made the check something a patched APK
 * could fake. The service owns the answer now: this sends the Google ID token it was given at
 * sign-in and reads `verified` from the reply.
 *
 * It fails closed in every direction: a timeout, a refusal, a body that is not JSON, a missing
 * field, or no token at all all answer false, so the check is absent rather than guessed.
 */
internal object IdentityClient {

    /** The Worker on his Cloudflare account. */
    const val BASE_URL = "https://mochi-handles.mansouriyoussef070.workers.dev"

    private const val TIMEOUT_MS = 8_000

    suspend fun verified(idToken: String?, baseUrl: String = BASE_URL): Boolean {
        if (idToken.isNullOrBlank() || baseUrl.isBlank()) return false
        return withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL("$baseUrl/v1/handles/me").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    setRequestProperty("Authorization", "Bearer $idToken")
                    setRequestProperty("Accept", "application/json")
                }
                try {
                    if (connection.responseCode != 200) return@runCatching false
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    JSONObject(body).optBoolean("verified", false)
                } finally {
                    connection.disconnect()
                }
            }.getOrDefault(false)
        }
    }
}

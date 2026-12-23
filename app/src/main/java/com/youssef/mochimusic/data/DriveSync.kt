package com.youssef.mochimusic.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"

internal sealed interface SyncState {
    data object Off : SyncState
    data object NeedsConsent : SyncState
    data object Syncing : SyncState
    data class Synced(val atMillis: Long) : SyncState
    data class Failed(val message: String, val retryable: Boolean) : SyncState
}

/** Bridges a Play Services Task to a suspend call without another dependency. */
private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { value -> if (continuation.isActive) continuation.resume(value) }
    addOnFailureListener { error -> continuation.cancel(error) }
}

/**
 * Library sync into the user's own Google Drive app data folder.
 *
 * Nothing here runs on a screen: the local store stays the source of truth and
 * this only pushes and pulls in the background. drive.appdata is separate
 * consent from sign-in, so the scope is requested only when sync is switched on.
 * Each account gets its own document, so one account can never read another's.
 */
internal class DriveSync(context: Context) {

    private val appContext = context.applicationContext
    private val stateFlow = MutableStateFlow<SyncState>(SyncState.Off)
    val state: StateFlow<SyncState> = stateFlow.asStateFlow()

    private val scope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + Dispatchers.Main.immediate,
    )
    private var token: String? = null
    private var accountId: String? = null
    private var library: LibraryRepository? = null

    /** Starts consent for drive.appdata. Calls [onNeedsConsent] when the user must approve. */
    suspend fun enable(
        activity: Activity?,
        accountId: String,
        library: LibraryRepository,
        onNeedsConsent: (IntentSenderRequest) -> Unit,
    ) {
        this.library = library
        if (activity == null) {
            stateFlow.value = SyncState.Failed("signin", retryable = true)
            return
        }
        this.accountId = accountId
        stateFlow.value = SyncState.Syncing
        val request = AuthorizationRequest.Builder()
            .setRequestedScopes(listOf(Scope(DRIVE_APPDATA_SCOPE)))
            .build()
        val result = runCatching { Identity.getAuthorizationClient(activity).authorize(request).awaitResult() }
            .getOrElse { error ->
                stateFlow.value = SyncState.Failed(messageFor(error), retryable = true)
                return
            }
        if (result.hasResolution()) {
            stateFlow.value = SyncState.NeedsConsent
            onNeedsConsent(IntentSenderRequest.Builder(result.pendingIntent!!.intentSender).build())
        } else {
            token = result.accessToken
            scope.launch { sync() }
        }
    }

    /** Continues after the consent screen returns. */
    fun onConsentResult(activity: Activity, intent: Intent?) {
        if (intent == null) {
            stateFlow.value = SyncState.Failed("denied", retryable = true)
            return
        }
        val result: AuthorizationResult = runCatching {
            Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(intent)
        }.getOrNull() ?: run {
            stateFlow.value = SyncState.Failed("denied", retryable = true)
            return
        }
        token = result.accessToken
        scope.launch { sync() }
    }

    fun disable() {
        token = null
        accountId = null
        stateFlow.value = SyncState.Off
    }

    /** Pulls, merges and pushes. Never throws: every outcome lands in [state]. */
    private suspend fun sync() {
        val current = token ?: return
        val id = accountId ?: return
        val library = library ?: return
        stateFlow.value = SyncState.Syncing
        val remote = DriveLibraryRemoteSource(current, id)
        val outcome = runCatching {
            val pulled = remote.pull()
            library.merge(pulled)
            remote.push(library.snapshot.value)
        }
        outcome.onSuccess { stateFlow.value = SyncState.Synced(System.currentTimeMillis()) }
            .onFailure { error ->
                Log.w("DriveSync", "Sync failed", error)
                stateFlow.value = SyncState.Failed(messageFor(error), retryable = true)
            }
    }

    private fun messageFor(error: Throwable): String {
        val text = error.message ?: ""
        return when {
            text.contains("DEVELOPER_ERROR", ignoreCase = true) ||
                text.contains("10:", ignoreCase = true) ||
                text.contains("28444", ignoreCase = true) -> "cloud"
            text.contains("network", ignoreCase = true) ||
                text.contains("Unable to resolve host", ignoreCase = true) -> "network"
            else -> "generic"
        }
    }
}

/**
 * Drive REST against the app data folder. One document per account, named after
 * the account id, so libraries cannot cross accounts.
 */
internal class DriveLibraryRemoteSource(
    private val accessToken: String,
    accountId: String,
) : LibraryRemoteSource {

    private val fileName = "mochi-music-library-$accountId.json"

    override suspend fun pull(): LibrarySnapshot = withContext(Dispatchers.IO) {
        val id = findFileId() ?: return@withContext LibrarySnapshot()
        val body = request("GET", "https://www.googleapis.com/drive/v3/files/$id?alt=media", null)
            ?: return@withContext LibrarySnapshot()
        parse(body)
    }

    override suspend fun push(snapshot: LibrarySnapshot) = withContext(Dispatchers.IO) {
        val payload = encode(snapshot).toString()
        val existing = findFileId()
        if (existing == null) {
            val meta = JSONObject()
                .put("name", fileName)
                .put("parents", JSONArray().put("appDataFolder"))
                .toString()
            val created = request(
                "POST",
                "https://www.googleapis.com/drive/v3/files",
                meta,
            ) ?: return@withContext
            val id = JSONObject(created).optString("id")
            if (id.isNotEmpty()) {
                request(
                    "PATCH",
                    "https://www.googleapis.com/upload/drive/v3/files/$id?uploadType=media",
                    payload,
                    contentType = "application/json",
                )
            }
        } else {
            request(
                "PATCH",
                "https://www.googleapis.com/upload/drive/v3/files/$existing?uploadType=media",
                payload,
                contentType = "application/json",
            )
        }
        Unit
    }

    private fun findFileId(): String? {
        val query = java.net.URLEncoder.encode("name='$fileName'", "UTF-8")
        val body = request(
            "GET",
            "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&fields=files(id)&q=$query",
            null,
        ) ?: return null
        val files = JSONObject(body).optJSONArray("files") ?: return null
        if (files.length() == 0) return null
        return files.getJSONObject(0).optString("id").takeIf { it.isNotEmpty() }
    }

    private fun request(
        method: String,
        url: String,
        body: String?,
        contentType: String = "application/json",
    ): String? {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 8_000
            readTimeout = 12_000
            setRequestProperty("Authorization", "Bearer $accessToken")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", contentType)
            }
        }
        if (body != null) {
            connection.outputStream.use { it.write(body.toByteArray()) }
        }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }
        connection.disconnect()
        if (code !in 200..299) {
            throw IllegalStateException("Drive HTTP $code: ${text?.take(200)}")
        }
        return text
    }

    private fun encode(snapshot: LibrarySnapshot): JSONObject = JSONObject()
        .put("liked", JSONArray(snapshot.liked.toList()))
        .put("reposted", JSONArray(snapshot.reposted.toList()))
        .put("artists", JSONArray(snapshot.followedArtists.toList()))
        .put("playlists", JSONArray(snapshot.savedPlaylists.toList()))
        .put("handle", snapshot.handle ?: JSONObject.NULL)
        .put("displayName", snapshot.displayName ?: JSONObject.NULL)

    private fun parse(body: String): LibrarySnapshot {
        val json = JSONObject(body)
        return LibrarySnapshot(
            liked = json.optJSONArray("liked").toStringSet(),
            reposted = json.optJSONArray("reposted").toStringSet(),
            followedArtists = json.optJSONArray("artists").toStringSet(),
            savedPlaylists = json.optJSONArray("playlists").toStringSet(),
            handle = json.optString("handle").takeIf { it.isNotBlank() && it != "null" },
            displayName = json.optString("displayName").takeIf { it.isNotBlank() && it != "null" },
        )
    }

    private fun JSONArray?.toStringSet(): Set<String> {
        if (this == null) return emptySet()
        val out = mutableSetOf<String>()
        for (i in 0 until length()) out += optString(i)
        return out
    }
}

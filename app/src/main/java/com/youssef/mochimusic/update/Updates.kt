package com.youssef.mochimusic.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal data class UpdateInfo(val versionName: String, val apkUrl: String)

/** Why a download failed. Each one gets its own line in the banner. */
internal enum class UpdateError { Http, Unreachable, Timeout, Corrupt, Unknown }

internal sealed interface UpdateDownload {
    data class Done(val file: File) : UpdateDownload
    data class Failed(val reason: UpdateError, val detail: String) : UpdateDownload
}

/**
 * In-app update from GitHub Releases: compares the newest release tag with the
 * installed versionName and downloads the APK asset. The repo is public, so no token is
 * involved anywhere.
 *
 * Two rules this follows, because the previous version broke both: a failure is always
 * reported, never swallowed, and a download is only accepted when the bytes on disk are
 * actually a package. The old code trusted `instanceFollowRedirects` across hosts and
 * treated any bytes as success, so an HTML error page could be "installed" and nothing
 * happened on screen.
 */
internal object Updates {

    private const val REPO = "f0uri/mochi-music"
    private const val MIN_APK_BYTES = 1_000_000L
    private const val MAX_REDIRECTS = 5

    const val RELEASE_PAGE = "https://github.com/$REPO/releases/latest"

    suspend fun check(current: String): UpdateInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = URL("https://api.github.com/repos/$REPO/releases/latest")
                .openConnection() as HttpURLConnection
            conn.connectTimeout = 4000
            conn.readTimeout = 4000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val json = JSONObject(body)
            val tag = json.optString("tag_name").removePrefix("v")
            val assets = json.optJSONArray("assets") ?: return@runCatching null
            var apk: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val name = asset.optString("name")
                if (name.endsWith(".apk")) {
                    apk = asset.optString("browser_download_url")
                    break
                }
            }
            if (apk == null || tag.isBlank()) return@runCatching null
            if (isNewer(tag, current)) UpdateInfo(tag, apk) else null
        }.getOrNull()
    }

    private fun isNewer(candidate: String, current: String): Boolean {
        val a = candidate.split(".").mapNotNull { it.toIntOrNull() }
        val b = current.split(".").mapNotNull { it.toIntOrNull() }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /**
     * Downloads the asset, following redirects by hand so a cross-host hop keeps the request
     * headers, and validates the result before calling it a success. Progress is reported as
     * bytes read and the total when the server sends one.
     */
    suspend fun download(
        context: Context,
        url: String,
        version: String,
        onProgress: (bytes: Long, total: Long) -> Unit = { _, _ -> },
    ): UpdateDownload = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val out = File(dir, "mochi-music-$version.apk")
        try {
            var target = URL(url)
            var hops = 0
            var response: HttpURLConnection
            while (true) {
                val conn = target.openConnection() as HttpURLConnection
                conn.connectTimeout = 10_000
                conn.readTimeout = 30_000
                conn.instanceFollowRedirects = false
                conn.setRequestProperty("Accept", "application/octet-stream")
                conn.setRequestProperty("User-Agent", "MochiMusic")
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank() || hops >= MAX_REDIRECTS) {
                        return@withContext UpdateDownload.Failed(
                            UpdateError.Http,
                            if (location.isNullOrBlank()) "HTTP $code with no redirect target" else "HTTP $code, more than $MAX_REDIRECTS redirects",
                        )
                    }
                    target = URL(target, location)
                    hops++
                    continue
                }
                if (code !in 200..299) {
                    conn.disconnect()
                    return@withContext UpdateDownload.Failed(UpdateError.Http, "HTTP $code")
                }
                response = conn
                break
            }

            val total = response.contentLengthLong
            response.inputStream.use { input ->
                out.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var read = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        read += n
                        onProgress(read, total)
                    }
                }
            }
            response.disconnect()

            if (out.length() < MIN_APK_BYTES) {
                val size = out.length()
                out.delete()
                return@withContext UpdateDownload.Failed(UpdateError.Corrupt, "only $size bytes")
            }
            val head = ByteArray(4)
            val got = out.inputStream().use { it.read(head) }
            val isPackage = got == 4 &&
                head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte() &&
                head[2] == 3.toByte() && head[3] == 4.toByte()
            if (!isPackage) {
                out.delete()
                return@withContext UpdateDownload.Failed(UpdateError.Corrupt, "not a package")
            }
            UpdateDownload.Done(out)
        } catch (e: SocketTimeoutException) {
            out.delete()
            UpdateDownload.Failed(UpdateError.Timeout, e.message ?: "timeout")
        } catch (e: IOException) {
            out.delete()
            UpdateDownload.Failed(UpdateError.Unreachable, e.message ?: e::class.java.simpleName)
        } catch (e: Throwable) {
            out.delete()
            UpdateDownload.Failed(UpdateError.Unknown, e::class.java.simpleName + ": " + (e.message ?: ""))
        }
    }

    fun install(context: Context, apk: File) {
        runCatching {
            val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    /** The way out when a download will not work: the release page in a browser. */
    fun openReleasePage(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(RELEASE_PAGE))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}

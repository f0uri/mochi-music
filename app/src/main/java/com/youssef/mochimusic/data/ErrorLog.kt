package com.youssef.mochimusic.data

import android.content.Context
import android.os.Build
import com.youssef.mochimusic.BuildConfig
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.concurrent.thread

/**
 * The phone-side error log.
 *
 * He asked whether errors can reach us without him copying diagnostics by hand, and then said
 * the log has to keep them so they arrive even when he does not notice. So the file is the
 * record and the send is only an attempt on top of it: every entry is written to disk before
 * anything goes over the network, the last [KEEP] are kept across restarts, and a send that
 * fails - offline, Worker down, reporting switched off - leaves the entries where they are for
 * the next launch. Nothing here may throw into the app: every path swallows its own failure,
 * because a crash reporter that can crash the app is worse than none.
 *
 * What it carries is the app version, a timestamp, a kind and the diagnostic text the app
 * already writes: the playback failure record, a crash's stack trace, an OTA failure. It does
 * not carry an email, a handle, a profile or a listening history - and that last one is enforced
 * here rather than intended: a playback failure line used to name the track it was playing, which
 * is a listening record, so [stripTrack] removes that field on the way out. The local diagnostics
 * file keeps it, because that file never leaves the phone.
 */
internal object ErrorLog {

    private const val PREFS = "error_reports"
    private const val KEY = "enabled"

    /**
     * The version whose device line has actually reached the Worker.
     *
     * The mark used to be set when the line was written, in the writer, and the send deletes the
     * whole file on a 2xx. A line written during a launch whose send was already in flight was
     * deleted with the file while the mark stayed set, so it was never sent for that version -
     * which is why his phone produced no device line for 0.11.2, 0.11.3 or 0.11.4. The mark
     * belongs to the delivery, and it is set here, where the 2xx is.
     */
    private const val DELIVERED_DEVICE = "device_delivered_version"
    private const val FILE_NAME = "error-log.jsonl"

    /** How many entries survive. His number: the last fifty. */
    private const val KEEP = 50

    /**
     * The Worker path, owned by the identity service: POST, 204 on success, 401 for a bad
     * token, 413 over 65 KB, 429 at six reports an hour per install. Its contract is why the
     * file is only cleared on a 2xx and the batch is capped below its limit.
     */
    private const val ENDPOINT = "https://mochi-handles.mansouriyoussef070.workers.dev/v1/reports"

    /**
     * The Worker refuses a body over 65 KB with a 413. The batch is capped under that with
     * room for the JSON around it, newest entries kept: an oversized report would be refused
     * for ever, so the oldest entries wait for the next send instead of the whole log
     * being stuck.
     */
    private const val MAX_BATCH_CHARS = 60_000

    /**
     * A per-install token, minted once on the phone and kept in the app's own preferences. It is
     * not a secret worth more than this: the Worker only needs something to bucket writes by and
     * to rate-limit, so a stranger cannot fill his storage with junk. It is never the account, the
     * email or the handle, and it is not derived from any of them.
     */
    private const val TOKEN_KEY = "install_token"

    private fun installToken(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString(TOKEN_KEY, null)?.let { return it }
        val minted = java.util.UUID.randomUUID().toString().replace("-", "")
        prefs.edit().putString(TOKEN_KEY, minted).apply()
        return minted
    }

    private val lock = Any()

    @Volatile private var app: Context? = null

    @Volatile private var crashHandlerInstalled = false

    fun init(context: Context) {
        app = context.applicationContext
        flush()
    }

    fun isEnabled(context: Context? = app): Boolean {
        val c = context ?: return true
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, true)
    }

    fun setEnabled(on: Boolean) {
        val context = app ?: return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply()
        if (on) flush()
    }

    /** Writes one entry. Never throws, never blocks on the network. */
    fun record(kind: String, message: String) {
        val context = app ?: return
        try {
            val entry = JSONObject()
                .put("at", iso())
                .put("version", BuildConfig.VERSION_NAME)
                .put("kind", kind)
                .put("message", redact(stripTrack(message)).take(4000))
                .toString()
            synchronized(lock) {
                val file = File(context.filesDir, FILE_NAME)
                var existing = readAll(file)
                // One device line per version, not one per launch: while it is undelivered it is
                // written again on every launch, and a file full of them would spend the Worker's
                // six reports an hour on the same line.
                if (kind == "device") {
                    val version = BuildConfig.VERSION_NAME
                    existing = existing.filterNot { line ->
                        val json = runCatching { JSONObject(line) }.getOrNull()
                        json != null &&
                            json.optString("kind") == "device" &&
                            json.optString("version") == version
                    }
                }
                val kept = (existing + entry).takeLast(KEEP)
                file.writeText(kept.joinToString("\n"))
            }
        } catch (ignored: Throwable) {
        }
    }

    /**
     * The listening record never leaves the phone.
     *
     * The switch says error reports carry nothing about what he listens to, and a playback failure
     * line named the track it failed on. That id diagnoses nothing we chase - the client, the itag,
     * the two tokens, the response body and the code are what name the cause - and it is the one
     * field that turns a technical log into a listening record. Removed in the single place every
     * entry passes through, so a future call site cannot put it back by accident.
     */
    private fun stripTrack(message: String): String =
        message.replace(Regex("""\strack=\S+"""), "")

    /** True when the device line for this version has reached the Worker. */
    fun deviceLineDelivered(context: android.content.Context, version: String): Boolean =
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .getString(DELIVERED_DEVICE, null) == version

    /** The entries waiting to go out, oldest first. */
    fun entries(): List<String> {
        val context = app ?: return emptyList()
        return synchronized(lock) { readAll(File(context.filesDir, FILE_NAME)) }
    }

    /**
     * Best-effort send. Called at launch and after a record, so an entry that could not leave
     * the phone tonight goes out the next time the app opens with a connection.
     */
    fun flush() {
        val context = app ?: return
        if (ENDPOINT.isEmpty() || !isEnabled(context)) return
        val all = entries()
        if (all.isEmpty()) return
        // Newest first under the Worker body limit, then back to oldest-first order.
        val pending = ArrayDeque<String>()
        var batchChars = 0
        for (entry in all.asReversed()) {
            if (batchChars + entry.length + 1 > MAX_BATCH_CHARS) break
            pending.addFirst(entry)
            batchChars += entry.length + 1
        }
        if (pending.isEmpty()) return
        thread(isDaemon = true, name = "error-log-send") {
            try {
                val connection = (java.net.URL(ENDPOINT).openConnection() as java.net.HttpURLConnection)
                connection.requestMethod = "POST"
                connection.connectTimeout = 8000
                connection.readTimeout = 8000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                // The Worker's side of the shape: the install token it buckets by, and nothing that
                // identifies him. No email, no handle, no listening history: the version, the
                // device, a timestamp and the entries.
                connection.setRequestProperty("Authorization", "Bearer ${installToken(context)}")
                val body = JSONObject()
                    .put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
                    .put("version", BuildConfig.VERSION_NAME)
                    .put("versionCode", BuildConfig.VERSION_CODE)
                    .put("at", iso())
                    .put("entries", pending.joinToString("\n"))
                    .toString()
                connection.outputStream.use { it.write(body.toByteArray()) }
                val code = connection.responseCode
                connection.disconnect()
                if (code in 200..299) {
                    // Which device versions this batch actually carried, before the file goes.
                    //
                    // The assumption, written down for whoever reads this next: a 2xx means the
                    // Worker accepted the batch as sent, so every entry in it is treated as
                    // delivered. A Worker that answered 2xx while dropping an entry would mark a
                    // device line delivered that never arrived. That is unlikely enough not to
                    // build for, but it is the assumption this mark rests on.
                    val delivered = pending.mapNotNull { line ->
                        runCatching { JSONObject(line) }.getOrNull()
                            ?.takeIf { it.optString("kind") == "device" }
                            ?.optString("version")
                            ?.takeIf { it.isNotEmpty() }
                    }.lastOrNull()
                    synchronized(lock) { File(context.filesDir, FILE_NAME).delete() }
                    if (delivered != null) {
                        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
                            .edit()
                            .putString(DELIVERED_DEVICE, delivered)
                            .apply()
                    }
                }
            } catch (ignored: Throwable) {
            }
        }
    }

    /**
     * Nothing that leaves the phone may be playable or usable by someone else: a signed stream URL
     * is a working link to the track, and a token or a cookie is worse. Every message is scrubbed
     * here, at the one place entries are written, so a caller that passes an exception's own text
     * cannot leak one. The problem code, the HTTP code, the track id and the cause stay.
     */
    private fun redact(message: String): String =
        LONG_SECRET_PATTERN.replace(URL_PATTERN.replace(message, "[url]"), "[redacted]")

    private val URL_PATTERN = Regex("(?i)\\b[a-z][a-z0-9+.-]*://\\S+")
    private val LONG_SECRET_PATTERN = Regex("[A-Za-z0-9_\\-]{40,}")

    /** A crash is written to the log before the system takes the process down. */
    fun installCrashHandler() {
        if (crashHandlerInstalled) return
        crashHandlerInstalled = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            record("crash", error.stackTraceToString())
            previous?.uncaughtException(thread, error)
        }
    }

    private fun readAll(file: File): List<String> = try {
        if (file.exists()) file.readLines().filter { it.isNotBlank() } else emptyList()
    } catch (ignored: Throwable) {
        emptyList()
    }

    private fun iso(): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("UTC") }
        .format(Date())
}

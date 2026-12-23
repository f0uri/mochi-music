package com.youssef.mochimusic.data

import android.content.Context
import com.youssef.mochimusic.Track
import org.json.JSONArray
import org.json.JSONObject

/**
 * What he actually listened to, newest first.
 *
 * The Library is this record and nothing else, so it has to be written by playback rather than
 * by a like: liking and listening are different things. Each entry keeps the artist and the
 * album alongside the id, so For You can read the same file later instead of a second one being
 * written for it. The list is capped: it is a record of recent listening, not an archive.
 */
internal object PlayLog {

    private const val PREFS = "play_log"
    private const val KEY = "entries"
    private const val CAP = 200

    fun record(context: Context, track: Track) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val entries = read(prefs.getString(KEY, null))
        val entry = JSONObject()
            .put("id", track.id)
            .put("title", track.title)
            .put("artist", track.artist)
            .put("album", track.album)
            .put("seed", track.artSeed)
            .put("art", track.artUrl)
            .put("at", System.currentTimeMillis())
        val next = JSONArray()
        next.put(entry)
        for (i in 0 until entries.length()) {
            val item = entries.optJSONObject(i) ?: continue
            // The same song played again moves to the top instead of appearing twice in a row.
            if (item.optString("id") != track.id) next.put(item)
        }
        val trimmed = JSONArray()
        for (i in 0 until minOf(next.length(), CAP)) trimmed.put(next.get(i))
        prefs.edit().putString(KEY, trimmed.toString()).apply()
    }

    /** Newest first, one entry per song. */
    fun recent(context: Context): List<Track> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val entries = read(prefs.getString(KEY, null))
        return (0 until entries.length()).mapNotNull { i ->
            val item = entries.optJSONObject(i) ?: return@mapNotNull null
            val id = item.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Track(
                id = id,
                title = item.optString("title"),
                artist = item.optString("artist"),
                album = item.optString("album"),
                durationMs = 0L,
                artSeed = item.optInt("seed"),
                artUrl = item.optString("art").takeIf { it.isNotBlank() && it != "null" },
            )
        }
    }

    private fun read(raw: String?): JSONArray =
        if (raw.isNullOrBlank()) JSONArray() else runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
}

/** Removes the record. Signing out is meant to leave nothing of the last account behind. */
internal fun clearPlayLog(context: Context) {
    context.applicationContext.getSharedPreferences("play_log", Context.MODE_PRIVATE)
        .edit().clear().apply()
}

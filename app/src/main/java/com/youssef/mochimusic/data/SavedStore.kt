package com.youssef.mochimusic.data

import android.content.Context
import com.youssef.mochimusic.Track
import org.json.JSONArray
import org.json.JSONObject

/**
 * The saved list behind the profile's second tab.
 *
 * Saved is not liked: a like is a verdict on a song, a save is a note to come back to it, so the
 * two live in separate files and the profile draws them in separate tabs. Each entry keeps the
 * whole track, not just an id, so the tab can draw its grid without a catalog read.
 */
internal object SavedStore {

    private const val PREFS = "saved"
    private const val KEY = "entries"
    private const val CAP = 500

    fun saved(context: Context): List<Track> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return parse(prefs.getString(KEY, null))
    }

    fun ids(context: Context): Set<String> = saved(context).map { it.id }.toSet()

    /** Saves the track, or takes it out when it is already in. Returns the list afterwards. */
    fun toggle(context: Context, track: Track): List<Track> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = parse(prefs.getString(KEY, null))
        val next = if (current.any { it.id == track.id }) {
            current.filterNot { it.id == track.id }
        } else {
            (listOf(track) + current).take(CAP)
        }
        prefs.edit().putString(KEY, write(next)).apply()
        return next
    }

    private fun parse(raw: String?): List<Track> {
        if (raw.isNullOrBlank()) return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrElse { return emptyList() }
        return (0 until array.length()).mapNotNull { i ->
            val item = array.optJSONObject(i) ?: return@mapNotNull null
            val id = item.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Track(
                id = id,
                title = item.optString("title"),
                artist = item.optString("artist"),
                album = item.optString("album"),
                durationMs = item.optLong("duration", 0L),
                artSeed = item.optInt("seed"),
                artUrl = item.optString("art").takeIf { it.isNotBlank() && it != "null" },
            )
        }
    }

    private fun write(tracks: List<Track>): String {
        val array = JSONArray()
        tracks.forEach { track ->
            array.put(
                JSONObject()
                    .put("id", track.id)
                    .put("title", track.title)
                    .put("artist", track.artist)
                    .put("album", track.album)
                    .put("duration", track.durationMs)
                    .put("seed", track.artSeed)
                    .put("art", track.artUrl),
            )
        }
        return array.toString()
    }
}

package com.youssef.mochimusic.audio

/**
 * What the player was doing when a playback died.
 *
 * He reports that a song plays for a while and then cuts, every time, at a different point. That
 * is not a fixed expiry, and nothing here guesses at a cause: it records the variable parts so
 * the next report is evidence. Several failures are kept, not just the last one, because he will
 * play three songs and hit the cut three times.
 */
internal object PlaybackDiagnostics {

    private const val KEEP = 5

    private val records = ArrayDeque<String>()

    @Synchronized
    fun record(entry: String) {
        records.addFirst(entry)
        while (records.size > KEEP) records.removeLast()
    }

    /** Newest first, as one block of text he can copy in a single tap. */
    @Synchronized
    fun text(): String =
        if (records.isEmpty()) "no playback failures recorded" else records.joinToString("\n\n")

    @Synchronized
    fun clear() = records.clear()
}

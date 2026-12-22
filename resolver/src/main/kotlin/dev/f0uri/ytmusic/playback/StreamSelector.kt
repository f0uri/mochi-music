package dev.f0uri.ytmusic.playback

import dev.f0uri.ytmusic.model.StreamPolicy

/** One audio-only stream, from either source (NewPipe or the raw InnerTube fallback). */
data class AudioCandidate(
    val itag: Int,
    val mimeType: String,
    val bitrateKbps: Int,
    val url: String,
    val hasThrottleParam: Boolean,
    val source: String
) {
    val codec: String
        get() = when {
            mimeType.contains("opus", true) -> "opus"
            mimeType.contains("mp4", true) || mimeType.contains("m4a", true) -> "aac"
            mimeType.contains("webm", true) -> "opus"
            mimeType.contains("mpeg", true) -> "mp3"
            else -> "unknown"
        }
}

/**
 * YouTube offers these audio itags. Verified live on 2026-12-22: 139, 140, 249, 250, 251
 * were all returned with direct, unencrypted URLs by the VISIONOS client.
 *
 *  139  AAC  48 kbps   - data saver, works everywhere
 *  140  AAC 128 kbps   - the compatibility default
 *  249  Opus 50 kbps   - smallest modern
 *  250  Opus 70 kbps
 *  251  Opus 160 kbps  - best quality per byte
 *
 * Opus needs Android 5.0+ (minSdk 26 is fine) and ExoPlayer decodes it natively.
 */
object StreamSelector {

    private val BALANCED = listOf(251, 140, 250, 249, 139)
    private val DATA_SAVER = listOf(139, 249, 140, 250, 251)

    fun select(candidates: List<AudioCandidate>, policy: StreamPolicy): AudioCandidate? {
        if (candidates.isEmpty()) return null
        val clean = candidates.filter { it.url.isNotBlank() }
        if (clean.isEmpty()) return null

        // A throttled URL (`n` param) plays, but at a few dozen KB/s. Only take one when
        // there is no unthrottled alternative for that itag.
        fun preferred(itag: Int): AudioCandidate? {
            val same = clean.filter { it.itag == itag }
            return same.firstOrNull { !it.hasThrottleParam } ?: same.firstOrNull()
        }

        return when (policy) {
            StreamPolicy.BEST -> clean.maxByOrNull { it.bitrateKbps }
            StreamPolicy.DATA_SAVER -> DATA_SAVER.firstNotNullOfOrNull { preferred(it) }
                ?: clean.minByOrNull { it.bitrateKbps }
            StreamPolicy.BALANCED -> BALANCED.firstNotNullOfOrNull { preferred(it) }
                ?: clean.maxByOrNull { it.bitrateKbps }
        }
    }

    /** The next itag to try when the chosen one fails at playback time. */
    fun fallbackChain(candidates: List<AudioCandidate>, policy: StreamPolicy): List<AudioCandidate> {
        val first = select(candidates, policy) ?: return emptyList()
        val rest = candidates
            .filter { it.url.isNotBlank() && it.itag != first.itag }
            .sortedByDescending { it.bitrateKbps }
        return listOf(first) + rest
    }
}

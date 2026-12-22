package dev.f0uri.ytmusic.model

/** One YouTube video that might be the track we want, with the match score that ranked it. */
data class MatchCandidate(
    val videoId: String,
    val title: String,
    val uploader: String,
    val durationSec: Long,
    val viewCount: Long = 0,
    val thumbnailUrl: String? = null,
    val score: Double = 0.0
)

/** A playable audio stream for one track. */
data class ResolvedAudio(
    val videoId: String,
    val title: String,
    val uploader: String,
    val durationSec: Long,
    val url: String,
    val itag: Int,
    val mimeType: String,
    val bitrateKbps: Int,
    /** "opus" or "aac". */
    val codec: String,
    /** Which path produced it: "newpipe:VISIONOS" or "innertube:ANDROID_VR". */
    val source: String,
    val resolvedAtMs: Long,
    val expiresAtMs: Long,
    /** True when the URL carries YouTube's `n` throttling parameter. */
    val hasThrottleParam: Boolean,
    val matchScore: Double = 1.0,
    val alternates: List<MatchCandidate> = emptyList()
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs >= expiresAtMs
    fun expiresSoon(nowMs: Long = System.currentTimeMillis(), withinMs: Long = 10 * 60 * 1000L): Boolean =
        nowMs + withinMs >= expiresAtMs
}

enum class StreamPolicy {
    /** Smallest usable audio: itag 139 (AAC 48k) or 249 (Opus 50k). */
    DATA_SAVER,
    /** itag 251 (Opus 160k) with 140 (AAC 128k) as the safe fallback. */
    BALANCED,
    /** Highest bitrate offered, whatever the codec. */
    BEST
}

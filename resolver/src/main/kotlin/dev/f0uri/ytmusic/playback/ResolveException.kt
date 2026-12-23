package dev.f0uri.ytmusic.playback

import dev.f0uri.ytmusic.model.MatchCandidate

/**
 * Every failure the resolver can hand the UI, mapped from what YouTube actually returned.
 * The app shows a different message for each of these, so they are not collapsed into one
 * generic error.
 */
sealed class ResolveException(message: String, cause: Throwable? = null) : Exception(message, cause) {

    /** "Sign in to confirm you're not a bot" - IP reputation, not a broken video. */
    class BotGate(val detail: String) : ResolveException(
        "YouTube asked this network to sign in (bot check). Retry later or from another network. $detail"
    )

    /** HTTP 429 from YouTube or Deezer. */
    class RateLimited(val detail: String) : ResolveException("Rate limited: $detail")

    class AgeRestricted(val detail: String) : ResolveException(
        "Age-restricted video; anonymous playback refused. $detail"
    )

    class RegionBlocked(val detail: String) : ResolveException(
        "Not available in this region. $detail"
    )

    class PaidOnly(val detail: String) : ResolveException(
        "Requires a paid YouTube Music subscription. $detail"
    )

    class Unavailable(val detail: String) : ResolveException("Video unavailable. $detail")

    class NoAudioStreams(val detail: String) : ResolveException("No audio-only stream offered. $detail")

    /** The matcher found nothing it trusts. The UI shows [candidates] and lets the user pick. */
    class LowConfidence(val candidates: List<MatchCandidate>) : ResolveException(
        "No YouTube match above the confidence threshold; ${candidates.size} alternatives offered."
    )

    class Network(val detail: String, cause: Throwable? = null) : ResolveException(
        "Network failure: $detail", cause
    )

    /**
     * YouTube answered, and the answer was a refusal: a 400 "Precondition check failed", a 403,
     * a 5xx. The transport worked, so this must never be shown as a connection problem. It was
     * the reason songs said "no connection" on a perfectly good network.
     */
    class Http(val code: Int, val detail: String) : ResolveException("HTTP $code from YouTube: $detail")

    /**
     * Something failed that is neither transport nor a playability verdict. It must not be
     * reported as a connection problem: the phone may be perfectly online.
     */
    class Unknown(val detail: String, cause: Throwable? = null) : ResolveException(
        "Unexpected resolver failure: $detail", cause
    )
}

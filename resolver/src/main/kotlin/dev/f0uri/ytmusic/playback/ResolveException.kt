package dev.f0uri.ytmusic.playback

import dev.f0uri.ytmusic.model.MatchCandidate

/**
 * One client's answer, kept instead of swallowed.
 *
 * The resolver asks several clients in turn and used to keep only the first failure, so a refusal
 * that never produced a URL reached the phone as one card with nothing written down: no client
 * named, no status, no body, and the app's own line said source=? because no audio had been
 * resolved. This is what makes that record possible - the failure carries the answers.
 */
data class ClientAttempt(
    /** The same label that ends up on [ResolvedAudio.source], so a record names a real client. */
    val label: String,
    /** A short kind, never a sentence: "http 403", "botgate", "no-audio". */
    val status: String,
    /** The client's own words, if it had any. Sanitized where it is written, not here. */
    val detail: String = "",
)

/**
 * Every failure the resolver can hand the UI, mapped from what YouTube actually returned.
 * The app shows a different message for each of these, so they are not collapsed into one
 * generic error.
 */
sealed class ResolveException(message: String, cause: Throwable? = null) : Exception(message, cause) {

    /**
     * Every client that was asked, in the order it was asked, before this failure was raised.
     *
     * Empty for a failure that never reached the client loop. Set once, by the resolver, on the
     * failure it finally throws: the type of the exception stays the same so the app's mapping
     * from type to message is untouched, and the record rides along with it.
     */
    var attempts: List<ClientAttempt> = emptyList()
        internal set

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

/** Attach the answers this failure was built from. Internal: only the resolver sets them. */
internal fun ResolveException.withAttempts(tried: List<ClientAttempt>): ResolveException {
    attempts = tried
    return this
}

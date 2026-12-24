package dev.f0uri.ytmusic.playback

import dev.f0uri.ytmusic.model.MatchCandidate
import dev.f0uri.ytmusic.model.ResolvedAudio
import dev.f0uri.ytmusic.model.StreamPolicy
import dev.f0uri.ytmusic.model.Track

/**
 * What a stream URL answered when it was asked for two bytes. [code] is the HTTP status, or -1
 * when the question could not be asked at all - not a YouTube stream host, or the request
 * itself failed - which is no verdict and must not be treated as a refusal.
 */
data class StreamProbe(val code: Int, val body: String = "")

interface AudioResolver {
    /** Catalog track -> matched YouTube video -> playable audio. Throws [ResolveException]. */
    fun resolveTrack(track: Track, policy: StreamPolicy = StreamPolicy.BALANCED): ResolvedAudio

    /** Already-known video id -> playable audio (search results, shared links). */
    fun resolveVideo(videoId: String, policy: StreamPolicy = StreamPolicy.BALANCED): ResolvedAudio

    /**
     * Drops what is known about this video, so the next resolve mints a new URL instead of
     * handing back the one that just failed. Separate from [refresh] because a caller that is
     * about to resolve anyway must not resolve twice.
     */
    fun invalidate(videoId: String)

    /** Ranked YouTube candidates for a track, so the UI can offer "not this one". */
    fun candidates(track: Track, limit: Int = 8): List<MatchCandidate>

    /** The user picked one of [candidates]; remember it for this track. */
    fun resolveChosen(
        track: Track,
        candidate: MatchCandidate,
        policy: StreamPolicy = StreamPolicy.BALANCED
    ): ResolvedAudio

    /** Drop the cached URL and resolve again. Call on HTTP 403 or 410 from the player. */
    fun refresh(videoId: String, policy: StreamPolicy = StreamPolicy.BALANCED): ResolvedAudio

    /**
     * The client named by [source] handed out a URL the player then refused, so this video must
     * not be resolved through it again: the next attempt asks a different client instead of
     * replaying the same order and rebuilding the same refusal. Default is a no-op so a test
     * double that never resolves anything does not have to know about it.
     */
    fun noteFailure(videoId: String, source: String) {}

    /**
     * Ask the stream URL whether it will serve bytes. Blocking, so it is called off the main
     * thread and never in front of the player: the caller starts the player's preparation and
     * this together, and cancels the preparation if this comes back refused.
     */
    fun probeStream(url: String): StreamProbe = StreamProbe(-1)

}

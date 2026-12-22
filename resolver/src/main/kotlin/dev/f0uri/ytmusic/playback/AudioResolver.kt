package dev.f0uri.ytmusic.playback

import dev.f0uri.ytmusic.model.MatchCandidate
import dev.f0uri.ytmusic.model.ResolvedAudio
import dev.f0uri.ytmusic.model.StreamPolicy
import dev.f0uri.ytmusic.model.Track

interface AudioResolver {
    /** Catalog track -> matched YouTube video -> playable audio. Throws [ResolveException]. */
    fun resolveTrack(track: Track, policy: StreamPolicy = StreamPolicy.BALANCED): ResolvedAudio

    /** Already-known video id -> playable audio (search results, shared links). */
    fun resolveVideo(videoId: String, policy: StreamPolicy = StreamPolicy.BALANCED): ResolvedAudio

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
}

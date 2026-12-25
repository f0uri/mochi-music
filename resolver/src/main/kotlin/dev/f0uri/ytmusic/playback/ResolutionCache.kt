package dev.f0uri.ytmusic.playback

import dev.f0uri.ytmusic.model.ResolvedAudio

/**
 * Resolution is the expensive part (two network round trips plus JS descrambling), so a
 * replayed track must not pay for it again.
 *
 * googlevideo URLs carry an `expire` epoch and are bound to the requesting IP, so entries
 * are dropped a little before they die and the player re-resolves on 403 anyway.
 */
class ResolutionCache(
    private val maxEntries: Int = 256
) {
    private val resolved = object : LinkedHashMap<String, ResolvedAudio>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ResolvedAudio>?) =
            size > maxEntries
    }
    private val trackToVideo = object : LinkedHashMap<String, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) =
            size > maxEntries
    }

    @Synchronized
    fun get(videoId: String, requireToken: Boolean = false): ResolvedAudio? {
        val hit = resolved[videoId] ?: return null
        if (hit.isExpired()) {
            resolved.remove(videoId)
            return null
        }
        // Once a token can be minted, a URL that never carried one is not the same answer: it is
        // the answer from the clients that keep getting refused. Serving it would hide the token
        // path behind a cache hit for the whole life of the URL.
        if (requireToken && !hit.url.contains(POT_PARAM)) return null
        return hit
    }

    private companion object {
        const val POT_PARAM = "pot="
    }

    @Synchronized
    fun put(audio: ResolvedAudio) {
        resolved[audio.videoId] = audio
    }

    @Synchronized
    fun mappedVideo(trackKey: String): String? = trackToVideo[trackKey]

    @Synchronized
    fun mapTrack(trackKey: String, videoId: String) {
        trackToVideo[trackKey] = videoId
    }

    @Synchronized
    fun invalidate(videoId: String) {
        resolved.remove(videoId)
    }

    @Synchronized
    fun clear() {
        resolved.clear()
        trackToVideo.clear()
    }
}

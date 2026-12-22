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
    fun get(videoId: String): ResolvedAudio? {
        val hit = resolved[videoId] ?: return null
        if (hit.isExpired()) {
            resolved.remove(videoId)
            return null
        }
        return hit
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

package dev.f0uri.ytmusic.playback

import dev.f0uri.ytmusic.model.MatchCandidate
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

/**
 * Browse side of YouTube: a playlist or album page turned into a flat track list.
 *
 * The app's shelves come from Deezer (albums, artist top tracks). This exists for the two
 * cases Deezer cannot answer: a playlist the user pasted in, and a YouTube Music album page
 * whose id is an `OLAK5uy_…` playlist id.
 *
 * Verified 2026-12-22: the `browse?browseId=VL<playlistId>` endpoint returned 8+ track ids for
 * a public playlist, and NewPipe's PlaylistInfo reads the same data through this path.
 */
class YouTubeBrowse {

    data class PlaylistPage(
        val title: String,
        val uploader: String,
        val tracks: List<MatchCandidate>
    )

    /**
     * @param url a `youtube.com/playlist?list=…` URL, or any URL NewPipe can resolve to a playlist.
     * @param maxTracks stop after this many tracks; pages are fetched until reached or exhausted.
     */
    fun playlist(url: String, maxTracks: Int = 200): PlaylistPage {
        val info = PlaylistInfo.getInfo(ServiceList.YouTube, url)
        val tracks = ArrayList<MatchCandidate>()
        info.relatedItems.forEach { item ->
            if (tracks.size >= maxTracks) return@forEach
            item.toCandidate()?.let { tracks.add(it) }
        }

        var cursor = info.nextPage
        while (cursor != null && tracks.size < maxTracks) {
            val more = PlaylistInfo.getMoreItems(ServiceList.YouTube, url, cursor)
            more.items.forEach { item ->
                if (tracks.size >= maxTracks) return@forEach
                item.toCandidate()?.let { tracks.add(it) }
            }
            cursor = more.nextPage
        }

        return PlaylistPage(
            title = info.name.orEmpty(),
            uploader = info.uploaderName.orEmpty(),
            tracks = tracks
        )
    }

    private fun StreamInfoItem.toCandidate(): MatchCandidate? {
        val id = VIDEO_ID.find(url)?.groupValues?.get(1) ?: return null
        return MatchCandidate(
            videoId = id,
            title = name.orEmpty(),
            uploader = uploaderName.orEmpty(),
            durationSec = duration,
            viewCount = viewCount,
            thumbnailUrl = thumbnails.firstOrNull()?.url
        )
    }

    companion object {
        private val VIDEO_ID = Regex("(?:v=|youtu\\.be/|/shorts/|/embed/)([A-Za-z0-9_-]{11})")
    }
}

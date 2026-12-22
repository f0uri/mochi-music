package dev.f0uri.ytmusic.model

/** A track as the catalog layer knows it (Deezer). Playback is a separate concern. */
data class Track(
    val id: String,
    val title: String,
    val artistName: String,
    val artistId: String? = null,
    val albumTitle: String? = null,
    val albumId: String? = null,
    val artworkUrl: String? = null,
    val durationSec: Int = 0,
    val isrc: String? = null,
    /** Deezer's 30 s, 128 kbps MP3. Preview only. Never a playback source. */
    val previewUrl: String? = null,
    val explicit: Boolean = false
)

data class Album(
    val id: String,
    val title: String,
    val artistName: String,
    val artistId: String? = null,
    val artworkUrl: String? = null,
    val trackCount: Int = 0,
    val releaseDate: String? = null
)

data class Artist(
    val id: String,
    val name: String,
    val pictureUrl: String? = null,
    val albumCount: Int = 0,
    val fanCount: Long = 0
)

data class AlbumDetail(val album: Album, val tracks: List<Track>)

data class ArtistDetail(
    val artist: Artist,
    val topTracks: List<Track>,
    val albums: List<Album>
)

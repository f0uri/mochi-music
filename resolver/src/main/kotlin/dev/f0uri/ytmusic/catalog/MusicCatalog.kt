package dev.f0uri.ytmusic.catalog

import dev.f0uri.ytmusic.model.Album
import dev.f0uri.ytmusic.model.AlbumDetail
import dev.f0uri.ytmusic.model.Artist
import dev.f0uri.ytmusic.model.Track

/**
 * Metadata layer. Deliberately has no playback method: the catalog never decides
 * what you hear, it only decides what you see.
 */
interface MusicCatalog {
    fun searchTracks(query: String, limit: Int = 30): List<Track>
    fun searchAlbums(query: String, limit: Int = 20): List<Album>
    fun searchArtists(query: String, limit: Int = 20): List<Artist>
    fun album(albumId: String): AlbumDetail
    fun artist(artistId: String): Artist
    fun artistTopTracks(artistId: String, limit: Int = 30): List<Track>
    fun artistAlbums(artistId: String, limit: Int = 30): List<Album>
    fun track(trackId: String): Track
}

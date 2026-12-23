package dev.f0uri.ytmusic.catalog

import dev.f0uri.ytmusic.model.Album
import dev.f0uri.ytmusic.model.AlbumDetail
import dev.f0uri.ytmusic.model.Artist
import dev.f0uri.ytmusic.model.Track
import dev.f0uri.ytmusic.net.Http
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Deezer's public API: no key, no OAuth, no CORS header (irrelevant for a native client).
 *
 * What it gives: tracks, albums, artists, 1000x1000 artwork (cover_xl), duration, ISRC,
 * release dates and a 30 s 128 kbps MP3 preview per track.
 *
 * What it does not give: full-length audio. The preview is the only media Deezer hands out,
 * so playback lives in the playback layer (YouTube) and never here.
 */
class DeezerCatalog(
    private val http: Http,
    private val baseUrl: String = "https://api.deezer.com",
    private val limiter: RateLimiter = RateLimiter()
) : MusicCatalog {

    override fun searchTracks(query: String, limit: Int): List<Track> {
        val json = getJson("/search?q=${enc(query)}&limit=$limit")
        return json.optJSONArray("data").mapTracks(::parseTrack)
    }

    override fun searchAlbums(query: String, limit: Int): List<Album> =
        searchAlbums(query, limit, index = 0)

    /**
     * The same search, one page further in. Home's feed is endless, and the only honest way to
     * keep it going is to ask the catalog for albums it has not already shown: the index is
     * Deezer's own paging, so page two is the next twenty-four results and not a repeat.
     */
    fun searchAlbums(query: String, limit: Int, index: Int): List<Album> {
        val json = getJson("/search/album?q=${enc(query)}&limit=$limit&index=$index")
        return json.optJSONArray("data").mapAlbums(::parseAlbum)
    }

    override fun searchArtists(query: String, limit: Int): List<Artist> {
        val json = getJson("/search/artist?q=${enc(query)}&limit=$limit")
        return json.optJSONArray("data").mapArtists(::parseArtist)
    }

    override fun album(albumId: String): AlbumDetail {
        val json = getJson("/album/$albumId")
        val album = parseAlbum(json)
        val tracks = json.optJSONObject("tracks")
            ?.optJSONArray("data")
            .mapTracks { t ->
                parseTrack(t).copy(
                    albumTitle = album.title,
                    albumId = album.id,
                    artworkUrl = album.artworkUrl ?: parseTrack(t).artworkUrl
                )
            }
        return AlbumDetail(album, tracks)
    }

    override fun artist(artistId: String): Artist = parseArtist(getJson("/artist/$artistId"))

    override fun artistTopTracks(artistId: String, limit: Int): List<Track> {
        val json = getJson("/artist/$artistId/top?limit=$limit")
        return json.optJSONArray("data").mapTracks(::parseTrack)
    }

    override fun artistAlbums(artistId: String, limit: Int): List<Album> {
        val json = getJson("/artist/$artistId/albums?limit=$limit")
        return json.optJSONArray("data").mapAlbums(::parseAlbum)
    }

    override fun track(trackId: String): Track = parseTrack(getJson("/track/$trackId"))

    /** Deezer's own charts. Used for the Home shelves so nothing is invented. */
    fun chartAlbums(limit: Int = 24): List<Album> {
        val json = getJson("/chart/0/albums?limit=$limit")
        return json.optJSONArray("data").mapAlbums(::parseAlbum)
    }

    fun chartTracks(limit: Int = 12): List<Track> {
        val json = getJson("/chart/0/tracks?limit=$limit")
        return json.optJSONArray("data").mapTracks(::parseTrack)
    }

    /** Deezer's editorial new releases. */
    fun editorialReleases(limit: Int = 12): List<Album> {
        val json = getJson("/editorial/0/releases?limit=$limit")
        return json.optJSONArray("data").mapAlbums(::parseAlbum)
    }

    // ---------------------------------------------------------------- internals

    private fun getJson(path: String): JSONObject {
        limiter.acquire()
        val res = http.get(baseUrl + path)
        if (res.code == 429) throw IllegalStateException("Deezer rate limited (HTTP 429)")
        if (res.code !in 200..299) throw IllegalStateException("Deezer HTTP ${res.code} for $path")
        val json = JSONObject(res.body)
        val error = json.optJSONObject("error")
        if (error != null) {
            val code = error.optInt("code", -1)
            throw IllegalStateException("Deezer error $code: ${error.optString("message")}")
        }
        return json
    }

    private fun parseTrack(o: JSONObject): Track {
        val artist = o.optJSONObject("artist")
        val album = o.optJSONObject("album")
        return Track(
            id = o.optString("id"),
            title = o.optString("title"),
            artistName = artist?.optString("name").orEmpty()
                .ifBlank {
                    // Some payloads leave the artist object thin; contributors always names one.
                    o.optJSONArray("contributors")?.optJSONObject(0)?.optString("name").orEmpty()
                },
            artistId = artist?.optString("id")?.takeIf { it.isNotEmpty() },
            albumTitle = album?.optString("title")?.takeIf { it.isNotEmpty() },
            albumId = album?.optString("id")?.takeIf { it.isNotEmpty() },
            artworkUrl = album?.let { art(it) },
            durationSec = o.optInt("duration", 0),
            isrc = o.optString("isrc").takeIf { it.isNotEmpty() },
            previewUrl = o.optString("preview").takeIf { it.isNotEmpty() },
            explicit = o.optBoolean("explicit_lyrics", false)
        )
    }

    private fun parseAlbum(o: JSONObject): Album {
        val artist = o.optJSONObject("artist")
        return Album(
            id = o.optString("id"),
            title = o.optString("title"),
            artistName = artist?.optString("name").orEmpty()
                .ifBlank {
                    // Some payloads leave the artist object thin; contributors always names one.
                    o.optJSONArray("contributors")?.optJSONObject(0)?.optString("name").orEmpty()
                },
            artistId = artist?.optString("id")?.takeIf { it.isNotEmpty() },
            artworkUrl = art(o),
            trackCount = o.optInt("nb_tracks", 0),
            releaseDate = o.optString("release_date").takeIf { it.isNotEmpty() }
        )
    }

    private fun parseArtist(o: JSONObject): Artist = Artist(
        id = o.optString("id"),
        name = o.optString("name"),
        pictureUrl = o.optString("picture_xl").takeIf { it.isNotEmpty() }
            ?: o.optString("picture_big").takeIf { it.isNotEmpty() },
        albumCount = o.optInt("nb_album", 0),
        fanCount = o.optLong("nb_fan", 0)
    )

    /** Prefer the 1000x1000 asset; the app renders poster cards, so never settle for 56x56. */
    private fun art(o: JSONObject): String? =
        o.optString("cover_xl").takeIf { it.isNotEmpty() }
            ?: o.optString("cover_big").takeIf { it.isNotEmpty() }
            ?: o.optString("picture_xl").takeIf { it.isNotEmpty() }

    /** Deezer treats a literal '+' as part of the term, so spaces must be %20. */
    private fun enc(s: String): String =
        URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    private fun JSONArray?.mapTracks(f: (JSONObject) -> Track): List<Track> {
        if (this == null) return emptyList()
        val out = ArrayList<Track>(length())
        for (i in 0 until length()) optJSONObject(i)?.let { out.add(f(it)) }
        return out
    }

    private fun JSONArray?.mapAlbums(f: (JSONObject) -> Album): List<Album> {
        if (this == null) return emptyList()
        val out = ArrayList<Album>(length())
        for (i in 0 until length()) optJSONObject(i)?.let { out.add(f(it)) }
        return out
    }

    private fun JSONArray?.mapArtists(f: (JSONObject) -> Artist): List<Artist> {
        if (this == null) return emptyList()
        val out = ArrayList<Artist>(length())
        for (i in 0 until length()) optJSONObject(i)?.let { out.add(f(it)) }
        return out
    }
}

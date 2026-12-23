package com.youssef.mochimusic.data

import com.youssef.mochimusic.AlbumUi
import com.youssef.mochimusic.ArtistUi
import com.youssef.mochimusic.CatalogMap
import com.youssef.mochimusic.PlaylistUi
import com.youssef.mochimusic.Track
import dev.f0uri.ytmusic.catalog.DeezerCatalog
import dev.f0uri.ytmusic.model.Album
import dev.f0uri.ytmusic.net.UrlConnectionHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal sealed interface Loadable<out T> {
    data object Loading : Loadable<Nothing>
    data class Ready<T>(val value: T) : Loadable<T>
    data class Failed(val retryable: Boolean) : Loadable<Nothing>
}

/**
 * A Loadable carried through a pure transform: a screen that is loading or has failed stays
 * loading or failed, and a value that has arrived is transformed. Used where a screen's source
 * is a slice of a bigger read, so the slice keeps the state of the read it came from instead of
 * being flattened to an empty list.
 */
internal fun <T, R> Loadable<T>.map(transform: (T) -> R): Loadable<R> = when (this) {
    is Loadable.Loading -> Loadable.Loading
    is Loadable.Ready -> Loadable.Ready(transform(value))
    is Loadable.Failed -> Loadable.Failed(retryable)
}

internal data class HomeData(
    val shortcuts: List<Track>,
    val madeForYou: List<AlbumUi>,
    val topMixes: List<AlbumUi>,
    val newReleases: List<AlbumUi>,
)

internal data class SearchData(
    val tracks: List<Track>,
    val albums: List<AlbumUi>,
    val artists: List<ArtistUi>,
)

internal data class ArtistPageData(
    val topTracks: List<Track> = emptyList(),
    val albums: List<AlbumUi> = emptyList(),
)

/** Everything the album page draws, from the catalog's own album record. */
internal data class AlbumPageData(
    val title: String = "",
    val artist: String = "",
    val year: String = "",
    val artSeed: Int = 0,
    val artUrl: String? = null,
    val tracks: List<Track> = emptyList(),
)

/** A browse genre's page: the catalog's answer to that genre's own query. */
internal data class GenrePageData(
    val tracks: List<Track> = emptyList(),
    val albums: List<AlbumUi> = emptyList(),
)

/**
 * Everything the screens read comes from here, and everything here comes from the
 * real catalog. Nothing is invented and there is no demo fallback: if the catalog
 * cannot be reached the screen says so and offers a retry.
 */
internal class MusicRepository {

    private val catalog = DeezerCatalog(UrlConnectionHttp())

    suspend fun home(): HomeData = withContext(Dispatchers.IO) {
        val chartAlbums = catalog.chartAlbums(limit = 24)
        val chartTracks = catalog.chartTracks(limit = 12)
        val releases = catalog.editorialReleases(limit = 12)
        HomeData(
            shortcuts = chartTracks.take(6).map(CatalogMap::track),
            madeForYou = chartAlbums.take(6).map(CatalogMap::album),
            topMixes = chartAlbums.drop(6).take(6).map(CatalogMap::album),
            newReleases = releases.map(CatalogMap::album),
        )
    }

    /**
     * One page of Home that never runs out.
     *
     * The feed pages from what he actually listens to: the names of the artists in his play log
     * first, and the browse categories after those. Each page asks the catalog for the next slice
     * of results for one of those queries, drops anything already on screen, and returns six
     * albums. Nothing here decides that the feed has ended, because the catalog keeps answering;
     * a page that comes back with nothing new moves to the next query instead of stopping.
     */
    suspend fun homePage(page: Int, seeds: List<String>, seen: Set<String>): List<AlbumUi> =
        withContext(Dispatchers.IO) {
            val queries = seeds.map { it.trim() }.filter { it.isNotEmpty() }
                .ifEmpty { com.youssef.mochimusic.BrowseCategories.map { it.query } }
            for (attempt in 0 until queries.size) {
                val query = queries[(page + attempt) % queries.size]
                val round = (page + attempt) / queries.size
                val found = runCatching {
                    catalog.searchAlbums(query, limit = 24, index = round * 12)
                }.getOrDefault(emptyList())
                val fresh = found.map(CatalogMap::album).filter { it.id !in seen }
                if (fresh.size >= 6) return@withContext fresh.take(6)
            }
            emptyList()
        }

    suspend fun search(query: String): SearchData = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext SearchData(emptyList(), emptyList(), emptyList())
        SearchData(
            tracks = catalog.searchTracks(query, limit = 30).map(CatalogMap::track),
            albums = catalog.searchAlbums(query, limit = 12).map(CatalogMap::album),
            artists = catalog.searchArtists(query, limit = 12).map(CatalogMap::artist),
        )
    }

    /**
     * One real cover per browse genre, taken from the catalog for that genre's own query.
     * A genre whose query returns nothing usable simply has no entry, and its tile keeps the
     * drawn treatment rather than showing a photo that is not about that genre.
     */
    suspend fun genreCovers(): Map<String, String> = withContext(Dispatchers.IO) {
        com.youssef.mochimusic.BrowseCategories.mapNotNull { category ->
            runCatching { catalog.searchAlbums(category.query, limit = 1).firstOrNull()?.artworkUrl }
                .getOrNull()
                ?.let { category.query to it }
        }.toMap()
    }

    suspend fun artistPage(artistId: String): ArtistPageData = withContext(Dispatchers.IO) {
        ArtistPageData(
            topTracks = catalog.artistTopTracks(artistId, limit = 10).map(CatalogMap::track),
            albums = catalog.artistAlbums(artistId, limit = 12).map(CatalogMap::album),
        )
    }

    suspend fun albumTracks(albumId: String): List<Track> = withContext(Dispatchers.IO) {
        catalog.album(albumId).tracks.map(CatalogMap::track)
    }

    /**
     * The album page's payload. One catalog read, so the cover, the name, the year and the
     * track list all describe the same album instead of three reads that could disagree.
     */
    suspend fun albumPage(albumId: String): AlbumPageData = withContext(Dispatchers.IO) {
        val detail = catalog.album(albumId)
        AlbumPageData(
            title = detail.album.title,
            artist = detail.album.artistName,
            year = detail.album.releaseDate?.take(4).orEmpty(),
            artSeed = CatalogMap.seed(detail.album.id),
            artUrl = detail.album.artworkUrl,
            tracks = detail.tracks.map(CatalogMap::track),
        )
    }

    /** A genre page is the catalog's answer to the genre's own query, nothing else. */
    suspend fun genrePage(query: String): GenrePageData = withContext(Dispatchers.IO) {
        GenrePageData(
            tracks = catalog.searchTracks(query, limit = 10).map(CatalogMap::track),
            albums = catalog.searchAlbums(query, limit = 12).map(CatalogMap::album),
        )
    }

    suspend fun artistTopTracks(artistName: String): List<Track> = withContext(Dispatchers.IO) {
        val artist = catalog.searchArtists(artistName, limit = 1).firstOrNull()
            ?: return@withContext emptyList()
        catalog.artistTopTracks(artist.id, limit = 30).map(CatalogMap::track)
    }

    suspend fun tracksByIds(ids: List<String>): List<Track> = withContext(Dispatchers.IO) {
        ids.mapNotNull { id -> runCatching { CatalogMap.track(catalog.track(id)) }.getOrNull() }
    }

    /** Resolves a real Deezer track for a search phrase; used before playback. */
    suspend fun firstTrack(query: String): Track? = withContext(Dispatchers.IO) {
        catalog.searchTracks(query, limit = 1).firstOrNull()?.let(CatalogMap::track)
    }
}

/** Convenience for the album row type used by Home and Search. */
internal fun Album.toUi(): AlbumUi = CatalogMap.album(this)

package com.youssef.mochimusic

import androidx.compose.ui.graphics.Color
import dev.f0uri.ytmusic.model.Album
import dev.f0uri.ytmusic.model.Artist
import dev.f0uri.ytmusic.model.Track as CatalogTrack

/**
 * UI models. Everything here is filled from the real catalog (Deezer) at runtime;
 * nothing is invented. [artSeed] only picks the gradient shown while a cover loads
 * or when a cover is missing, so a slot never flashes empty.
 */
internal data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artSeed: Int,
    val artUrl: String? = null,
)

internal data class AlbumUi(
    val id: String,
    val title: String,
    val artist: String,
    val year: String,
    val artSeed: Int,
    val artUrl: String? = null,
)

internal data class PlaylistUi(
    val id: String,
    val title: String,
    val subtitle: String,
    val artSeed: Int,
    val artUrl: String? = null,
)

internal data class ArtistUi(
    val id: String,
    val name: String,
    val pictureUrl: String? = null,
    val artSeed: Int = 0,
)

internal data class Category(
    val nameRes: Int,
    val query: String,
    val artSeed: Int,
    val color: Color,
)

internal object CatalogMap {

    fun seed(text: String): Int = (text.hashCode() and 0x7fffffff) % 97

    fun track(t: CatalogTrack): Track = Track(
        id = t.id,
        title = t.title,
        artist = t.artistName,
        album = t.albumTitle ?: "",
        durationMs = t.durationSec * 1000L,
        artSeed = seed(t.id),
        artUrl = t.artworkUrl,
    )

    fun album(a: Album): AlbumUi = AlbumUi(
        id = a.id,
        title = a.title,
        artist = a.artistName,
        year = a.releaseDate?.take(4) ?: "",
        artSeed = seed(a.id),
        artUrl = a.artworkUrl,
    )

    fun playlist(id: String, title: String, subtitle: String, artUrl: String?): PlaylistUi =
        PlaylistUi(id, title, subtitle, seed(id), artUrl)

    fun artist(a: Artist): ArtistUi = ArtistUi(a.id, a.name, a.pictureUrl, seed(a.id))

    /**
     * A time as the sheet writes it: Western digits, in both languages. Formatted with Locale.US
     * on purpose, because the app's own locale is Arabic and %d follows the locale, which would
     * print Arabic-Indic digits on an Arabic device.
     */
    fun fmt(ms: Long): String {
        val total = (ms / 1000).toInt()
        return String.format(java.util.Locale.US, "%d:%02d", total / 60, total % 60)
    }
}

/** Browse tiles on Search. Each one runs a real catalog query. */
internal val BrowseCategories: List<Category> = listOf(
    Category(R.string.category_made_for_you, "hits", 1, Color(0xFF2E5E8C)),
    Category(R.string.category_new_releases, "new releases", 2, Color(0xFF8C4A2E)),
    Category(R.string.category_live_events, "live", 3, Color(0xFF5C2E8C)),
    Category(R.string.category_charts, "top", 4, Color(0xFF1F6B4A)),
    Category(R.string.category_chill, "chill", 5, Color(0xFF2E8C7A)),
    Category(R.string.category_indie, "indie", 6, Color(0xFF8C2E52)),
    Category(R.string.category_sleep, "sleep", 7, Color(0xFF3A3A5C)),
    Category(R.string.category_workout, "workout", 8, Color(0xFF8C742E)),
    Category(R.string.category_focus, "focus", 9, Color(0xFF2E4A8C)),
    Category(R.string.category_jazz, "jazz", 10, Color(0xFF6B2E3A)),
)

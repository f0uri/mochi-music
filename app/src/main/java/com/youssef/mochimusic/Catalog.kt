package com.youssef.mochimusic

import androidx.compose.ui.graphics.Color

internal data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artSeed: Int,
)

internal data class Album(
    val id: String,
    val title: String,
    val artist: String,
    val year: Int,
    val artSeed: Int,
)

internal data class Playlist(
    val id: String,
    val title: String,
    val songCount: Int,
    val artSeed: Int,
    /** Set when the title is UI text that must follow the app language. */
    val titleRes: Int? = null,
)

internal data class Category(
    val nameRes: Int,
    val artSeed: Int,
    val color: Color,
)

/**
 * Demo catalog. Names are invented; nothing here is a real artist or release.
 */
internal object Catalog {

    val tracks: List<Track> = listOf(
        Track("t1", "Nocturne in Blue", "Sōta", "Kōya", 222_000, 1),
        Track("t2", "Paper Moons", "Halcyon", "Paper Moons", 245_000, 2),
        Track("t3", "Late Bloom", "Miro Kade", "Late Bloom", 178_000, 3),
        Track("t4", "Static Bloom", "Vela", "Static Bloom", 201_000, 4),
        Track("t5", "Midnight Ferry", "Halcyon", "Midnight Ferry", 312_000, 5),
        Track("t6", "Glasshouse", "Sōta", "Kōya", 213_000, 6),
        Track("t7", "Slow Tide", "Nara", "Slow Tide", 287_000, 7),
        Track("t8", "Amber Hours", "Miro Kade", "Amber Hours", 189_000, 8),
        Track("t9", "Winter Static", "Vela", "Static Bloom", 164_000, 9),
        Track("t10", "Soft Machine", "Nara", "Slow Tide", 362_000, 10),
        Track("t11", "Kōya (Reprise)", "Sōta", "Kōya", 148_000, 11),
        Track("t12", "Harbour Lights", "Halcyon", "Midnight Ferry", 233_000, 12),
    )

    val albums: List<Album> = listOf(
        Album("a1", "Kōya", "Sōta", 2025, 1),
        Album("a2", "Paper Moons", "Halcyon", 2024, 2),
        Album("a3", "Late Bloom", "Miro Kade", 2026, 3),
        Album("a4", "Static Bloom", "Vela", 2025, 4),
        Album("a5", "Midnight Ferry", "Halcyon", 2026, 5),
        Album("a6", "Slow Tide", "Nara", 2024, 7),
    )

    val playlists: List<Playlist> = listOf(
        Playlist("p1", "Late Night Drive", 42, 5),
        Playlist("p2", "Focus Field", 28, 6),
        Playlist("p3", "Rooftop Evenings", 35, 2),
        Playlist("p4", "Rain on Glass", 61, 9),
        Playlist("p5", "Slow Mornings", 24, 3),
        Playlist("p6", "Analog Warmth", 18, 8),
    )

    val artists: List<Pair<String, Int>> = listOf(
        "Sōta" to 1,
        "Halcyon" to 2,
        "Miro Kade" to 3,
        "Vela" to 4,
        "Nara" to 7,
    )

    val categories: List<Category> = listOf(
        Category(R.string.category_made_for_you, 1, Color(0xFF2E5E8C)),
        Category(R.string.category_new_releases, 2, Color(0xFF8C4A2E)),
        Category(R.string.category_live_events, 3, Color(0xFF5C2E8C)),
        Category(R.string.category_charts, 4, Color(0xFF1F6B4A)),
        Category(R.string.category_chill, 5, Color(0xFF2E8C7A)),
        Category(R.string.category_indie, 6, Color(0xFF8C2E52)),
        Category(R.string.category_sleep, 7, Color(0xFF3A3A5C)),
        Category(R.string.category_workout, 8, Color(0xFF8C742E)),
        Category(R.string.category_focus, 9, Color(0xFF2E4A8C)),
        Category(R.string.category_jazz, 10, Color(0xFF6B2E3A)),
    )

    /** Recently played shortcuts on the home screen. */
    val recent: List<Playlist> = listOf(
        Playlist("r1", "Liked Songs", 0, 3, titleRes = R.string.library_liked_songs),
        Playlist("r2", "Late Night Drive", 42, 5),
        Playlist("r3", "Kōya", 0, 1),
        Playlist("r4", "Focus Field", 28, 6),
        Playlist("r5", "Paper Moons", 0, 2),
        Playlist("r6", "Slow Mornings", 24, 3),
    )

    fun search(query: String): Triple<List<Track>, List<Album>, List<String>> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return Triple(emptyList(), emptyList(), emptyList())
        val t = tracks.filter { it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) }
        val a = albums.filter { it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) }
        val ar = artists.map { it.first }.filter { it.lowercase().contains(q) }
        return Triple(t, a, ar)
    }

    fun fmt(ms: Long): String {
        val total = (ms / 1000).toInt()
        return "%d:%02d".format(total / 60, total % 60)
    }
}

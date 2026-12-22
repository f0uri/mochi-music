package com.youssef.mochimusic

/**
 * Network-free fixtures for the JVM renders. These are test data only: the app
 * itself reads every title from the real catalog. Covers are left null so the
 * seeded gradients draw exactly as they do while a real cover loads.
 */
internal object Fixtures {

    val tracks: List<Track> = listOf(
        Track("fixture-1", "Sample track one", "Artist one", "Album one", 222_000, 1),
        Track("fixture-2", "Sample track two", "Artist two", "Album two", 245_000, 2),
        Track("fixture-3", "Sample track three", "Artist three", "Album three", 178_000, 3),
        Track("fixture-4", "Sample track four", "Artist four", "Album four", 201_000, 4),
        Track("fixture-5", "Sample track five", "Artist five", "Album five", 312_000, 5),
    )

    val albums: List<AlbumUi> = listOf(
        AlbumUi("fixture-a1", "Album one", "Artist one", "2025", 1),
        AlbumUi("fixture-a2", "Album two", "Artist two", "2024", 2),
        AlbumUi("fixture-a3", "Album three", "Artist three", "2026", 3),
        AlbumUi("fixture-a4", "Album four", "Artist four", "2025", 4),
    )

    val home = com.youssef.mochimusic.data.HomeData(
        shortcuts = tracks.take(6),
        madeForYou = albums,
        topMixes = albums.reversed(),
        newReleases = albums,
    )

    val search = com.youssef.mochimusic.data.SearchData(
        tracks = tracks,
        albums = albums,
        artists = listOf("Artist one" to 1, "Artist two" to 2),
    )

    fun player() = com.youssef.mochimusic.audio.PreviewPlayer(initialQueue = tracks)
}

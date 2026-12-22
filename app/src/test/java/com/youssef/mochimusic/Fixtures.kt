package com.youssef.mochimusic

/**
 * Network-free fixtures for the JVM renders. These are test data only: the app
 * itself reads every title from the real catalog. The names are made up but read
 * like real releases, so a render looks like the app instead of like a placeholder.
 * Covers are left null so the seeded gradients draw exactly as they do while a
 * real cover loads.
 */
internal object Fixtures {

    val tracks: List<Track> = listOf(
        Track("fixture-1", "Midnight Drive", "Lorne Vale", "Neon Coastline", 222_000, 1),
        Track("fixture-2", "Static Bloom", "Hazel Court", "Slow Weather", 245_000, 2),
        Track("fixture-3", "Cassette Summer", "Ivy Marlowe", "Tape Hiss", 178_000, 3),
        Track("fixture-4", "Low Tide", "The Quiet Hours", "Harbour Lights", 201_000, 4),
        Track("fixture-5", "Amber Light", "Noor Ellis", "Afterglow", 312_000, 5),
    )

    val albums: List<AlbumUi> = listOf(
        AlbumUi("fixture-a1", "Neon Coastline", "Lorne Vale", "2025", 1),
        AlbumUi("fixture-a2", "Slow Weather", "Hazel Court", "2024", 2),
        AlbumUi("fixture-a3", "Tape Hiss", "Ivy Marlowe", "2026", 3),
        AlbumUi("fixture-a4", "Harbour Lights", "The Quiet Hours", "2025", 4),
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
        artists = listOf("Lorne Vale" to 1, "Hazel Court" to 2),
    )

    fun player() = com.youssef.mochimusic.audio.PreviewPlayer(initialQueue = tracks)
}

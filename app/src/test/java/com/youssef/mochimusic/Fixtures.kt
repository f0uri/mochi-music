package com.youssef.mochimusic

/**
 * Network-free fixtures for the JVM renders. These are test data only: the app
 * itself reads every title from the real catalog. The names are made up but read
 * like real releases, so a render looks like the app instead of like a placeholder.
 * Every item carries a real cover (the test JPEG, as a data URI) so the renders
 * photograph the same cover path the app uses, not just the gradient underneath it.
 */
internal object Fixtures {

    /**
     * A real image the renderer can decode without a network: a JPEG in the test
     * resources, handed to Coil as a data URI. It is what lets a render prove a card
     * draws a cover when one exists, instead of only ever photographing the gradient
     * that sits underneath a cover while it loads.
     */
    private val coverDataUri: String by lazy {
        val bytes = checkNotNull(Fixtures::class.java.getResourceAsStream("/cover-fixture.jpg")) {
            "cover-fixture.jpg is missing from the test resources"
        }.use { it.readBytes() }
        "data:image/jpeg;base64," + java.util.Base64.getEncoder().encodeToString(bytes)
    }

    val tracks: List<Track> = listOf(
        Track("fixture-1", "Midnight Drive", "Lorne Vale", "Neon Coastline", 222_000, 1, coverDataUri),
        Track("fixture-2", "Static Bloom", "Hazel Court", "Slow Weather", 245_000, 2, coverDataUri),
        Track("fixture-3", "Cassette Summer", "Ivy Marlowe", "Tape Hiss", 178_000, 3, coverDataUri),
        Track("fixture-4", "Low Tide", "The Quiet Hours", "Harbour Lights", 201_000, 4, coverDataUri),
        Track("fixture-5", "Amber Light", "Noor Ellis", "Afterglow", 312_000, 5, coverDataUri),
    )

    val albums: List<AlbumUi> = listOf(
        AlbumUi("fixture-a1", "Neon Coastline", "Lorne Vale", "2025", 1, coverDataUri),
        AlbumUi("fixture-a2", "Slow Weather", "Hazel Court", "2024", 2, coverDataUri),
        AlbumUi("fixture-a3", "Tape Hiss", "Ivy Marlowe", "2026", 3, coverDataUri),
        AlbumUi("fixture-a4", "Harbour Lights", "The Quiet Hours", "2025", 4, coverDataUri),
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
        artists = listOf(
            ArtistUi("fixture-artist-1", "Lorne Vale", coverDataUri, 1),
            ArtistUi("fixture-artist-2", "Hazel Court", coverDataUri, 2),
        ),
    )

    fun player() = com.youssef.mochimusic.audio.PreviewPlayer(initialQueue = tracks)
}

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
    private fun dataUri(name: String): String {
        val bytes = checkNotNull(Fixtures::class.java.getResourceAsStream("/" + name)) {
            name + " is missing from the test resources"
        }.use { it.readBytes() }
        return "data:image/jpeg;base64," + java.util.Base64.getEncoder().encodeToString(bytes)
    }

    /** Three real photographs, so the grid reads like music rather than like a test pattern. */
    private val covers: List<String> by lazy {
        listOf(dataUri("cover-a.jpg"), dataUri("cover-b.jpg"), dataUri("cover-c.jpg"))
    }

    private val coverDataUri: String get() = covers[0]

    val profilePhoto: String by lazy { dataUri("profile-photo.jpg") }
    val profileCover: String by lazy { dataUri("profile-cover.jpg") }

    val tracks: List<Track> = listOf(
        Track("fixture-1", "Midnight Drive", "Lorne Vale", "Neon Coastline", 222_000, 1, covers[0]),
        Track("fixture-2", "Static Bloom", "Hazel Court", "Slow Weather", 245_000, 2, covers[1]),
        Track("fixture-3", "Cassette Summer", "Ivy Marlowe", "Tape Hiss", 178_000, 3, covers[2]),
        Track("fixture-4", "Low Tide", "The Quiet Hours", "Harbour Lights", 201_000, 4, covers[0]),
        Track("fixture-5", "Amber Light", "Noor Ellis", "Afterglow", 312_000, 5, covers[1]),
    )

    val albums: List<AlbumUi> = listOf(
        AlbumUi("fixture-a1", "Neon Coastline", "Lorne Vale", "2025", 1, covers[0]),
        AlbumUi("fixture-a2", "Slow Weather", "Hazel Court", "2024", 2, covers[1]),
        AlbumUi("fixture-a3", "Tape Hiss", "Ivy Marlowe", "2026", 3, covers[2]),
        AlbumUi("fixture-a4", "Harbour Lights", "The Quiet Hours", "2025", 4, covers[0]),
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
            ArtistUi("fixture-artist-1", "Lorne Vale", covers[1], 1),
            ArtistUi("fixture-artist-2", "Hazel Court", covers[2], 2),
        ),
    )

    fun player() = com.youssef.mochimusic.audio.PreviewPlayer(initialQueue = tracks)
}

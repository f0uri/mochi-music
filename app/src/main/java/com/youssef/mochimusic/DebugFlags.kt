package com.youssef.mochimusic

/**
 * Debug-only switches for the screenshot test. Nothing in a release build reads these: the
 * release APK has DEBUG false, so the flag is inert there.
 */
internal object DebugFlags {
    /** When true, the app opens signed in as the preview account so its UI can be photographed. */
    var previewAccount: Boolean = false

    /** When true, the app opens on the first-run screen even if it has been seen before. */
    var forceEntry: Boolean = false

    /** Debug builds only: open on Home instead of the profile page, for the frost shot. */
    var forceHome: Boolean = false

    /** Debug builds only: open this album page on launch, so the shot needs no taps. */
    var openAlbumId: String? = null

    /** Debug builds only: open this artist page on launch, for the same reason. */
    var openArtist: com.youssef.mochimusic.ArtistUi? = null

    /** Debug builds only: open this genre page on launch, for the same reason. */
    var openGenre: com.youssef.mochimusic.Category? = null
}

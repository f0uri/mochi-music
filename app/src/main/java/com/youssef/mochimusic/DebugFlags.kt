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

    /**
     * Debug builds only: a local audio file to hand back where the resolver would hand back a
     * stream. It exists so a test can run the app's own play() end to end, resolve included,
     * instead of driving the player directly and measuring a path the app never takes.
     *
     * Null in every release run. When it is null it is not read on any path that matters: the
     * resolver is asked exactly as before.
     */
    var localAudioUrl: String? = null

    /** Debug builds only: open this album page on launch, so the shot needs no taps. */
    var openAlbumId: String? = null

    /** Debug builds only: open this artist page on launch, for the same reason. */
    var openArtist: com.youssef.mochimusic.ArtistUi? = null

    /** Debug builds only: open this genre page on launch, for the same reason. */
    var openGenre: com.youssef.mochimusic.Category? = null

    /** Debug builds only: open the share sheet on launch, for its shot. */
    var openShare: Boolean = false

    /**
     * Debug builds only: open the account sheet on launch, for its shot. The sheet had never been
     * photographed in either state, which is how it shipped with rows missing on his phone.
     */
    var openAccount: Boolean = false

    /** Debug builds only: open the left menu on launch, so the sheet he called opaque is shot. */
    var openMenu: Boolean = false

    /** Debug builds only: open the player on launch, so it has a device shot at all. */
    var openPlayer: Boolean = false

    /**
     * Debug builds only: open the edit-profile sheet on launch. He found it untouched by the glass
     * sweep in his own screenshot, and it had never been photographed in either theme.
     */
    var openEditProfile: Boolean = false

    /**
     * Debug builds only: render with a different accent, so a change to it can be compared in
     * pictures instead of argued about in hex. Pair is (light, dark) as ARGB ints. Null in every
     * release run, and the shipped accent is what the theme falls back to.
     */
    var accentOverride: Pair<Int, Int>? = null

    /** Debug builds only: open the language sheet on launch, for the same reason. */
    var openLanguage: Boolean = false

    /**
     * Debug builds only: a display name and a verified badge for the profile shot.
     *
     * The preview account has neither, so every profile picture so far proved nothing about the
     * order of the badge, the emoji and the name - which is the thing he reported. The name here
     * carries a trailing emoji on purpose: that is the case where bidi used to put it at the wrong
     * end, so the shot has to show it.
     */
    var previewDisplayName: String? = null
    var previewVerified: Boolean = false


    /** Debug builds only: which tab to open on launch: 0 home, 1 search, 2 library. */
    var initialTab: Int = 0

    /** Debug builds only: the search field's text on launch, so results can be photographed. */
    var initialQuery: String = ""

    /** Debug builds only: the library's segment on launch, 0 playlists, 1 albums, 2 artists. */
    var librarySegment: Int = 0

    /** Debug builds only: the library's albums segment drawn as a grid instead of a list. */
    var libraryGrid: Boolean = false

    /**
     * Debug builds only: the tab screens are replaced by one flat magenta field. Any page drawn
     * above them that is not opaque shows that colour, so the gate can assert "no magenta" on a
     * page shot instead of matching words on every screen.
     */
    var leakSentinel: Boolean = false
}

package com.youssef.mochimusic

import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.SideEffect
import com.youssef.mochimusic.screens.LanguageSheet
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.runtime.collectAsState
import com.youssef.mochimusic.audio.PlayerApi
import com.youssef.mochimusic.auth.AuthGateway
import com.youssef.mochimusic.auth.authGateway
import android.app.Activity
import androidx.activity.result.IntentSenderRequest
import com.youssef.mochimusic.data.DriveSync
import com.youssef.mochimusic.data.HomeData
import com.youssef.mochimusic.data.Loadable
import com.youssef.mochimusic.data.map
import com.youssef.mochimusic.data.MusicRepository
import com.youssef.mochimusic.data.SearchData
import com.youssef.mochimusic.data.LibraryRepository
import com.youssef.mochimusic.data.LocalLibraryRepository
import com.youssef.mochimusic.screens.AlbumScreen
import com.youssef.mochimusic.screens.GenreScreen
import com.youssef.mochimusic.screens.ArtistScreen
import com.youssef.mochimusic.screens.ProfilePageScreen
import com.youssef.mochimusic.screens.ProfileUi
import com.youssef.mochimusic.screens.ProfileSheet
import com.youssef.mochimusic.components.UpdateBanner
import com.youssef.mochimusic.components.UpdateBannerState
import com.youssef.mochimusic.screens.HomeScreen
import com.youssef.mochimusic.screens.LibraryScreen
import com.youssef.mochimusic.screens.MiniPlayer
import com.youssef.mochimusic.components.NavBarBottomGap
import com.youssef.mochimusic.components.GlassListRow
import com.youssef.mochimusic.components.GlassListSection
import com.youssef.mochimusic.components.NavBarHeight
import com.youssef.mochimusic.screens.MiniPlayerHeight
import com.youssef.mochimusic.screens.NowPlayingScreen
import com.youssef.mochimusic.screens.QueueSheet
import com.youssef.mochimusic.screens.SearchScreen
import com.youssef.mochimusic.update.UpdateDownload
import com.youssef.mochimusic.update.UpdateError
import com.youssef.mochimusic.update.UpdateInfo
import com.youssef.mochimusic.update.Updates
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiTabReselectHandler
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.navigation.rememberMochiTabScaffoldState

/** Waits before a second and third attempt at the update check, when the first could not tell. */
private val RETRY_DELAYS_MS = longArrayOf(30_000L, 300_000L)

/**
 * Gap between the mini player and the top of the nav bar: the sheet puts the mini player's bottom
 * at 96 and the bar's top at 24 + 62 = 86, so the gap is 10.
 */
private val BarMargin = 10.dp

/** The mini player's side inset, tokens.md: 14 on each side. */
private val MiniPlayerSideInset = 14.dp

/**
 * runCatching, with one difference that matters: a cancelled coroutine stays cancelled.
 *
 * runCatching catches Throwable, so it also catches CancellationException, and every effect that
 * used it turned "a newer query replaced this one" into a failure card. Typing quickly in search
 * put an error over a search that was still loading or had already come back. A cancellation is
 * not a failure of the work; it is the work being replaced, and it is rethrown here.
 */
private inline fun <T> catching(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (cancelled: kotlinx.coroutines.CancellationException) {
    throw cancelled
} catch (error: Throwable) {
    Result.failure(error)
}

@Composable
internal fun MusicApp(
    player: PlayerApi,
    library: LibraryRepository = rememberLocalLibrary(),
    auth: AuthGateway = rememberAuthGateway(),
    driveSync: DriveSync = rememberDriveSync(),
    onConsentNeeded: (IntentSenderRequest) -> Unit = {},
    dark: Boolean? = null,
    initialTab: Int = 0,
    startExpanded: Boolean = false,
    initialQuery: String = "",
    initialLibrarySegment: Int = 0,
    initialLibraryGrid: Boolean = false,
    openQueueOnStart: Boolean = false,
    openProfileOnStart: Boolean = false,
    openProfilePageOnStart: Boolean = false,
    openAlbumOnStart: String? = null,
    openArtistOnStart: com.youssef.mochimusic.ArtistUi? = null,
    openGenreOnStart: com.youssef.mochimusic.Category? = null,
    openShareOnStart: Boolean = false,
    initialLibraryScroll: Int = 0,
    language: String = LocaleStore.ARABIC,
    onLanguageChange: (String) -> Unit = {},
    initialHome: Loadable<HomeData>? = null,
    initialSearch: Loadable<SearchData>? = null,
    initialLiked: Loadable<List<Track>>? = null,
    checkUpdates: Boolean = true,
    // Renders and tests show the app itself, never the first-run entry screen.
    skipEntry: Boolean = false,
    // The flow test walks the first-run screen on a phone that has already seen it.
    forceEntry: Boolean = false,
    profileCoverUrl: String? = null,
    profilePhotoUrl: String? = null,
) {
    val isDark = dark ?: isSystemInDarkTheme()

    // The system bar icons follow the app's theme, not the phone's: the app can be dark while the
    // phone is light, and a white-on-white status bar is the same defect as a black band. This
    // runs on every theme change and is the only place the window's appearance is set.
    val barView = androidx.compose.ui.platform.LocalView.current
    SideEffect {
        val window = (barView.context as? android.app.Activity)?.window ?: return@SideEffect
        androidx.core.view.WindowCompat.getInsetsController(window, barView).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
    }

    // First run only: the entry screen. Guest entry is a real choice and never nags again.
    val entryContext = LocalContext.current
    var entered by remember {
        mutableStateOf(!forceEntry && (skipEntry || com.youssef.mochimusic.data.EntryGate.seen(entryContext)))
    }
    if (!entered) {
        val entryScope = rememberCoroutineScope()
        MochiAppTheme(isDark = isDark) {
            Box(Modifier.fillMaxSize()) {
                com.youssef.mochimusic.components.ArtworkWash(artUrl = null)
                com.youssef.mochimusic.screens.EntryScreen(
                    onSignIn = {
                        entryScope.launch {
                            auth.signIn(entryContext)
                            com.youssef.mochimusic.data.EntryGate.markSeen(entryContext)
                            entered = true
                        }
                    },
                    onContinueAsGuest = {
                        com.youssef.mochimusic.data.EntryGate.markSeen(entryContext)
                        entered = true
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        return
    }

    MochiAppTheme(isDark = isDark) {
        val homeLabel = stringResource(R.string.tab_home)
        val searchLabel = stringResource(R.string.tab_search)
        val libraryLabel = stringResource(R.string.tab_library)
        val tabs = remember(homeLabel, searchLabel, libraryLabel) {
            persistentListOf(
                MochiTabItem(homeLabel) { tint -> MochiLucideIcon("house", tint = tint) },
                MochiTabItem(searchLabel) { tint -> MochiLucideIcon("search", tint = tint) },
                MochiTabItem(libraryLabel) { tint -> MochiLucideIcon("library", tint = tint) },
            )
        }
        // The tab the user is on. The library's scaffold owned this; our own bar owns it now.
        var tab by rememberSaveable { mutableIntStateOf(initialTab) }
        // Holds each tab's saved state while another tab is drawn.
        val tabStates = rememberSaveableStateHolder()
        val sheet = rememberMochiSheetState(
            detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
            initial = MochiSheetDetent.Medium,
        )
        val languageSheet = rememberMochiSheetState(
            detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
            initial = MochiSheetDetent.Medium,
        )
        val shareSheet = rememberMochiSheetState(
            detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
            initial = MochiSheetDetent.Medium,
        )
        val editProfile = rememberMochiSheetState(
            detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
            initial = MochiSheetDetent.Medium,
        )
        // The account sheet is the app's own glass sheet, not the library's: the library's goes
        // opaque at full height and it has no content-sized size. See components/GlassSheet.kt.
        var accountSheetOpen by remember { mutableStateOf(false) }
        // The left menu used to be the library's sheet: an opaque near-black panel that opens at a
        // fixed half-screen detent whatever its two rows need. That is the full-height black panel
        // with two rows and a large empty area he sent at 10:04pm. It is the app's glass sheet now,
        // which sizes to its rows.
        var menuOpen by remember { mutableStateOf(false) }
        val libraryState by library.snapshot.collectAsState()
        val accountHandle = libraryState.handle
        val accountName = libraryState.displayName
        val account by auth.account.collectAsState()
        val syncState by driveSync.state.collectAsState()

        var expanded by remember { mutableStateOf(startExpanded) }
        var openArtist by remember { mutableStateOf(openArtistOnStart) }
        var openGenre by remember { mutableStateOf<com.youssef.mochimusic.Category?>(openGenreOnStart) }
        var genrePage by remember { mutableStateOf<com.youssef.mochimusic.data.Loadable<com.youssef.mochimusic.data.GenrePageData>>(com.youssef.mochimusic.data.Loadable.Loading) }
        var genreToken by remember { mutableIntStateOf(0) }
        var artistPage by remember { mutableStateOf<com.youssef.mochimusic.data.Loadable<com.youssef.mochimusic.data.ArtistPageData>>(com.youssef.mochimusic.data.Loadable.Loading) }
        var artistToken by remember { mutableIntStateOf(0) }
        // The album page: which album is open, what the catalog said about it, and a retry token.
        var openAlbumPage by remember { mutableStateOf(openAlbumOnStart) }
        // The name the caller already knows. The page shows it until its own title arrives, so the
        // header is not blank while the album is loading and is not lost if the read fails.
        var openAlbumTitle by remember { mutableStateOf("") }
        var albumPage by remember { mutableStateOf<com.youssef.mochimusic.data.Loadable<com.youssef.mochimusic.data.AlbumPageData>>(com.youssef.mochimusic.data.Loadable.Loading) }
        var albumToken by remember { mutableIntStateOf(0) }
        var update by remember { mutableStateOf<UpdateInfo?>(null) }
        var updateBanner by remember { mutableStateOf<UpdateBannerState>(UpdateBannerState.Idle) }
        var profilePageOpen by remember { mutableStateOf(openProfilePageOnStart) }
        // Home's scroll lives here rather than inside the screen. The screen is torn down when
        // another tab is drawn, and its own rememberScrollState came back at the top with a new
        // list node - which is what he sees as the feed jumping back after a tab switch. Held at
        // this level and saved, the position is the same value when the screen is rebuilt.
        val homeScroll = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
        var editProfileOpen by remember { mutableStateOf(false) }
        var shareOpen by remember { mutableStateOf(false) }
        var genreCovers by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
        val context = LocalContext.current
        val scope = rememberCoroutineScope()

        // The photo and the cover are the person's own files, copied in when they pick them.
        val profileImages = remember { com.youssef.mochimusic.data.ProfileImages(context) }
        var coverUrl by remember { mutableStateOf(profileCoverUrl ?: profileImages.cover()) }
        var photoUrl by remember { mutableStateOf(profilePhotoUrl ?: profileImages.photo()) }
        val pickCover = rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia(),
        ) { picked ->
            if (picked != null) profileImages.saveCover(context, picked)?.let { coverUrl = it }
        }
        val pickPhoto = rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia(),
        ) { picked ->
            if (picked != null) profileImages.savePhoto(context, picked)?.let { photoUrl = it }
        }
        val askForCover = {
            pickCover.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        }
        val askForPhoto = {
            pickPhoto.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        }


        // Tab state lives here, above the scaffold, so switching tabs never rebuilds a screen
        // and never loses what the user had on it.
        var searchQuery by rememberSaveable { mutableStateOf(initialQuery) }
        val repository = remember { MusicRepository() }
        var reloadToken by remember { mutableIntStateOf(0) }
        var home by remember { mutableStateOf(initialHome ?: Loadable.Loading) }
        var searchState by remember { mutableStateOf(initialSearch ?: Loadable.Loading) }
        var likedTracks by remember { mutableStateOf(initialLiked ?: Loadable.Loading) }

        // Catalog reads never block a frame: each screen draws its own state.
        // The handle is generated once, on the first sign-in, and then kept with the account.
        LaunchedEffect(account?.id) {
            val signedIn = account ?: return@LaunchedEffect
            val current = library.snapshot.value
            // The service's handle wins whenever it gave one. The local generator is the
            // offline fallback only: it is why his handle read @mansouriyoussef070 in the first
            // place, and it must not overwrite a real one.
            val serviceHandle = signedIn.handle?.takeIf { it.isNotBlank() }
            val wanted = serviceHandle
                ?: current.handle
                ?: com.youssef.mochimusic.data.generateHandle(signedIn.displayName, signedIn.email)
            if (wanted != current.handle) {
                library.updateProfile(
                    handle = wanted,
                    displayName = current.displayName ?: signedIn.displayName,
                )
            }
        }

        // Anything that saves or edits needs an account. A guest is sent to sign-in instead,
        // and a cancelled or unavailable sign-in writes nothing.
        val requireSignIn: (() -> Unit) -> Unit = { action ->
            if (account == null) {
                scope.launch { auth.signIn(context) }
            } else {
                action()
            }
        }

        LaunchedEffect(Unit) {
            if (openShareOnStart) shareSheet.show()
            genreCovers = catching { repository.genreCovers() }.getOrDefault(emptyMap())
        }

        LaunchedEffect(reloadToken) {
            if (initialHome != null) return@LaunchedEffect
            home = Loadable.Loading
            home = catching { Loadable.Ready(repository.home()) }
                .getOrElse { Loadable.Failed(retryable = true) }
        }

        LaunchedEffect(searchQuery, reloadToken) {
            if (initialSearch != null) return@LaunchedEffect
            if (searchQuery.isBlank()) {
                searchState = Loadable.Ready(SearchData(emptyList(), emptyList(), emptyList()))
                return@LaunchedEffect
            }
            delay(300)
            searchState = Loadable.Loading
            searchState = catching { Loadable.Ready(repository.search(searchQuery)) }
                .getOrElse { Loadable.Failed(retryable = true) }
        }

        LaunchedEffect(libraryState.liked, reloadToken) {
            if (initialLiked != null) return@LaunchedEffect
            likedTracks = Loadable.Loading
            likedTracks = catching { Loadable.Ready(repository.tracksByIds(libraryState.liked.toList())) }
                .getOrElse { Loadable.Failed(retryable = true) }
        }

        // Tapping an album opens its page. Playing on the tap skipped the page the design draws
        // and jumped straight into the player; the page's own play control starts the album now.
        val openAlbum: (String, String) -> Unit = { id, title ->
            openAlbumPage = id
            openAlbumTitle = title
        }
        val retryAll: () -> Unit = { reloadToken++ }

        // Home's feed pages in as he scrolls. There is no end state to reach: a page that comes
        // back with nothing new moves the cursor on to the next query rather than stopping, and
        // nothing already on screen is repeated, so the same six albums cannot appear twice.
        var feedPages by remember { mutableStateOf<List<List<AlbumUi>>>(emptyList()) }
        var feedLoading by remember { mutableStateOf(false) }
        var feedPage by remember { mutableIntStateOf(0) }
        val loadMore: () -> Unit = {
            if (!feedLoading) {
                feedLoading = true
                val page = feedPage
                val onScreen = buildSet {
                    (home as? Loadable.Ready)?.value?.let { loaded ->
                        loaded.madeForYou.forEach { add(it.id) }
                        loaded.topMixes.forEach { add(it.id) }
                        loaded.newReleases.forEach { add(it.id) }
                    }
                    feedPages.forEach { each -> each.forEach { add(it.id) } }
                }
                scope.launch {
                    val seeds = runCatching {
                        com.youssef.mochimusic.data.PlayLog.recent(context).map { it.artist }
                    }.getOrDefault(emptyList()).filter { it.isNotBlank() }.distinct()
                    val next = catching { repository.homePage(page, seeds, onScreen) }
                        .getOrDefault(emptyList())
                    if (next.isNotEmpty()) feedPages = feedPages + listOf(next)
                    feedPage = page + 1
                    feedLoading = false
                }
            }
        }
        var librarySegment by rememberSaveable { mutableIntStateOf(initialLibrarySegment) }
        var libraryGrid by rememberSaveable { mutableStateOf(initialLibraryGrid) }

        // Real geometry, not a guess: the bar's own height plus the system inset plus the
        // mini player's measured height plus a margin. Content padding and the mini player's
        // resting position are both derived from these, so nothing can end up underneath them.
        val barScheme = ui.feice.mochi.theme.MochiTheme.colorScheme
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        // The bar we draw, not the library's: 62 high, NavBarBottomGap above the navigation inset.
        // The library's bar is what is drawn now, so the space reserved for it is the library's
        // own height rather than the 62 of the bar we used to draw.
        val barBlock = ui.feice.mochi.basic.MochiTabBarDefaults.behavior().height + BarMargin + navBottom
        // A visible gap above the bar. With the library's bar back, the reserved block ends
        // closer to the capsule than ours did, and the mini player sat on top of it.
        val miniPlayerRest = barBlock + BarMargin + 10.dp
        val hasPlayer = player.current != null
        val bottomInset = if (hasPlayer) miniPlayerRest + MiniPlayerHeight + 12.dp else barBlock + 14.dp

        // What the Library shows. It is read from the log the player writes, and refreshed
        // whenever the current track changes, so a skip, an album and the queue all land in it.
        var history by remember {
            mutableStateOf<com.youssef.mochimusic.data.Loadable<List<Track>>>(
                com.youssef.mochimusic.data.Loadable.Loading,
            )
        }

        // The saved list, read once and kept in step with the store: the player's bookmark, a
        // tile's menu and the profile's Saved tab all go through this one piece of state.
        var savedTracks by remember { mutableStateOf(com.youssef.mochimusic.data.SavedStore.saved(context)) }
        val toggleSave: (Track) -> Unit = { track ->
            savedTracks = com.youssef.mochimusic.data.SavedStore.toggle(context, track)
        }

        // One definition of signing out, so the drawer and the account sheet cannot drift: the
        // identity, the handle and name, the listening record and the two picked pictures all go.
        val signOutEverything: () -> Unit = {
            auth.signOut()
            profileImages.clear()
            coverUrl = null
            photoUrl = null
            scope.launch { library.forgetAccount() }
            com.youssef.mochimusic.data.clearPlayLog(context)
            history = com.youssef.mochimusic.data.Loadable.Ready(emptyList())
        }
        // The badge is asked for again on every launch, so a cached answer cannot become a
        // permanent one. Until the fresh answer arrives the cached value is what is drawn.
        LaunchedEffect(account?.id) {
            if (account != null) auth.refreshVerification(context)
        }

        LaunchedEffect(player.current?.id) {
            history = com.youssef.mochimusic.data.Loadable.Ready(
                com.youssef.mochimusic.data.PlayLog.recent(context),
            )
        }

        val onPlay: (Track, List<Track>, String) -> Unit = { track, list, name ->
            player.play(track, list, name)
            expanded = true
        }

        LaunchedEffect(openArtist?.id, artistToken) {
            val artist = openArtist ?: return@LaunchedEffect
            artistPage = com.youssef.mochimusic.data.Loadable.Loading
            artistPage = runCatching {
                com.youssef.mochimusic.data.Loadable.Ready(repository.artistPage(artist.id))
            }.getOrElse { com.youssef.mochimusic.data.Loadable.Failed(retryable = true) }
        }

        LaunchedEffect(openGenre?.query, genreToken) {
            val genre = openGenre ?: return@LaunchedEffect
            genrePage = com.youssef.mochimusic.data.Loadable.Loading
            genrePage = runCatching {
                com.youssef.mochimusic.data.Loadable.Ready(repository.genrePage(genre.query))
            }.getOrElse { com.youssef.mochimusic.data.Loadable.Failed(retryable = true) }
        }

        LaunchedEffect(openQueueOnStart) {
            if (openQueueOnStart) sheet.show()
        }

        LaunchedEffect(openProfileOnStart) {
            if (openProfileOnStart) accountSheetOpen = true
        }

        // One catalog read per album, and again on retry. A failed read leaves the page up with
        // its retry card rather than an empty page that looks like an album with no tracks.
        LaunchedEffect(openAlbumPage, albumToken) {
            val id = openAlbumPage ?: return@LaunchedEffect
            albumPage = com.youssef.mochimusic.data.Loadable.Loading
            albumPage = runCatching {
                com.youssef.mochimusic.data.Loadable.Ready(repository.albumPage(id))
            }.getOrElse { com.youssef.mochimusic.data.Loadable.Failed(retryable = true) }
        }

        // The update check waits until the first frame is on screen: nothing runs on launch
        // that the first frame does not need.
        LaunchedEffect(checkUpdates) {
            if (!checkUpdates) return@LaunchedEffect
            delay(1_500)
            // "Could not tell" is not "up to date": a throttled or unreachable check is retried a
            // couple of times with a backoff, and only a real answer stops it. Silence is what
            // makes an app look abandoned when an update exists and the phone never hears of it.
            var attempt = 0
            while (true) {
                when (val result = Updates.checkDetailed(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)) {
                    is com.youssef.mochimusic.update.UpdateCheck.Available -> {
                        update = result.info
                        break
                    }
                    com.youssef.mochimusic.update.UpdateCheck.Current -> break
                    is com.youssef.mochimusic.update.UpdateCheck.Unknown -> {
                        if (attempt >= RETRY_DELAYS_MS.size) break
                        delay(RETRY_DELAYS_MS[attempt])
                        attempt++
                    }
                }
            }
        }

        // The system back button did nothing for the app's own screens: a page is a piece of
        // Compose state, not a navigation destination, so back popped the activity and left the
        // app entirely instead of closing the page. Each layer now closes the way the arrow on it
        // does, innermost first, and only the tab screen itself lets back out of the app.
        BackHandler(
            enabled = expanded || openAlbumPage != null || openArtist != null ||
                openGenre != null || profilePageOpen,
        ) {
            when {
                expanded -> expanded = false
                openAlbumPage != null -> openAlbumPage = null
                openArtist != null -> openArtist = null
                openGenre != null -> openGenre = null
                profilePageOpen -> profilePageOpen = false
            }
        }

        Box(Modifier.fillMaxSize()) {
            val pageOpen = expanded || profilePageOpen || openArtist != null ||
                openGenre != null || openAlbumPage != null
            // The wash sits under everything: the playing track's artwork, blurred and dimmed.
            // Until something plays it falls back to the first catalog cover on Home.
            val washArt = player.current?.artUrl
                ?: com.youssef.mochimusic.components.WashArt.override
                ?: (home as? com.youssef.mochimusic.data.Loadable.Ready)?.value?.madeForYou?.firstOrNull()?.artUrl
            com.youssef.mochimusic.components.ArtworkWash(artUrl = washArt)

            // A leak sentinel for the screenshot gate: one flat magenta field where the tab
            // screens would be, so a page that is not opaque shows it and the gate can assert
            // that a page shot contains no magenta at all.
            if (DebugFlags.leakSentinel) {
                Box(Modifier.fillMaxSize().background(Color(0xFFFF00FF)))
            }
            // One layer at a time: a page replaces the tab screen instead of covering it,
            // so nothing from the tab screen is composed underneath a page. The scaffold stays
            // composed while a page is open, because the bar it draws has to sit over the page:
            // the sheet draws it there (A-11, A-12, A-64), and only the full-screen player
            // (A-18-player-dark) takes the bar away. It also stays composed with the leak
            // sentinel on, since the pages and the bar both come from it now: the sentinel
            // replaces the tab screens inside the scaffold, and a page draws over the magenta.
            if (!expanded) {
                // The library's own tab bar, which is the bar he picked and then asked for by
                // name: it came from the reference family, and its indicator travels between
                // tabs. 156153b replaced it with ours; this puts it back with its movement
                // intact. The scaffold owns the bar and the content together, so the content is
                // handed to it and our own bar is no longer drawn.
                val tabState = rememberMochiTabScaffoldState(tab)
                MochiTabScaffold(
                    items = tabs,
                    adaptiveNavigation = false,
                    state = tabState,
                    // Its own background is opaque and would hide the wash behind the tab area.
                    background = Color.Transparent,
                    // The bar's contract, and his words for it: "when I go into some place and
                    // then press again to go to Library, Search or Home, it stays in the same
                    // place." A tap on a tab lands on that tab's root - the tab you are on as well
                    // as another one - so the page that is open above the tab closes here. The
                    // scaffold calls this on every tab tap, including a tap on the current tab,
                    // which is the case that was still broken: the index does not change, so an
                    // effect keyed on it never ran.
                    onSelect = { picked ->
                        tab = picked
                        profilePageOpen = false
                        openArtist = null
                        openGenre = null
                        openAlbumPage = null
                        expanded = false
                    },
                ) { index ->
                    // A tap on the tab that is already selected does not come back through
                    // onSelect: the scaffold reports a change, and there is no change. It calls a
                    // reselect handler instead, so a page open over the tab closes here and the
                    // tap lands on the tab's root - his words, and the case he hits most.
                    MochiTabReselectHandler {
                        profilePageOpen = false
                        openArtist = null
                        openGenre = null
                        openAlbumPage = null
                        expanded = false
                    }
                    // Each tab's saveable state, scroll included, is kept across a switch: the
                    // screens are torn down when another tab is drawn, and rememberSaveable only
                    // survives while something holds its saved values.
                    if (pageOpen) {
                        // The bar is drawn over the pages, as the sheet draws them: the scaffold
                        // composes the bar after this content, so a page handed to the scaffold
                        // sits under the bar instead of covering it. The page replaces the tab
                        // screen rather than covering it, so only one layer is composed.
                        Box(Modifier.fillMaxSize()) {
            val signedInAccount = account
            if (profilePageOpen && !expanded && signedInAccount != null) {
                ProfilePageScreen(
                    profile = ProfileUi(
                        displayName = accountName?.ifBlank { null } ?: signedInAccount.displayName,
                        handle = accountHandle ?: "",
                        coverUrl = coverUrl,
                        photoUrl = photoUrl,
                        playlists = 0,
                        liked = (likedTracks as? com.youssef.mochimusic.data.Loadable.Ready)?.value?.size ?: 0,
                        followers = 0,
                        downloaded = 0,
                        verified = com.youssef.mochimusic.auth.Verification.isVerified(signedInAccount),
                    ),
                    likedTracks = (likedTracks as? com.youssef.mochimusic.data.Loadable.Ready)?.value.orEmpty(),
                    savedTracks = savedTracks,
                    onToggleSave = toggleSave,
                    reposted = libraryState.reposted,
                    onToggleRepost = { id -> requireSignIn { scope.launch { library.toggleRepost(id) } } },
                    onClose = { profilePageOpen = false },
                    onOpenMenu = { menuOpen = true },
                    onPlay = onPlay,
                    onToggleLike = { id -> requireSignIn { scope.launch { library.toggleLike(id) } } },
                    onShare = { requireSignIn { shareSheet.show() } },
                    onEdit = { requireSignIn { editProfileOpen = true } },
                    onPickCover = { requireSignIn { askForCover() } },
                    bottomInset = bottomInset,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            val artist = openArtist
            if (!expanded && artist != null) {
                PageSurface(washArt) {
                ArtistScreen(
                    artist = artist,
                    state = artistPage,
                    onPlay = onPlay,
                    onOpenAlbum = openAlbum,
                    onRetry = { artistToken++ },
                    onBack = { openArtist = null },
                    bottomInset = bottomInset,
                    modifier = Modifier.fillMaxSize(),
                )
                }
            }

            val genre = openGenre
            if (!expanded && genre != null) {
                PageSurface(washArt) {
                GenreScreen(
                    category = genre,
                    state = genrePage,
                    playing = false,
                    washArtUrl = (genrePage as? com.youssef.mochimusic.data.Loadable.Ready)
                        ?.value?.tracks?.firstOrNull()?.artUrl,
                    onPlayAll = { tracks, name ->
                        if (tracks.isNotEmpty()) {
                            player.play(tracks.first(), tracks, name)
                            expanded = true
                        }
                    },
                    onPlay = { track, tracks, name ->
                        player.play(track, tracks, name)
                        expanded = true
                    },
                    onOpenAlbum = openAlbum,
                    onRetry = { genreToken++ },
                    onBack = { openGenre = null },
                    bottomInset = bottomInset,
                    modifier = Modifier.fillMaxSize(),
                )
                }
            }

            // The album page sits above the artist page, so opening an album from an artist and
            // closing it returns to the artist instead of to the tab.
            val albumId = openAlbumPage
            if (!expanded && albumId != null) {
                val albumReady = (albumPage as? com.youssef.mochimusic.data.Loadable.Ready)?.value
                // "This album is what the player is on" and "it is playing" are different
                // questions: the button shows pause only while audio is running, but a tap on a
                // paused album resumes it instead of restarting it from the top.
                val albumIsCurrent = albumReady?.tracks?.any { it.id == player.current?.id } == true
                PageSurface(washArt) {
                AlbumScreen(
                    state = albumPage,
                    title = openAlbumTitle,
                    playing = albumIsCurrent && player.isPlaying,
                    onPlayAll = { tracks, name ->
                        if (albumIsCurrent) {
                            player.toggle()
                        } else if (tracks.isNotEmpty()) {
                            player.play(tracks.first(), tracks, name)
                            expanded = true
                        }
                    },
                    onPlay = { track, tracks, name ->
                        player.play(track, tracks, name)
                        expanded = true
                    },
                    onRetry = { albumToken++ },
                    onBack = { openAlbumPage = null },
                    bottomInset = bottomInset,
                    modifier = Modifier.fillMaxSize(),
                )
                }
            }

                        }
                        return@MochiTabScaffold
                    }
                    // With the sentinel on there is no tab screen: the flat magenta field behind
                    // this is what a page that is not opaque would show through.
                    if (DebugFlags.leakSentinel) return@MochiTabScaffold
                    // All three tab screens stay composed and the ones not selected are hidden.
                    // A screen torn down on every switch loses its scroll position for good: the
                    // saved offset comes back into a feed that has not loaded its pages yet and
                    // is clamped to zero, which is a fix that looks right in a test and wrong in
                    // the hand the first time he scrolls deep and comes back. Kept composed there
                    // is no re-measure, no clamp and no reload, and the next tab is instant.
                    //
                    // Hidden means hidden on all four counts. Not drawn (alpha 0, so it cannot
                    // bleed through a translucent surface above it), no taps (the wrapper eats
                    // every pointer event in the Initial pass, before a child can act on it), not
                    // in the semantics tree (clearAndSetSemantics, so neither a test nor TalkBack
                    // finds its text) and not focusable.
                    Box(Modifier.fillMaxSize()) {
                    // The three screens keep their places in the composition, always in tab
                    // order. Reordering them so the visible one is drawn last gave it the taps,
                    // but it also moved every screen to a different slot on every switch, which
                    // Compose treats as a different composable: the scrollable came back as a new
                    // node, which is the failure the test reports. The order is fixed now and the
                    // visible screen is lifted with zIndex instead.
                    for (tabIndex in 0..2) {
                        val shown = tabIndex == index
                        Box(
                            Modifier
                                .fillMaxSize()
                                .zIndex(if (shown) 1f else 0f)
                                .graphicsLayer { alpha = if (shown) 1f else 0f }
                                .then(
                                    if (shown) Modifier
                                    else Modifier
                                        .clearAndSetSemantics { }
                                        // Measured but placed nowhere: the screen keeps its size,
                                        // so its scroll state is never clamped, while it is not
                                        // drawn and not hit-testable - a wrapper that ate pointer
                                        // events instead would swallow the taps meant for the
                                        // screen on show underneath it.
                                        .layout { measurable, constraints ->
                                            val placeable = measurable.measure(constraints)
                                            layout(placeable.width, placeable.height) { }
                                        }
                                        .focusProperties { canFocus = false },
                                ),
                        ) {
                    tabStates.SaveableStateProvider(tabIndex) {
                        when (tabIndex) {
                            0 -> HomeScreen(
                                state = home,
                                scrollState = homeScroll,
                                active = shown,
                                onPlay = onPlay,
                                onOpenAlbum = openAlbum,
                                onRetry = retryAll,
                                bottomInset = bottomInset,
                                onOpenProfile = { accountSheetOpen = true },
                                onOpenQueue = { sheet.show() },
                                feed = feedPages,
                                onLoadMore = loadMore,
                            )
                            1 -> SearchScreen(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                state = searchState,
                                onPlay = onPlay,
                                onOpenAlbum = openAlbum,
                                onOpenArtist = { artist -> openArtist = artist },
                                onOpenGenre = { genre -> openGenre = genre },
                                genreCovers = genreCovers,
                                onRetry = retryAll,
                                bottomInset = bottomInset,
                            )
                            else -> LibraryScreen(
                                segment = librarySegment,
                                onSegmentChange = { librarySegment = it },
                                grid = libraryGrid,
                                onGridChange = { libraryGrid = it },
                                history = history,
                                liked = likedTracks,
                                // The Library's two other segments read the same sources as Home and the
                                // likes, so they carry that read's state instead of a flat empty list.
                                albums = home.map { it.madeForYou },
                                artists = likedTracks.map { tracks -> tracks.map { it.artist }.distinct() },
                                onPlay = onPlay,
                                onOpenAlbum = openAlbum,
                                onOpenProfile = { accountSheetOpen = true },
                                onRetry = retryAll,
                                bottomInset = bottomInset,
                                initialScroll = initialLibraryScroll,
                            )
                        }
                    }
                        }
                    }
                    }

                }

                if (!expanded && update != null) {
                    UpdateBanner(
                        version = update!!.versionName,
                        state = updateBanner,
                        onInstall = {
                            val info = update
                            if (info != null && updateBanner !is UpdateBannerState.Downloading) {
                                scope.launch {
                                    updateBanner = UpdateBannerState.Downloading(
                                        context.getString(R.string.update_downloading_bytes, "0.0"),
                                    )
                                    val result = Updates.download(context, info.apkUrl, info.versionName) { read, total ->
                                        updateBanner = UpdateBannerState.Downloading(progressLabel(context, read, total))
                                    }
                                    when (result) {
                                        is UpdateDownload.Done -> {
                                            updateBanner = UpdateBannerState.Idle
                                            update = null
                                            Updates.install(context, result.file)
                                        }
                                        is UpdateDownload.Failed -> {
                                            updateBanner = UpdateBannerState.Failed(failureLabel(context, result))
                                        }
                                    }
                                }
                            }
                        },
                        onOpenRelease = { Updates.openReleasePage(context) },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .windowInsetsPadding(WindowInsets.systemBars)
                            .padding(horizontal = 14.dp)
                            .padding(top = 6.dp),
                    )
                }
            }

            // The sheet keeps the bar on the pages: A-11 and A-12 draw it with Search active and
            // the mini player above it, and A-18-player-dark draws the player full screen with no
            // bar at all, so the guard is !expanded rather than no bar on pages. So the bar is drawn over whatever is on screen, not only
            // over the tab screens. That is safe because the page is still the only content
            // composed: the leak the sentinel guards against came from the tab screen being
            // composed underneath a page, not from the bar, and a bar over a page has nothing
            // behind it but that page's own wash.
            // The sentinel does not hide the bar: the bar adds no magenta, so a page that is
            // not opaque still shows the sentinel around it, and the sheet draws the bar on these
            // pages, so the shots have to show it to be comparable.
            if (!expanded) {
                // The sheet's frame draws its own home indicator under the bar, so nothing shows
                // in the 24 below the capsule. A phone draws the system's own gesture bar there.
                // The ramp that used to sit here faded whatever scrolled behind the bar into the
                // page colour, and it is what dissolved the last row of the profile grid: the
                // cards were not being cut by anything, they were being erased on the way to the
                // bar. The bar is glass and it samples what is behind it, so it needs no opaque
                // backing. His rule: the content runs under the surface and the screen edge cuts
                // it.
                // Our own bar used to be drawn here. It is gone: the library's tab bar is drawn
                // by MochiTabScaffold above the tab screens now, with the movement he picked.
                // Not on the profile page: A-64-profile-grid-light draws the bar there with no
                // mini player above it, and the sheet draws it on the artist page (A-11, A-12).
                if (!expanded && hasPlayer && !profilePageOpen) {
                    MiniPlayer(
                        player = player,
                        onExpand = { expanded = true },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = MiniPlayerSideInset)
                            .padding(bottom = miniPlayerRest),
                    )
                }
            }

            if (expanded) {
                NowPlayingScreen(
                    player = player,
                    liked = libraryState.liked,
                    onToggleLike = { id -> requireSignIn { scope.launch { library.toggleLike(id) } } },
                    saved = savedTracks.map { it.id }.toSet(),
                    onToggleSave = toggleSave,
                    onCollapse = { expanded = false },
                    onOpenQueue = { sheet.show() },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        MochiSheet(state = sheet, onDismiss = { sheet.hide() }) {
            QueueSheet(
                player = player,
                onClose = { sheet.hide() },
                onPlay = { player.play(it, player.queue, player.sourceName) },
            )
        }

        MochiSheet(state = languageSheet, onDismiss = { languageSheet.hide() }) {
            LanguageSheet(
                current = language,
                onPick = { picked ->
                    languageSheet.hide()
                    onLanguageChange(picked)
                },
                onClose = { languageSheet.hide() },
            )
        }

        MochiSheet(state = shareSheet, onDismiss = { shareSheet.hide() }) {
            com.youssef.mochimusic.screens.ShareSheet(
                handle = accountHandle.orEmpty(),
                // The card the sheet draws carries the account, so it gets the name the app
                // actually knows: the profile's, else the signed-in account's. Nothing is
                // invented when there is no account.
                displayName = accountName?.ifBlank { null } ?: account?.displayName.orEmpty(),
                photoUrl = photoUrl,
                link = com.youssef.mochimusic.update.Updates.RELEASE_PAGE,
                onCopy = {
                    runCatching {
                        val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(
                            android.content.ClipData.newPlainText(
                                "Mochi Music",
                                com.youssef.mochimusic.update.Updates.RELEASE_PAGE,
                            ),
                        )
                    }
                    shareSheet.hide()
                },
                onShareVia = {
                    runCatching {
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                android.content.Intent.EXTRA_TEXT,
                                "@" + accountHandle.orEmpty() + " " + com.youssef.mochimusic.update.Updates.RELEASE_PAGE,
                            )
                        }
                        context.startActivity(android.content.Intent.createChooser(send, null))
                    }
                    shareSheet.hide()
                },
                onClose = { shareSheet.hide() },
            )
        }

        LaunchedEffect(editProfileOpen) {
            if (editProfileOpen) {
                editProfile.show()
                editProfileOpen = false
            }
        }

        MochiSheet(state = editProfile, onDismiss = { editProfile.hide() }) {
            val signedIn = account
            if (signedIn != null) {
                com.youssef.mochimusic.screens.EditProfileSheet(
                    displayName = accountName?.ifBlank { null } ?: signedIn.displayName,
                    handle = accountHandle.orEmpty(),
                    onSave = { name -> scope.launch { library.updateProfile(displayName = name) } },
                    onChangePhoto = { askForPhoto() },
                    onChangeCover = { askForCover() },
                    onClose = { editProfile.hide() },
                )
            }
        }

        if (menuOpen) {
            androidx.activity.compose.BackHandler { menuOpen = false }
            com.youssef.mochimusic.components.GlassSheetSurface(
                onDismiss = { menuOpen = false },
                // No title: the one row says what it is, and a second "Account" heading above an
                // "Account" row is the duplication the library's sheet already had.
                onDone = { menuOpen = false },
                doneLabel = stringResource(R.string.action_done),
            ) {
                // The left menu is the account's own: account and settings, then sign out. Edit and
                // share are not here any more, they are under the pencil.
                GlassListSection {
                    GlassListRow(
                        title = stringResource(R.string.account_title),
                        leading = { MochiLucideIcon("settings", size = 18.dp) },
                        chevron = true,
                        onClick = { menuOpen = false; accountSheetOpen = true },
                    )
                    if (account != null) {
                        GlassListRow(
                            title = stringResource(R.string.account_sign_out),
                            destructive = true,
                            onClick = { menuOpen = false; signOutEverything() },
                        )
                    }
                }
            }
        }

        if (accountSheetOpen) {
            androidx.activity.compose.BackHandler { accountSheetOpen = false }
            com.youssef.mochimusic.components.GlassSheetSurface(
                onDismiss = { accountSheetOpen = false },
                title = stringResource(R.string.account_title),
                onDone = { accountSheetOpen = false },
                doneLabel = stringResource(R.string.action_done),
            ) {
            ProfileSheet(
                account = account,
                onOpenProfile = { accountSheetOpen = false; profilePageOpen = true },
                displayName = accountName?.ifBlank { null } ?: account?.displayName.orEmpty(),
                handle = accountHandle.orEmpty(),
                language = language,
                onOpenLanguage = { languageSheet.show() },
                syncState = syncState,
                onSyncChange = { enabled ->
                    val signedIn = account
                    if (!enabled) {
                        driveSync.disable()
                    } else if (signedIn != null) {
                        scope.launch {
                            driveSync.enable(context as? Activity, signedIn.id, library, onConsentNeeded)
                        }
                    }
                },
                onSignIn = {
                    scope.launch {
                        val result = auth.signIn(context)
                        if (result.isSuccess) library.refresh()
                    }
                },
                onSignOut = { signOutEverything() },
                onClose = { accountSheetOpen = false },
            )
            }
        }
    }
}

@Composable
private fun rememberLocalLibrary(): LibraryRepository {
    val context = LocalContext.current
    return remember { LocalLibraryRepository(context) }
}

@Composable
private fun rememberAuthGateway(): AuthGateway = remember { authGateway(BuildConfig.GOOGLE_CLIENT_ID) }

@Composable
private fun rememberDriveSync(): DriveSync {
    val context = LocalContext.current
    return remember { DriveSync(context) }
}

private fun progressLabel(context: android.content.Context, read: Long, total: Long): String {
    return if (total > 0) {
        val percent = (read * 100 / total).toInt().coerceIn(0, 100)
        context.getString(R.string.update_downloading_percent, percent)
    } else {
        context.getString(
            R.string.update_downloading_bytes,
            String.format(java.util.Locale.US, "%.1f", read / (1024.0 * 1024.0)),
        )
    }
}

private fun failureLabel(context: android.content.Context, failed: UpdateDownload.Failed): String = when (failed.reason) {
    UpdateError.Http -> context.getString(R.string.update_failed_http, failed.detail)
    UpdateError.Unreachable -> context.getString(R.string.update_failed_unreachable)
    UpdateError.Timeout -> context.getString(R.string.update_failed_timeout)
    UpdateError.Corrupt -> context.getString(R.string.update_failed_corrupt, failed.detail)
    UpdateError.Unknown -> context.getString(R.string.update_failed_other, failed.detail)
}

/**
 * A page drawn above the tabs is opaque against everything except its own wash.
 *
 * The wash alone is translucent by design, so a page that drew only the wash let the tab screen
 * underneath show through it: the artist, album and genre shots had Home's greeting and Home's
 * tiles painted into their headers. The base colour is what the window already gives the tab
 * screens, drawn here under the same wash, so the page looks exactly as it did on its own and
 * nothing from the screen below can reach it.
 */
@Composable
private fun PageSurface(washArt: String?, content: @Composable () -> Unit) {
    val scheme = ui.feice.mochi.theme.MochiTheme.colorScheme
    Box(Modifier.fillMaxSize().background(scheme.background)) {
        com.youssef.mochimusic.components.ArtworkWash(artUrl = washArt)
        content()
    }
}

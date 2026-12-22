package com.youssef.mochimusic

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.youssef.mochimusic.audio.PlayerApi
import com.youssef.mochimusic.components.UpdateBanner
import com.youssef.mochimusic.screens.HomeScreen
import com.youssef.mochimusic.screens.LibraryScreen
import com.youssef.mochimusic.screens.MiniPlayer
import com.youssef.mochimusic.screens.NowPlayingScreen
import com.youssef.mochimusic.screens.QueueSheet
import com.youssef.mochimusic.screens.SearchScreen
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
import ui.feice.mochi.ios.MochiIosTheme
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.navigation.rememberMochiTabScaffoldState

@Composable
internal fun MusicApp(
    player: PlayerApi,
    dark: Boolean? = null,
    initialTab: Int = 0,
    startExpanded: Boolean = false,
    initialQuery: String = "",
    initialLibrarySegment: Int = 0,
    initialLibraryGrid: Boolean = false,
    openQueueOnStart: Boolean = false,
    checkUpdates: Boolean = true,
) {
    val isDark = dark ?: isSystemInDarkTheme()

    MochiIosTheme(isDark = isDark, textStyles = TightTextStyles) {
        val tabs = remember {
            persistentListOf(
                MochiTabItem("Home") { tint -> MochiLucideIcon("house", tint = tint) },
                MochiTabItem("Search") { tint -> MochiLucideIcon("search", tint = tint) },
                MochiTabItem("Library") { tint -> MochiLucideIcon("library", tint = tint) },
            )
        }
        val tabState = rememberMochiTabScaffoldState(initialTab)
        val sheet = rememberMochiSheetState(
            detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
            initial = MochiSheetDetent.Large,
        )
        var expanded by remember { mutableStateOf(startExpanded) }
        var update by remember { mutableStateOf<UpdateInfo?>(null) }

        // Tab state lives here, above the scaffold, so switching tabs never rebuilds a screen
        // and never loses what the user had on it.
        var searchQuery by rememberSaveable { mutableStateOf(initialQuery) }
        var librarySegment by rememberSaveable { mutableIntStateOf(initialLibrarySegment) }
        var libraryGrid by rememberSaveable { mutableStateOf(initialLibraryGrid) }
        val context = LocalContext.current
        val scope = rememberCoroutineScope()

        val onPlay: (Track, List<Track>, String) -> Unit = { track, list, name ->
            player.play(track, list, name)
            expanded = true
        }

        LaunchedEffect(openQueueOnStart) {
            if (openQueueOnStart) sheet.show()
        }

        // The update check waits until the first frame is on screen: nothing runs on launch
        // that the first frame does not need.
        LaunchedEffect(checkUpdates) {
            if (checkUpdates) {
                delay(1_500)
                update = Updates.check(BuildConfig.VERSION_NAME)
            }
        }

        Box(Modifier.fillMaxSize()) {
            MochiTabScaffold(
                items = tabs,
                adaptiveNavigation = false,
                state = tabState,
            ) { index ->
                when (index) {
                    0 -> HomeScreen(onPlay = onPlay)
                    1 -> SearchScreen(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        onPlay = onPlay,
                    )
                    else -> LibraryScreen(
                        segment = librarySegment,
                        onSegmentChange = { librarySegment = it },
                        grid = libraryGrid,
                        onGridChange = { libraryGrid = it },
                        onPlay = onPlay,
                        onNewPlaylist = { sheet.show() },
                    )
                }
            }

            if (!expanded && player.current != null) {
                MiniPlayer(
                    player = player,
                    onExpand = { expanded = true },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 96.dp),
                )
            }

            if (!expanded && update != null) {
                UpdateBanner(
                    version = update!!.versionName,
                    onInstall = {
                        val info = update
                        if (info != null) {
                            scope.launch {
                                val apk = Updates.download(context, info.apkUrl, info.versionName)
                                if (apk != null) {
                                    update = null
                                    Updates.install(context, apk)
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .padding(horizontal = 14.dp)
                        .padding(top = 6.dp),
                )
            }

            if (expanded) {
                NowPlayingScreen(
                    player = player,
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
    }
}

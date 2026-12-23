package com.youssef.mochimusic

import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.youssef.mochimusic.audio.PlaybackHolder
import com.youssef.mochimusic.data.DriveSync
import ui.feice.mochi.utils.mochiEnableEdgeToEdge

class MainActivity : ComponentActivity() {

    private var activeSync: DriveSync? = null

    // The language is applied before anything is inflated, so the first frame is
    // already in the right language and nothing flashes.
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleStore.wrap(newBase, LocaleStore.read(newBase)))
    }

    // drive.appdata is separate consent: when Google asks, this picks the answer up
    // and the sync continues on its own. No screen waits on it.
    private val notifPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    private val consentLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val sync = activeSync
        val data = result.data
        if (sync != null && data != null) sync.onConsentResult(this, data)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Two calls, deliberately. The library helper is kept because the rest of the app is
        // built against its numbers, and androidx's own is called explicitly because the library
        // one cannot be inspected from here and a no-op would leave the system drawing an opaque
        // strip behind the status bar, which is the black band he photographed. enableEdgeToEdge
        // is idempotent: decorFitsSystemWindows(false) plus transparent bars either way.
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = androidx.activity.SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )
        mochiEnableEdgeToEdge()
        super.onCreate(savedInstanceState)
        TapSound.init(this)
        // The error log is on the phone before anything else starts: a crash in the first
        // screen has to be recorded too, and the launch is also when anything left over from
        // the last session tries to leave.
        com.youssef.mochimusic.data.ErrorLog.init(applicationContext)
        com.youssef.mochimusic.data.ErrorLog.installCrashHandler()
        // Android 13+ drops the media notification without this permission.
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            val player = remember { PlaybackHolder.ensure(applicationContext) }
            val sync = remember { DriveSync(applicationContext) }
            var language by remember { mutableStateOf(LocaleStore.read(this)) }
            SideEffect { activeSync = sync }
            // Debug builds only: the screenshot test signs in with the preview account so the
            // real UI can be photographed on a device with no Google account on it.
            val previewAccount = BuildConfig.DEBUG && DebugFlags.previewAccount
            MusicApp(
                player = player,
                driveSync = sync,
                // Debug only, and only when the screenshot test asked for it: the app opens
                // signed in, past the entry screen, on the profile page, so the page can be
                // photographed without a tap. A release build cannot reach this: the flag is
                // only ever set by the instrumentation test.
                skipEntry = previewAccount && !DebugFlags.forceEntry,
                openProfilePageOnStart = previewAccount && !DebugFlags.forceEntry && !DebugFlags.forceHome &&
                    DebugFlags.openAlbumId == null && DebugFlags.openArtist == null &&
                    DebugFlags.openGenre == null && !DebugFlags.openShare && !DebugFlags.openAccount &&
                    DebugFlags.initialTab == 0,
                openProfileOnStart = BuildConfig.DEBUG && DebugFlags.openAccount,
                initialTab = if (BuildConfig.DEBUG) DebugFlags.initialTab else 0,
                initialQuery = if (BuildConfig.DEBUG) DebugFlags.initialQuery else "",
                initialLibrarySegment = if (BuildConfig.DEBUG) DebugFlags.librarySegment else 0,
                initialLibraryGrid = BuildConfig.DEBUG && DebugFlags.libraryGrid,
                openShareOnStart = BuildConfig.DEBUG && DebugFlags.openShare,
                openAlbumOnStart = if (BuildConfig.DEBUG) DebugFlags.openAlbumId else null,
                openArtistOnStart = if (BuildConfig.DEBUG) DebugFlags.openArtist else null,
                openGenreOnStart = if (BuildConfig.DEBUG) DebugFlags.openGenre else null,
                forceEntry = BuildConfig.DEBUG && DebugFlags.forceEntry,
                auth = if (previewAccount) {
                    remember {
                        com.youssef.mochimusic.auth.PreviewAuthGateway(com.youssef.mochimusic.auth.PreviewAccount)
                    }
                } else {
                    remember {
                        com.youssef.mochimusic.auth.authGateway(
                            BuildConfig.GOOGLE_CLIENT_ID,
                            com.youssef.mochimusic.auth.AccountStore(applicationContext),
                        )
                    }
                },
                language = language,
                onLanguageChange = { picked ->
                    if (picked != language) {
                        LocaleStore.write(this, picked)
                        recreate()
                    }
                },
                onConsentNeeded = { request -> consentLauncher.launch(request) },
            )
        }
    }
}

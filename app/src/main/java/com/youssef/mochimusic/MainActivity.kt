package com.youssef.mochimusic

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import com.youssef.mochimusic.audio.BundledSampleResolver
import com.youssef.mochimusic.audio.SamplePlayer
import com.youssef.mochimusic.data.DriveSync
import ui.feice.mochi.utils.mochiEnableEdgeToEdge

class MainActivity : ComponentActivity() {

    private var activeSync: DriveSync? = null

    // drive.appdata is separate consent: when Google asks, this picks the answer up
    // and the sync continues on its own. No screen waits on it.
    private val consentLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val sync = activeSync
        val data = result.data
        if (sync != null && data != null) sync.onConsentResult(this, data)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        mochiEnableEdgeToEdge()
        super.onCreate(savedInstanceState)
        TapSound.init(this)
        setContent {
            val player = remember { SamplePlayer(applicationContext, BundledSampleResolver(applicationContext)) }
            val sync = remember { DriveSync(applicationContext) }
            SideEffect { activeSync = sync }
            MusicApp(
                player = player,
                driveSync = sync,
                onConsentNeeded = { request -> consentLauncher.launch(request) },
            )
        }
    }
}

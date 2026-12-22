package com.youssef.mochimusic

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.remember
import com.youssef.mochimusic.audio.BundledSampleResolver
import com.youssef.mochimusic.audio.SamplePlayer
import ui.feice.mochi.utils.mochiEnableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        mochiEnableEdgeToEdge()
        super.onCreate(savedInstanceState)
        TapSound.init(this)
        setContent {
            val player = remember { SamplePlayer(applicationContext, BundledSampleResolver(applicationContext)) }
            MusicApp(player = player)
        }
    }
}

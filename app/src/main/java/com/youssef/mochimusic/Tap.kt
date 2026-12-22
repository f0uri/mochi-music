package com.youssef.mochimusic

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import ui.feice.mochi.utils.MochiHaptics
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * Bundled tap click sound.
 *
 * The system click stays silent when the phone's "touch sounds" setting is off,
 * so this plays our own short click through SoundPool at a fixed volume,
 * independent of that setting.
 *
 * The sample is the exact file from his other app, Nazla (res/raw/click.wav, 16-bit mono
 * 44.1 kHz, copied byte for byte), played the way Nazla plays it: SoundPool, four streams,
 * USAGE_MEDIA with CONTENT_TYPE_SONIFICATION, volume 0.7, rate 1.0. The file alone would not
 * be the same sound if it were played differently, so the call is the same too.
 */
internal object TapSound {
    private var pool: SoundPool? = null
    private var soundId: Int = 0
    private var loaded: Boolean = false

    fun init(context: Context) {
        if (pool != null) return
        runCatching {
            val p = SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .build()
            p.setOnLoadCompleteListener { _, _, status -> loaded = status == 0 }
            soundId = p.load(context.applicationContext, R.raw.click, 1)
            pool = p
        }
    }

    /** True once the sample has decoded. Read by the device test that proves the asset loads. */
    fun isLoaded(): Boolean = loaded

    fun play() {
        val p = pool ?: return
        if (!loaded || soundId == 0) return
        runCatching { p.play(soundId, 0.7f, 0.7f, 1, 0, 1f) }
    }
}

/**
 * Every interactive element routes through this: click asset plus Mochi haptic,
 * so a tap always sounds and ticks.
 */
internal class Tap(private val haptics: MochiHaptics) {
    fun tap() {
        TapSound.play()
        haptics.confirm()
    }

    fun open() {
        TapSound.play()
        haptics.tapOpen()
    }

    fun tick() {
        TapSound.play()
        haptics.tick()
    }

    fun reject() {
        TapSound.play()
        haptics.reject()
    }
}

@Composable
internal fun rememberTap(): Tap {
    val haptics = rememberMochiHaptics()
    return remember(haptics) { Tap(haptics) }
}

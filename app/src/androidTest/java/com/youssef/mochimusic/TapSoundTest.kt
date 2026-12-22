package com.youssef.mochimusic

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The tap sound, on a device: the asset is really in the APK and really decodes.
 *
 * Checking that a file exists in the package proves nothing about whether he hears it, so this
 * loads it through the same SoundPool path the app uses and waits for the decode callback.
 */
@RunWith(AndroidJUnit4::class)
class TapSoundTest {

    @Test
    fun theNazlaClickDecodesThroughSoundPool() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val bytes = context.resources.openRawResource(R.raw.click).use { it.readBytes() }
        println("tap sound: res/raw/click.wav is " + bytes.size + " bytes")
        assertTrue("the click asset is missing or empty", bytes.size > 200)
        assertTrue(
            "the click asset is not a RIFF/WAVE file",
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
                bytes[8] == 'W'.code.toByte() && bytes[9] == 'A'.code.toByte(),
        )

        TapSound.init(context)
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline && !TapSound.isLoaded()) {
            Thread.sleep(100)
        }
        println("tap sound: decoded = " + TapSound.isLoaded())
        assertTrue("SoundPool never finished decoding the click", TapSound.isLoaded())
        TapSound.play()
    }
}

package com.youssef.mochimusic

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.youssef.mochimusic.update.Updates
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The banner he sees on every launch, checked against the real published release.
 *
 * This build is versionCode 11 and the published v0.6.4 is versionCode 11, so the check must
 * report nothing: no banner, no install prompt, no reinstall.
 */
@RunWith(AndroidJUnit4::class)
class UpdateBannerTest {

    @Test
    fun anUpToDateBuildIsNotOfferedAnUpdate() {
        var result = runBlocking { Updates.check(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE) }
        repeat(2) {
            if (result != null) {
                Thread.sleep(2_000)
                result = runBlocking { Updates.check(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE) }
            }
        }
        println(
            "update banner: running " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE +
                "), published check returned " + (result?.versionName ?: "no update"),
        )
        assertNull("an up-to-date build was offered " + result?.versionName, result)
    }
}

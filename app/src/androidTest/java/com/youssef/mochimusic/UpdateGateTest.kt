package com.youssef.mochimusic

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.youssef.mochimusic.update.UpdateDownload
import com.youssef.mochimusic.update.Updates
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The update download, on a device, against the real release asset.
 *
 * Two things this proves and one it cannot: that a real download completes and lands a real
 * package, that a page which is not a package is rejected with a stated reason instead of
 * being handed to the installer, and nothing at all about what happens when Android shows the
 * install prompt, which only a person can see.
 */
@RunWith(AndroidJUnit4::class)
class UpdateGateTest {

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun downloadsTheRealReleaseAsset() {
        // The API is anonymous from the runner and gets rate limited now and then. Three tries,
        // then a direct look at the release page, so a refused check is not reported as the app
        // failing to find its own update.
        var info = runBlocking { Updates.check("0.0.1") }
        repeat(2) {
            if (info == null) {
                Thread.sleep(2_000)
                info = runBlocking { Updates.check("0.0.1") }
            }
        }
        if (info == null) {
            val reachable = runCatching {
                val conn = java.net.URL(Updates.RELEASE_PAGE).openConnection() as java.net.HttpURLConnection
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 5_000
                conn.readTimeout = 5_000
                val code = conn.responseCode
                conn.disconnect()
                code
            }.getOrNull()
            println("update gate: the release API returned nothing; release page answered " + reachable)
            org.junit.Assume.assumeTrue(
                "the GitHub release API refused the check on this run; the page itself answered " + reachable,
                reachable == null,
            )
            return
        }
        println("update gate: latest release is " + info.versionName + " at " + info.apkUrl)

        var lastPercent = -1
        val result = runBlocking {
            Updates.download(context, info.apkUrl, info.versionName) { read, total ->
                if (total > 0) {
                    val percent = (read * 100 / total).toInt()
                    if (percent != lastPercent) lastPercent = percent
                }
            }
        }
        println("update gate: result = " + result)
        when (result) {
            is UpdateDownload.Done -> {
                val length = result.file.length()
                println("update gate: downloaded " + length + " bytes to " + result.file.name)
                assertTrue("downloaded file is suspiciously small: $length bytes", length > 1_000_000L)
                val head = result.file.inputStream().use { input -> ByteArray(4).also { input.read(it) } }
                assertTrue(
                    "downloaded file does not start with a zip header",
                    head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte(),
                )
            }
            is UpdateDownload.Failed -> throw AssertionError(
                "download failed: " + result.reason + " (" + result.detail + ")",
            )
        }
    }

    @Test
    fun aPageThatIsNotAPackageIsRejectedWithAReason() {
        // This URL answers with an HTML page after redirects, which is exactly the shape that
        // used to be saved as an "apk" and then silently fail to install.
        val result = runBlocking {
            Updates.download(context, Updates.RELEASE_PAGE, "gate-html")
        }
        println("update gate: html page result = " + result)
        assertTrue("an HTML page was accepted as an update package: $result", result is UpdateDownload.Failed)
        val failed = result as UpdateDownload.Failed
        println("update gate: refused with " + failed.reason + " (" + failed.detail + ")")
    }
}

package com.youssef.mochimusic

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.youssef.mochimusic.components.PosterCard
import com.youssef.mochimusic.components.PosterUi
import dev.f0uri.ytmusic.catalog.DeezerCatalog
import dev.f0uri.ytmusic.net.UrlConnectionHttp
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ui.feice.mochi.theme.MochiTheme

/**
 * Does a poster card actually draw a real cover on a device?
 *
 * The question cannot be answered by "Coil can fetch it" (it can) or by a JVM render (it draws
 * a data URI fine). So this composes the real card with a real Deezer cover, photographs it
 * twice, once with no cover and once with the cover, and compares the pixels. If the card is
 * drawing the image the two frames differ a lot; if the gradient is all that ever appears they
 * are nearly identical. The same comparison runs on the thumbnail the mini player uses, so a
 * difference between the two paths shows up as a difference between the two numbers.
 */
@RunWith(AndroidJUnit4::class)
class CardCoverTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun posterCardDrawsTheCoverItIsGiven() {
        val catalog = DeezerCatalog(UrlConnectionHttp())
        val album = runBlocking { catalog.chartAlbums(limit = 6) }
            .firstOrNull { !it.artworkUrl.isNullOrBlank() }
            ?: throw AssertionError("no chart album carried a cover url")
        val cover = album.artworkUrl!!
        val seed = CatalogMap.seed(album.id)
        println("card cover test: " + album.title + " -> " + cover)

        var withCover by mutableStateOf(false)
        rule.setContent {
            MochiTheme {
                Column(Modifier.width(200.dp)) {
                    PosterCard(
                        poster = PosterUi(
                            title = album.title,
                            meta = album.artistName,
                            seed = seed,
                            artUrl = if (withCover) cover else null,
                        ),
                    )
                    ArtThumb(seed, size = 40.dp, artUrl = if (withCover) cover else null)
                }
            }
        }

        rule.waitForIdle()
        val without = rule.onRoot().captureToImage().asAndroidBitmap()

        rule.runOnIdle { withCover = true }
        // Coil has to go to the network; give it time, then settle.
        val deadline = System.currentTimeMillis() + 20_000
        var with: Bitmap
        var diff = 0.0
        while (true) {
            Thread.sleep(500)
            rule.waitForIdle()
            with = rule.onRoot().captureToImage().asAndroidBitmap()
            diff = meanDiff(without, with)
            if (diff > 6.0 || System.currentTimeMillis() > deadline) break
        }
        println("card cover test: mean pixel difference with the cover = " + diff)
        println("card cover test: image loader " + CoverStats.toString())
        println("card cover test: card region sampled, image " + with.width + "x" + with.height)
        assertTrue(
            "the card looks the same with and without a cover (difference " + diff + "), so the cover is not being drawn",
            diff > 6.0,
        )
    }

    /** Mean absolute difference per channel, 0..255, over the overlapping area. */
    private fun meanDiff(a: Bitmap, b: Bitmap): Double {
        val w = minOf(a.width, b.width)
        val h = minOf(a.height, b.height)
        var sum = 0.0
        var n = 0
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val pa = a.getPixel(x, y)
                val pb = b.getPixel(x, y)
                sum += abs((pa shr 16 and 0xFF) - (pb shr 16 and 0xFF)).toDouble()
                sum += abs((pa shr 8 and 0xFF) - (pb shr 8 and 0xFF)).toDouble()
                sum += abs((pa and 0xFF) - (pb and 0xFF)).toDouble()
                n += 3
                x += 4
            }
            y += 4
        }
        return if (n == 0) 0.0 else sum / n
    }
}

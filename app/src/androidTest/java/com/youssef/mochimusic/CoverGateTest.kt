package com.youssef.mochimusic

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import dev.f0uri.ytmusic.catalog.DeezerCatalog
import dev.f0uri.ytmusic.net.UrlConnectionHttp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Covers, on a device, with the real catalog.
 *
 * Two questions, and they fail differently: does the catalog hand the app a cover URL for
 * chart albums at all, and can the image loader actually turn that URL into pixels. A card
 * that shows a gradient can be either one, so this test separates them.
 */
@RunWith(AndroidJUnit4::class)
class CoverGateTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    @Test
    fun chartAlbumsCarryCoverUrlsAndCoilFetchesThem() {
        val context = instrumentation.targetContext
        val catalog = DeezerCatalog(UrlConnectionHttp())

        val albums = runBlocking { catalog.chartAlbums(limit = 12) }
        assertTrue("the chart returned no albums", albums.isNotEmpty())

        val missing = albums.filter { it.artworkUrl.isNullOrBlank() }
        println("chart albums: " + albums.size + ", without a cover url: " + missing.size)
        assertTrue(
            "albums with no cover url: " + missing.map { it.title },
            missing.isEmpty(),
        )
        val first = albums.first()
        println("first cover: " + first.title + " -> " + first.artworkUrl)

        val tracks = runBlocking { catalog.chartTracks(limit = 6) }
        val trackCovers = tracks.count { !it.artworkUrl.isNullOrBlank() }
        println("chart tracks: " + tracks.size + ", with a cover url: " + trackCovers)
        assertTrue("no chart track carried a cover url", trackCovers > 0)

        val loader = ImageLoader.Builder(context).build()
        try {
            for (album in albums.take(3)) {
                val url = album.artworkUrl ?: continue
                val result = runBlocking {
                    loader.execute(
                        ImageRequest.Builder(context)
                            .data(url)
                            .size(360, 360)
                            .build()
                    )
                }
                when (result) {
                    is SuccessResult -> {
                        val image = result.image
                        println("cover loaded: " + album.title + " -> " + image.width + "x" + image.height)
                        assertTrue(
                            "cover decoded to " + image.width + "x" + image.height + " for " + album.title,
                            image.width > 0 && image.height > 0,
                        )
                    }
                    is ErrorResult -> throw AssertionError(
                        "the image loader could not fetch " + url + ": " + result.throwable,
                        result.throwable,
                    )
                    else -> throw AssertionError("unexpected image result for " + url + ": " + result)
                }
            }
        } finally {
            loader.shutdown()
        }
    }
}

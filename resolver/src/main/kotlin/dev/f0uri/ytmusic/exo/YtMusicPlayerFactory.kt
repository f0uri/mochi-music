package dev.f0uri.ytmusic.exo

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import dev.f0uri.ytmusic.model.ResolvedAudio
import dev.f0uri.ytmusic.model.StreamPolicy
import dev.f0uri.ytmusic.playback.AudioResolver
import dev.f0uri.ytmusic.playback.InnertubeClient
import java.io.File

/**
 * ExoPlayer glue. Nothing here talks to YouTube directly: it asks [AudioResolver] for a URL
 * and hands the bytes to ExoPlayer through a disk cache.
 *
 * Two things this buys the app:
 *  - a replayed track plays from disk instead of from googlevideo;
 *  - when a googlevideo URL is near expiry (they last about six hours) the next open
 *    re-resolves the same video id, and [mediaSourceAfterFailure] does the same after a 403.
 *
 * NOT COMPILED in the environment this module was written in: there is no Android SDK there,
 * so only the pure-JVM modules were built. The media3 calls below are the stable 1.5 API, but
 * treat this file as unverified until it builds inside the app project.
 */
@OptIn(UnstableApi::class)
class YtMusicPlayerFactory(
    context: Context,
    private val resolver: AudioResolver,
    cacheDir: File = File(context.cacheDir, "ytmusic-media"),
    maxCacheBytes: Long = 512L * 1024 * 1024,
    private val policy: StreamPolicy = StreamPolicy.BALANCED,
    private val userAgent: String = DEFAULT_USER_AGENT
) {
    private val appContext = context.applicationContext

    // The cache opens the upstream once per block, and a block boundary is a request boundary,
    // not the end of the file: that is the chunking, and it is why the source above it must not
    // claim a length. The block size is the library's default; setting it to CHUNK_BYTES needs a
    // constructor this media3 version does not have (its four-argument form takes a content index
    // and a file index, not a database provider), and correctness does not depend on the size.
    private val cache: SimpleCache = SimpleCache(
        cacheDir,
        LeastRecentlyUsedCacheEvictor(maxCacheBytes),
        StandaloneDatabaseProvider(context.applicationContext),
    )

    fun mediaSourceFor(videoId: String): MediaSource =
        mediaSource(resolver.resolveVideo(videoId, policy))

    fun mediaSource(audio: ResolvedAudio, artworkUri: String? = null): MediaSource {
        return ProgressiveMediaSource.Factory(dataSourceFactory(audio))
            .createMediaSource(
                MediaItem.Builder()
                    .setUri(audio.url)
                    .setMimeType(audio.mimeType)
                    // The media notification and the lock screen read all of this from here: the
                    // title, the artist and the cover. Without the artwork URI the shade showed a
                    // blank square where every other player shows the album.
                    .setMediaMetadata(
                        androidx.media3.common.MediaMetadata.Builder()
                            .setTitle(audio.title.ifBlank { null })
                            .setArtist(audio.uploader.ifBlank { null })
                            .setArtworkUri(artworkUri?.takeIf { it.isNotBlank() }?.let(Uri::parse))
                            .build()
                    )
                    .build()
            )
    }

    /**
     * Call from Player.Listener on a PlaybackException with an HTTP error. Returns a freshly
     * resolved source for the same video, ready to be prepared again.
     */
    fun mediaSourceAfterFailure(videoId: String): MediaSource =
        mediaSource(resolver.refresh(videoId, policy))

    /**
     * The media request has to look like the client that minted the URL.
     *
     * A googlevideo URL is issued to one InnerTube client and YouTube checks the request against
     * it. This factory used to send one hardcoded Chrome user agent for every stream, so a URL
     * minted by the visionOS client was fetched as a Chrome browser and came back 403 at byte
     * zero - a fresh URL refused, which is not expiry. [ResolvedAudio.source] already names the
     * client, so the request now carries that client's user agent and its client headers.
     */
    private fun httpDataSource(audio: ResolvedAudio): DefaultHttpDataSource.Factory {
        val client = clientFor(audio.source)
        val factory = DefaultHttpDataSource.Factory()
            .setUserAgent(client?.userAgent ?: userAgent)
        if (client != null) {
            factory.setDefaultRequestProperties(
                mapOf(
                    "X-YouTube-Client-Name" to client.id.toString(),
                    "X-YouTube-Client-Version" to client.version,
                )
            )
        }
        return factory
    }

    /** "newpipe:VISIONOS" and "innertube:ANDROID_VR" both end with the client's name. */
    private fun clientFor(source: String): InnertubeClient.ClientSpec? = when {
        source.endsWith("VISIONOS", ignoreCase = true) -> InnertubeClient.VISIONOS
        source.endsWith("ANDROID_VR", ignoreCase = true) -> InnertubeClient.ANDROID_VR
        else -> null
    }

    /**
     * The exact chain ExoPlayer reads through: disk cache in front of a source that
     * re-resolves the URL when it is close to expiry. Internal so a JVM test can open it.
     */
    internal fun dataSourceFactory(audio: ResolvedAudio): CacheDataSource.Factory {
        val http = httpDataSource(audio)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(20_000)
        // Http only could not open anything else, and said so badly: a file:// URI reached
        // DefaultHttpDataSource, which casts the connection to HttpURLConnection and threw
        // ClassCastException, which media3 reported as "Unexpected ClassCastException:
        // sun.net.www.protocol.file.FileURLConnection cannot be cast to java.net.HttpURLConnection".
        // That is why playback never started in the instrumented tests, which hand the player a
        // local file through the seam, and it would have done the same for any downloaded track.
        // The default source routes file, content and asset URIs to their own sources and leaves
        // http and https on the factory above, which is the standard media3 arrangement.
        val upstream = androidx.media3.datasource.DefaultDataSource.Factory(appContext, http)

        // Runs on every open, including seeks into a region the cache does not hold yet.
        //
        // Two things happen here and both matter:
        //
        //  - the request is cut to a chunk. Opening a whole track as one unbounded request
        //    against one URL means a single socket carries the entire song, and anything that
        //    happens to that socket ends the song. InnerTune, OuterTune and ViMusic all cut
        //    each request to a chunk for exactly this reason; ours was the only unbounded one,
        //    which is what he hears as the song cutting after a while.
        //  - the URL is re-resolved when it is close to expiry, so a long listen does not carry
        //    an expired URL into the next chunk.
        val refreshing = ResolvingDataSource.Factory(upstream) { dataSpec ->
            val fresh = if (audio.expiresSoon()) {
                try {
                    resolver.refresh(audio.videoId, policy)
                } catch (error: Exception) {
                    // A checked resolver failure inside a data source is fatal to ExoPlayer and
                    // bypasses its retry policy entirely. As an IOException it is a load error,
                    // which the player can retry and which the screen already knows how to name.
                    throw java.io.IOException("could not refresh the stream URL", error)
                }
            } else {
                audio
            }
            // The URL changes and nothing else does. This used to cut the request to a chunk
            // with subrange(start, span), and that is what he hears as the song cutting: subrange
            // does not mean "ask for at most a chunk", it tells media3 the stream is that long.
            // Everything above believed the file ended at the edge of every 512 KiB and reported
            // EOFException at 31 seconds, then ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE further
            // on. The chunking lives in the cache, which opens the upstream once per block and
            // knows a block boundary is a request boundary, not the end of the track.
            dataSpec.withUri(Uri.parse(fresh.url))
        }

        return CacheDataSource.Factory()
            .setCache(cache)
            // Between the cache and the network: a short body must not tell the cache how long
            // the track is. See FillingDataSource for the mechanism.
            .setUpstreamDataSourceFactory(FillingDataSourceFactory(refreshing))
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    fun release() {
        cache.release()
    }

    companion object {
        /**
         * How much of the track one request asks for. 512 KiB is what InnerTune and OuterTune
         * use; at 160 kbps that is about twenty-five seconds of audio, so a request that dies
         * costs twenty-five seconds and the next one starts on a fresh URL.
         */
        internal const val CHUNK_BYTES = 512L * 1024L

        private const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}

package dev.f0uri.ytmusic.playback

import dev.f0uri.ytmusic.net.Http
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response

/**
 * NewPipe Extractor ships an abstract Downloader with no implementation, so the app has to
 * supply one. This routes every extractor request through the same [Http] the rest of the
 * library uses.
 */
class NewPipeDownloader(private val http: Http) : Downloader() {

    override fun execute(request: Request): Response {
        val headers = LinkedHashMap<String, String>()
        request.headers().forEach { (k, values) -> headers[k] = values.joinToString(",") }

        val result = if (request.httpMethod().equals("POST", ignoreCase = true)) {
            http.post(request.url(), request.dataToSend() ?: ByteArray(0), headers)
        } else {
            http.get(request.url(), headers)
        }

        val responseHeaders = LinkedHashMap<String, MutableList<String>>()
        result.headers.forEach { (k, values) -> responseHeaders[k] = values.toMutableList() }

        return Response(result.code, result.message, responseHeaders, result.body, result.url)
    }
}

package dev.f0uri.ytmusic.exo

import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.IOException

/**
 * Keeps a short body from ending the track.
 *
 * A CDN does not owe us the whole range we asked for: it may answer with a shorter body and a
 * Content-Length that matches what it sent. Media3 learns the length of the item from the number
 * the source returns out of open(), so a short first body used to tell the player and the cache
 * that the track was that short - playback ended a few seconds in, which is what he hears as the
 * song cutting, and it is why the failure looked like the end of the track rather than a network
 * fault.
 *
 * This wrapper sits between the cache and the network and does two things. It reports the real
 * remaining length, taken from the response's Content-Range total rather than from the body it
 * happened to receive; and when a connection ends before the requested span is delivered, it
 * opens the next request at the position it reached and carries on, so a short body is a reason
 * to ask for the rest rather than the end of the item.
 *
 * A server that answers with nothing at all is not retried forever: two consecutive opens that
 * deliver no bytes end the read.
 */
internal class FillingDataSourceFactory(
    private val upstream: DataSource.Factory,
) : DataSource.Factory {
    override fun createDataSource(): DataSource = FillingDataSource(upstream.createDataSource())
}

internal class FillingDataSource(
    private val upstream: DataSource,
) : DataSource {

    private var spec: DataSpec? = null

    /** Absolute position of the next byte this source will deliver. */
    private var position = 0L

    /** Absolute end of what the caller asked for, or LENGTH_UNSET when it asked for the rest. */
    private var target = C.LENGTH_UNSET.toLong()

    /** The item's real size, from Content-Range. LENGTH_UNSET until a ranged response says. */
    private var total = C.LENGTH_UNSET.toLong()

    private var emptyOpens = 0

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        spec = dataSpec
        position = dataSpec.position
        target = if (dataSpec.length == C.LENGTH_UNSET.toLong()) {
            C.LENGTH_UNSET.toLong()
        } else {
            dataSpec.position + dataSpec.length
        }
        total = C.LENGTH_UNSET.toLong()
        emptyOpens = 0
        openAt(position)
        // A plain GET carries no Range header, so its response carries no Content-Range and no
        // total. The cache needs a length to key the span it is filling, and without one it
        // re-fetched on the second play: that is the regression this probe removes. One byte at
        // the start is enough to learn the real total, and the request the caller asked for is
        // opened again straight after.
        if (total == C.LENGTH_UNSET.toLong()) {
            try {
                upstream.close()
                openProbe()
                upstream.close()
            } catch (error: IOException) {
                // No probe, no total: the read below still fills across short bodies.
            }
            openAt(position)
        }
        // When the caller wants the rest of the item, the end is the total the server reports.
        // A first request carries no Range header, so its response carries no Content-Range and
        // no total: in that case the end stays unknown on purpose. Assuming the first body is
        // the whole item is exactly the bug - a short first body would become the length of the
        // track, which is why playback ended a few seconds in.
        if (target == C.LENGTH_UNSET.toLong() && total != C.LENGTH_UNSET.toLong()) {
            target = total
        }
        // What open() returns is what the cache and the player take as the length of the item,
        // so it must never be the length of a body that happened to arrive short. A bounded
        // request keeps its own length; an unbounded one reports the server's total, and until a
        // ranged response has told us that total it reports unknown.
        return when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
            total != C.LENGTH_UNSET.toLong() -> (total - dataSpec.position).coerceAtLeast(0L)
            else -> C.LENGTH_UNSET.toLong()
        }
    }

    /** One byte at the start, purely to read the total out of Content-Range. */
    private fun openProbe() {
        val base = spec ?: return
        upstream.open(base.buildUpon().setPosition(0L).setLength(1L).build())
        val reported = totalOf(upstream.responseHeaders)
        if (reported != C.LENGTH_UNSET.toLong()) total = reported
    }

    /** Opens one request at [at] and returns the length the server said it would send. */
    private fun openAt(at: Long): Long {
        val base = spec ?: return C.LENGTH_UNSET.toLong()
        val length = if (target == C.LENGTH_UNSET.toLong()) {
            C.LENGTH_UNSET.toLong()
        } else {
            (target - at).coerceAtLeast(0L)
        }
        val opened = upstream.open(base.buildUpon().setPosition(at).setLength(length).build())
        val reported = totalOf(upstream.responseHeaders)
        if (reported != C.LENGTH_UNSET.toLong()) total = reported
        return opened
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        while (true) {
            val read = upstream.read(buffer, offset, length)
            if (read != C.RESULT_END_OF_INPUT) {
                position += read
                emptyOpens = 0
                return read
            }
            // The body ended before the item did. Ask for the rest, from where this one stopped.
            // The next request carries a Range header, so its response reports the real total in
            // Content-Range and the end becomes known.
            if (target != C.LENGTH_UNSET.toLong() && position >= target) return C.RESULT_END_OF_INPUT
            if (emptyOpens >= 2) return C.RESULT_END_OF_INPUT
            emptyOpens++
            upstream.close()
            try {
                openAt(position)
            } catch (error: IOException) {
                // A server that refuses the rest is the end of what we can do here; the player
                // names the failure from the exception it raises on the next read.
                return C.RESULT_END_OF_INPUT
            }
            if (target == C.LENGTH_UNSET.toLong() && total != C.LENGTH_UNSET.toLong()) {
                target = total
            }
        }
    }

    override fun getUri(): android.net.Uri? = upstream.uri

    override fun close() {
        upstream.close()
    }

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    /** The item size out of a Content-Range like "bytes 0-131071/5012345". */
    private fun totalOf(headers: Map<String, List<String>>?): Long {
        val value = headers?.entries
            ?.firstOrNull { it.key.equals("Content-Range", ignoreCase = true) }
            ?.value?.firstOrNull() ?: return C.LENGTH_UNSET.toLong()
        val slash = value.lastIndexOf('/')
        if (slash < 0) return C.LENGTH_UNSET.toLong()
        return value.substring(slash + 1).trim().toLongOrNull() ?: C.LENGTH_UNSET.toLong()
    }
}

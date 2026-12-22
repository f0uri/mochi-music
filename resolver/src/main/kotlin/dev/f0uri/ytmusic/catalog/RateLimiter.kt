package dev.f0uri.ytmusic.catalog

/**
 * Deezer allows about 50 requests per 5 seconds per IP and answers with error code 4
 * ("Quota limit exceeded") past that. This keeps a burst of shelf loads under the line.
 */
class RateLimiter(
    private val permits: Int = 45,
    private val windowMs: Long = 5_000
) {
    private val stamps = ArrayDeque<Long>()

    @Synchronized
    fun acquire() {
        while (true) {
            val now = System.currentTimeMillis()
            while (stamps.isNotEmpty() && now - stamps.first() > windowMs) stamps.removeFirst()
            if (stamps.size < permits) {
                stamps.addLast(now)
                return
            }
            val waitMs = windowMs - (now - stamps.first()) + 5
            try {
                Thread.sleep(waitMs.coerceAtLeast(5))
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                return
            }
        }
    }
}

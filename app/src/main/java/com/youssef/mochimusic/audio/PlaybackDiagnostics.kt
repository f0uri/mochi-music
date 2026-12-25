package com.youssef.mochimusic.audio

/**
 * What the player was doing when a playback died.
 *
 * He reports that a song plays for a while and then cuts, every time, at a different point. That
 * is not a fixed expiry, and nothing here guesses at a cause: it records the variable parts so
 * the next report is evidence. Several failures are kept, not just the last one, because he will
 * play three songs and hit the cut three times.
 */
internal object PlaybackDiagnostics {

    private const val KEEP = 5

    private val records = ArrayDeque<String>()

    /**
     * The same records, on disk. He can copy them from the player, but a run that happens without
     * him has to leave them somewhere the gate can read: this file is what CI pulls.
     */
    @Volatile
    private var logFile: java.io.File? = null

    @Volatile private var deviceLogged = false

    /**
     * Test only: a new process starts with this false, and the test that pins the delivery bug has
     * to be able to say "this is the next launch" inside one process.
     */
    @androidx.annotation.VisibleForTesting
    internal fun forgetDeviceLineForTest() {
        deviceLogged = false
    }

    fun attach(context: android.content.Context) {
        logFile = java.io.File(context.applicationContext.filesDir, "playback-diagnostics.txt")
        // Once per process, and in both places: the file the gate pulls, and the log that leaves
        // the phone by itself. Every performance budget we have is a Pixel and his phone is a
        // Tecno, so a timing line without the device beside it cannot be read.
        if (!deviceLogged) {
            deviceLogged = true
            val line = deviceLine(context)
            record("device | $line")
            // The report is a different budget from the file: the Worker takes six reports an
            // hour per install, and a day of launching the app while testing would spend them on
            // this line and push a real failure behind a 429. So it goes out once per version -
            // and "gone out" now means delivered, not written. The local file still gets it every
            // process, so the copy text he pastes carries it either way.
            if (!com.youssef.mochimusic.data.ErrorLog.deviceLineDelivered(
                    context.applicationContext,
                    com.youssef.mochimusic.BuildConfig.VERSION_NAME,
                )
            ) {
                com.youssef.mochimusic.data.ErrorLog.record("device", line)
            }
        }
    }

    /**
     * The phone in one line. ActivityManager gives the real totals; Runtime.maxMemory is only the
     * heap this app was allowed, which on a low-memory device is the number that decides whether a
     * capture fits. Zeroes are honest here: a device that refuses getMemoryInfo reports 0.
     */
    private fun deviceLine(context: android.content.Context): String {
        val info = android.app.ActivityManager.MemoryInfo()
        val manager = context.getSystemService(android.content.Context.ACTIVITY_SERVICE)
            as? android.app.ActivityManager
        runCatching { manager?.getMemoryInfo(info) }
        val mb = 1024L * 1024L
        // The window the app is actually drawn into, not the panel: the difference is the system
        // bars, and it is the number a sheet's anchor is measured against. He has no computer and
        // cannot run `wm size`, so these five fields are how his device's geometry reaches us: an
        // emulator at "his size" disagrees with his phone about where the edit sheet sits, and no
        // amount of probing here can settle that.
        val metrics = context.resources.displayMetrics
        var wPx = metrics.widthPixels
        var hPx = metrics.heightPixels
        var navInset = -1
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            runCatching {
                val wm = context.getSystemService(android.view.WindowManager::class.java)
                val windowMetrics = wm?.currentWindowMetrics
                windowMetrics?.bounds?.let { bounds ->
                    wPx = bounds.width()
                    hPx = bounds.height()
                }
                windowMetrics?.windowInsets?.let { insets ->
                    navInset = insets.getInsets(android.view.WindowInsets.Type.navigationBars()).bottom
                }
            }
        }
        val density = if (metrics.density > 0f) metrics.density else 1f
        return "sdk=" + android.os.Build.VERSION.SDK_INT +
            " model=" + android.os.Build.MODEL.replace(' ', '_') +
            " device=" + android.os.Build.DEVICE.replace(' ', '_') +
            " totalMb=" + (info.totalMem / mb) +
            " availMb=" + (info.availMem / mb) +
            " heapMaxMb=" + (Runtime.getRuntime().maxMemory() / mb) +
            " lowRam=" + (manager?.isLowRamDevice ?: false) +
            " screenPx=" + wPx + "x" + hPx +
            " density=" + density +
            " dp=" + (wPx / density).toInt() + "x" + (hPx / density).toInt() +
            " navInsetBottomPx=" + navInset +
            " fontScale=" + context.resources.configuration.fontScale
    }

    @Synchronized
    fun record(entry: String) {
        records.addFirst(entry)
        while (records.size > KEEP) records.removeLast()
        runCatching { logFile?.appendText(entry + "\n") }
    }

    /** Newest first, as one block of text he can copy in a single tap. */
    @Synchronized
    fun text(): String =
        if (records.isEmpty()) "no playback failures recorded" else records.joinToString("\n\n")

    @Synchronized
    fun clear() = records.clear()
}

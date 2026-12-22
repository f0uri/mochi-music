package com.youssef.mochimusic

/**
 * Debug-only switches for the screenshot test. Nothing in a release build reads these: the
 * release APK has DEBUG false, so the flag is inert there.
 */
internal object DebugFlags {
    /** When true, the app opens signed in as the preview account so its UI can be photographed. */
    var previewAccount: Boolean = false
}

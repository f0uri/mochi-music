package com.youssef.mochimusic.data

import android.content.Context

/** Whether the entry screen has been shown once. It never comes back after that. */
internal object EntryGate {

    private const val PREFS = "entry"
    private const val KEY = "seen"

    fun seen(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun markSeen(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, true).apply()
    }
}

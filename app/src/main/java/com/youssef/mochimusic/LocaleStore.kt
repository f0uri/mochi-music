package com.youssef.mochimusic

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * The app language. Arabic is the default on a fresh install; the choice is
 * applied in attachBaseContext so the very first frame is already in the right
 * language and nothing flashes.
 */
internal object LocaleStore {

    private const val PREFS = "locale"
    private const val KEY = "language"

    const val ARABIC = "ar"
    const val ENGLISH = "en"

    fun read(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: ARABIC

    fun write(context: Context, language: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, language).apply()
    }

    fun wrap(context: Context, language: String): Context {
        val locale = Locale(language)
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return context.createConfigurationContext(config)
    }
}

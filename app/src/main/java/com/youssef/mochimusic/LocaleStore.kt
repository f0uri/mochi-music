package com.youssef.mochimusic

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * The app language.
 *
 * Fresh installs follow the phone: an Arabic phone gets the Arabic UI in RTL, anything else
 * gets English. The picker in the language sheet is an override, and once it has been used
 * the stored choice wins for good, so the app never argues with the person using it. The
 * choice is applied in attachBaseContext, so the very first frame is already in the right
 * language and nothing flashes.
 */
internal object LocaleStore {

    private const val PREFS = "locale"
    private const val KEY = "language"

    const val ARABIC = "ar"
    const val ENGLISH = "en"

    /** What the person picked, or null when they have never picked. */
    fun stored(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)

    /** What the app should use: the pick if there is one, otherwise the phone's language. */
    fun read(context: Context): String = stored(context) ?: systemLanguage(context)

    /**
     * The phone's own language, read from the context it is called with rather than from
     * Locale.getDefault(), because the default is rewritten when this app applies its own
     * configuration. The base context handed to attachBaseContext still carries the phone's
     * configuration, which is exactly what this needs.
     */
    fun systemLanguage(context: Context): String {
        val tag = runCatching {
            val locales = context.resources.configuration.locales
            if (locales.isEmpty) null else locales[0].language
        }.getOrNull() ?: Locale.getDefault().language
        return if (tag.equals(ARABIC, ignoreCase = true)) ARABIC else ENGLISH
    }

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

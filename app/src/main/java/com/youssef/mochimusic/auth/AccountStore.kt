package com.youssef.mochimusic.auth

import android.content.Context

/**
 * The signed-in account, on disk.
 *
 * It used to live only in a StateFlow, so it survived a rotation (same process) and vanished
 * with the process: leave the app long enough for Android to reclaim it and the next launch
 * opened on the entry screen as if he had never signed in. Nothing about the Google credential
 * was wrong; there was simply nothing to read back.
 *
 * What is kept is the identity the app shows and the handle it owns, not a token: the app has no
 * server-side session to keep alive, and the Google ID token is only needed at the moment of
 * sign-in. A future server call will ask Credential Manager again, silently.
 */
internal class AccountStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("auth", Context.MODE_PRIVATE)

    fun load(): Account? {
        val id = prefs.getString(KEY_ID, null) ?: return null
        val email = prefs.getString(KEY_EMAIL, null) ?: return null
        if (id.isBlank() || email.isBlank()) return null
        return Account(
            id = id,
            email = email,
            displayName = prefs.getString(KEY_NAME, null)?.takeIf { it.isNotBlank() }
                ?: email.substringBefore("@"),
            handle = prefs.getString(KEY_HANDLE, null)?.takeIf { it.isNotBlank() },
            // The last answer the service gave, not a default: an account that was never verified
            // has false here, and an answer that never arrived is false too.
            verified = prefs.getBoolean(KEY_VERIFIED, false),
        )
    }

    fun save(account: Account) {
        prefs.edit()
            .putString(KEY_ID, account.id)
            .putString(KEY_EMAIL, account.email)
            .putString(KEY_NAME, account.displayName)
            .putString(KEY_HANDLE, account.handle)
            .putBoolean(KEY_VERIFIED, account.verified)
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KEY_ID = "account.id"
        const val KEY_EMAIL = "account.email"
        const val KEY_NAME = "account.name"
        const val KEY_HANDLE = "account.handle"
        const val KEY_VERIFIED = "account.verified"
    }
}

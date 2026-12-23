package com.youssef.mochimusic.auth

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class Account(
    val id: String,
    val email: String,
    val displayName: String,
    /** The handle this account owns. Generated on first sign-in, then kept. */
    val handle: String? = null,
    /** The service's answer to "is this the owner". Never inferred on the client. */
    val verified: Boolean = false,
) {
    val initial: String get() = displayName.trim().take(1).ifBlank { "?" }
}

/**
 * Who is verified, and why.
 *
 * Verification used to be `handle == "f0uri"`, which verified everyone, because everyone was
 * given that handle. It is now the signed-in Google account matching the owner's, and nothing
 * else: no handle, no name and no client-side claim can stand in for it. It is still a local
 * comparison, so a patched build can fake it; only a server can make it proof.
 */
internal object Verification {
    /**
     * Nothing is verified from the client any more. The owner's address was hardcoded here,
     * which put his email in the source of every build and made the badge a local comparison a
     * patched APK could fake. The badge belongs to the identity service, which decides it
     * server-side; until the app is wired to it, no account is marked verified.
     */
    fun isVerified(account: Account?): Boolean = account?.verified == true
}

/**
 * Sign-in seam. The app never talks to a provider directly; it asks this for the
 * current account and for a sign-in attempt.
 *
 * [GoogleAuthGateway] is the real implementation and uses Credential Manager, so
 * the Google account sheet is drawn by the system over the app: no browser, no
 * Custom Tab, no WebView. [SignedOutAuthGateway] is the default when no client
 * ID is configured, so a build with no configuration still works and simply
 * stays signed out.
 */
internal interface AuthGateway {
    val account: StateFlow<Account?>

    /** Must be called with an Activity context: the system sheet needs a window. */
    suspend fun signIn(context: Context): Result<Account>

    /**
     * Asks the identity service again, silently, with a fresh token. The cached badge is what to
     * draw while this runs; a failure leaves it exactly as it was, so one bad moment cannot
     * leave him with a permanently wrong check.
     */
    suspend fun refreshVerification(context: Context) {}

    fun signOut()
}

internal class SignedOutAuthGateway : AuthGateway {
    private val state = MutableStateFlow<Account?>(null)
    override val account: StateFlow<Account?> = state.asStateFlow()

    override suspend fun signIn(context: Context): Result<Account> =
        Result.failure(IllegalStateException("Sign-in is not configured in this build"))

    override fun signOut() {
        state.value = null
    }
}

internal class GoogleAuthGateway(
    private val clientId: String,
    /**
     * Where the signed-in account is kept between launches. Null in previews and renders, which
     * have no process to lose.
     */
    private val store: AccountStore? = null,
) : AuthGateway {

    // Read back synchronously, before the first frame: an account that arrives a moment later
    // would flash the entry screen at someone who is signed in.
    private val state = MutableStateFlow(store?.load())
    override val account: StateFlow<Account?> = state.asStateFlow()

    /**
     * The Google ID token from the last sign-in, kept in memory only. It is what the identity
     * service authenticates with, and it is never written to disk: a stale token is useless and
     * a stored one is a secret with no reason to be there.
     */
    private var idToken: String? = null

    override suspend fun signIn(context: Context): Result<Account> = runCatching {
        val manager = CredentialManager.create(context)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val credential = manager.getCredential(context, request).credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleAccount = GoogleIdTokenCredential.createFrom(credential.data)
            idToken = googleAccount.idToken
            // One question to the service, not two: it answers the handle and the badge together.
            val identity = IdentityClient.identity(googleAccount.idToken)
            Account(
                id = googleAccount.uniqueId,
                email = googleAccount.id,
                displayName = googleAccount.displayName ?: googleAccount.id.substringBefore("@"),
                // The service owns the handle and the badge. No answer means the local
                // fallback handle and no badge; nothing is invented here.
                handle = identity?.handle,
                verified = identity?.verified ?: false,
            ).also {
                state.value = it
                store?.save(it)
            }
        } else {
            throw IllegalStateException("Unexpected credential type")
        }
    }.onFailure { Log.w("Auth", "Google sign-in did not complete", it) }

    override suspend fun refreshVerification(context: Context) {
        val manager = CredentialManager.create(context)
        val option = GetGoogleIdOption.Builder()
            // Silent: only an account this device has already used, chosen without a sheet.
            .setFilterByAuthorizedAccounts(true)
            .setAutoSelectEnabled(true)
            .setServerClientId(clientId)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = runCatching { manager.getCredential(context, request).credential }.getOrNull()
            ?: return
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return
        }
        val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
        idToken = token
        // Only a real answer changes what is drawn, and it carries the handle and the badge.
        val identity = IdentityClient.identity(token) ?: return
        val current = state.value ?: return
        val updated = current.copy(handle = identity.handle, verified = identity.verified)
        state.value = updated
        store?.save(updated)
    }

    override fun signOut() {
        state.value = null
        idToken = null
        store?.clear()
    }
}

/**
 * Static gateway used by the JVM renders so the signed-in state can be drawn
 * without a device, a Google account or a network.
 */
internal class PreviewAuthGateway(initial: Account? = null) : AuthGateway {
    private val state = MutableStateFlow(initial)
    override val account: StateFlow<Account?> = state.asStateFlow()

    override suspend fun signIn(context: Context): Result<Account> {
        val account = PreviewAccount
        state.value = account
        return Result.success(account)
    }

    override fun signOut() {
        state.value = null
    }
}

/**
 * The account the renders and the screenshot test sign in as. It is the owner's own account,
 * so the verified state is what gets photographed rather than a state nobody has.
 */
internal val PreviewAccount = Account(
    id = "preview-user",
    email = "preview@example.com",
    displayName = "Youssef Mansouri",
)

/** Picks the real gateway when a client ID is configured, the signed-out one otherwise. */
internal fun authGateway(clientId: String, store: AccountStore? = null): AuthGateway =
    if (clientId.isBlank()) SignedOutAuthGateway() else GoogleAuthGateway(clientId, store)

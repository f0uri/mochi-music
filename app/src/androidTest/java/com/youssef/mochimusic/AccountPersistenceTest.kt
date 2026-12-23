package com.youssef.mochimusic

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.youssef.mochimusic.auth.Account
import com.youssef.mochimusic.auth.AccountStore
import com.youssef.mochimusic.auth.GoogleAuthGateway
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * "I reopen the app and I am signed out."
 *
 * The account only ever lived in memory, which is why a rotation kept it (same process) and
 * leaving the app did not. There is no session token involved: what was missing was the identity
 * on disk. This proves a fresh store reads back what the last process wrote, that a gateway built
 * from it starts signed in, and that signing out removes it for good.
 */
@RunWith(AndroidJUnit4::class)
class AccountPersistenceTest {

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val store get() = AccountStore(context)

    @After
    fun cleanUp() {
        store.clear()
    }

    @Test
    fun anAccountSurvivesTheProcessThatSignedIn() {
        store.clear()
        store.save(
            Account(
                id = "google-123",
                email = "someone@example.com",
                displayName = "Youssef Mansouri",
                handle = "f0uri",
            ),
        )

        // A new store over the same preferences is what the next process sees.
        val reloaded = AccountStore(context).load()
        assertEquals("google-123", reloaded?.id)
        assertEquals("someone@example.com", reloaded?.email)
        assertEquals("Youssef Mansouri", reloaded?.displayName)
        assertEquals("f0uri", reloaded?.handle)

        val gateway = GoogleAuthGateway("client-id", AccountStore(context))
        assertEquals(
            "a signed-in account on disk still opened the app signed out",
            "google-123",
            gateway.account.value?.id,
        )
    }

    @Test
    fun signingOutClearsTheStoredAccount() {
        store.clear()
        val gateway = GoogleAuthGateway("client-id", AccountStore(context))
        store.save(Account(id = "google-9", email = "a@b.c", displayName = "A"))

        gateway.signOut()

        // This asserts the account store, which is what this class owns. The handle and name in
        // the library, the play log and the two picked pictures are cleared by the sign-out
        // action itself, in App.kt, and are not covered here.
        assertNull("the account came back after signing out", AccountStore(context).load())
    }
}

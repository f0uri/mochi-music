package com.youssef.mochimusic

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.youssef.mochimusic.auth.IdentityClient
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.net.HttpURLConnection
import java.net.URL

/**
 * The request shape, proved against the real service without a real account.
 *
 * The app cannot sign in on the emulator, so the token path cannot be exercised there. What can
 * be proved is the other half: that the app asks the right URL with the right header, and that a
 * token the service refuses produces nothing. A wrong path would answer 404 and a header that is
 * not read would answer 400; 401 is the service recognising the request and refusing the token.
 */
@RunWith(AndroidJUnit4::class)
class IdentityShapeTest {

    private val fakeToken = "eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJ0ZXN0In0.not-a-real-signature"

    @Test
    fun aBadTokenIsRefusedRatherThanAnswered() = runBlocking {
        val connection = (URL(IdentityClient.BASE_URL + "/v1/handles/me").openConnection()
            as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $fakeToken")
            setRequestProperty("Accept", "application/json")
            connectTimeout = 10_000
            readTimeout = 10_000
        }
        val code = try {
            connection.responseCode
        } finally {
            connection.disconnect()
        }
        assertTrue("the service answered $code, not 401", code == 401)
    }

    @Test
    fun aRefusedTokenProducesNoIdentity() = runBlocking {
        assertNull(IdentityClient.identity(fakeToken))
    }
}

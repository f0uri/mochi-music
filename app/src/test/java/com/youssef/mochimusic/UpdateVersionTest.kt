package com.youssef.mochimusic

import com.youssef.mochimusic.update.Updates
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The comparison that used to offer an update to a build that was already installed.
 *
 * "0.6.4-identity" split on dots gave 0, 6 and "4-identity", which dropped out as a number, so
 * the app read itself as 0.6 and the 0.6.4 tag looked newer. Every launch prompted.
 */
class UpdateVersionTest {

    @Test
    fun aSuffixCannotMakeTheSameVersionLookOlder() {
        assertFalse(Updates.isNewer("0.6.4", "0.6.4-identity"))
        assertFalse(Updates.isNewer("0.6.4-identity", "0.6.4"))
        assertFalse(Updates.isNewer("0.6.4", "0.6.4"))
    }

    @Test
    fun aRealNewerReleaseStillCounts() {
        assertTrue(Updates.isNewer("0.6.5", "0.6.4-identity"))
        assertTrue(Updates.isNewer("0.7", "0.6.4-identity"))
        assertTrue(Updates.isNewer("1.0.0", "0.9.9"))
    }

    @Test
    fun anOlderReleaseNeverPrompts() {
        assertFalse(Updates.isNewer("0.6.3", "0.6.4-identity"))
        assertFalse(Updates.isNewer("v0.6.3", "0.6.4-identity"))
    }

    @Test
    fun anUnreadableVersionNeverPrompts() {
        assertFalse(Updates.isNewer("nightly", "0.6.4-identity"))
        assertFalse(Updates.isNewer("0.6.4", "unknown"))
    }
}

package com.youssef.mochimusic

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.youssef.mochimusic.data.PlayLog
import com.youssef.mochimusic.data.clearPlayLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Library is this file and nothing else, so it has to be right on its own terms: newest
 * first, one entry per song, and cleared when the account goes. Nothing tested it before.
 */
@RunWith(AndroidJUnit4::class)
class PlayLogTest {

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun track(id: String, title: String, artist: String = "Artist " + id) =
        Track(id, title, artist, "Album", 180_000L, id.hashCode())

    @Test
    fun listeningIsRecordedNewestFirstAndOnlyOnce() {
        clearPlayLog(context)
        PlayLog.record(context, track("p1", "First"))
        PlayLog.record(context, track("p2", "Second"))
        PlayLog.record(context, track("p3", "Third"))

        val afterThree = PlayLog.recent(context)
        assertEquals("three listens should be three entries", 3, afterThree.size)
        assertEquals("the newest listen is not first", listOf("p3", "p2", "p1"), afterThree.map { it.id })
        assertEquals("the title did not survive", "Third", afterThree.first().title)
        assertEquals("the artist did not survive", "Artist p3", afterThree.first().artist)

        PlayLog.record(context, track("p1", "First"))
        val afterReplay = PlayLog.recent(context)
        assertEquals("a replay was added as a second entry", 3, afterReplay.size)
        assertEquals("a replay did not move to the top", listOf("p1", "p3", "p2"), afterReplay.map { it.id })

        clearPlayLog(context)
        assertTrue("signing out left the listening record behind", PlayLog.recent(context).isEmpty())
    }
}

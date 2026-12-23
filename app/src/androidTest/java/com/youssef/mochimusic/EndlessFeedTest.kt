package com.youssef.mochimusic

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.youssef.mochimusic.audio.PreviewPlayer
import com.youssef.mochimusic.data.HomeData
import com.youssef.mochimusic.data.Loadable
import com.youssef.mochimusic.data.MusicRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Home does not end.
 *
 * Two things have to be true for that: the pages keep coming, and a page never repeats what is
 * already on screen. The first half asks the catalog for three pages in a row and requires all
 * three to arrive with no album used twice; the second scrolls the real Home past where it used
 * to end and requires another shelf to appear. Nothing here asserts an end of list, because
 * there is none.
 */
@RunWith(AndroidJUnit4::class)
class EndlessFeedTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val tracks = (1..4).map { i ->
        Track("t$i", "Song $i", "Artist $i", "Album", 180_000L, i)
    }

    @Test
    fun pagesKeepComingAndNeverRepeat() {
        val repository = MusicRepository()
        val seen = mutableSetOf<String>()
        val sizes = mutableListOf<Int>()
        runBlocking {
            for (page in 0..2) {
                val items = repository.homePage(page, seeds = emptyList(), seen = seen)
                println("feed test: page $page -> " + items.map { it.title })
                assertTrue("page $page of the feed came back empty", items.isNotEmpty())
                val repeats = items.filter { it.id in seen }
                assertTrue("page $page repeated albums already on screen: $repeats", repeats.isEmpty())
                seen += items.map { it.id }
                sizes += items.size
            }
        }
        println("feed test: page sizes $sizes, distinct albums " + seen.size)
    }

    @Test
    fun homeAppendsAPageAfterItsOldEnd() {
        rule.setContent {
            MusicApp(
                player = PreviewPlayer(initialQueue = tracks),
                initialHome = Loadable.Ready(
                    HomeData(
                        shortcuts = tracks,
                        madeForYou = tracks.map {
                            AlbumUi(id = it.id, title = it.title, artist = it.artist, year = "2024", artSeed = it.artSeed)
                        },
                        topMixes = emptyList(),
                        newReleases = emptyList(),
                    ),
                ),
                dark = true,
                skipEntry = true,
                checkUpdates = false,
            )
        }
        rule.waitForIdle()
        // SectionLabel draws its text uppercased, so the plain string never matches on screen.
        val more = rule.activity.getString(R.string.section_more_for_you).uppercase()

        fun offset(): Float = rule.onAllNodes(hasScrollAction()).onFirst()
            .fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()

        val start = offset()
        // Past the end the old screen had: it was one shelf of four albums and nothing below.
        repeat(6) {
            rule.onAllNodes(hasScrollAction()).onFirst().performTouchInput { swipeUp() }
            rule.waitForIdle()
            Thread.sleep(700)
        }
        val shelves = rule.onAllNodesWithText(more).fetchSemanticsNodes().size
        val end = offset()
        println("feed test: scrolled $start -> $end, shelves appended: $shelves")
        assertTrue("Home did not scroll ($start -> $end)", end > start)
        assertTrue(
            "Home never appended another shelf after its old end (shelves=$shelves, offset=$start -> $end)",
            shelves >= 1,
        )
    }
}

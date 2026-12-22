package com.youssef.mochimusic

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.youssef.mochimusic.data.HomeData
import com.youssef.mochimusic.data.Loadable
import com.youssef.mochimusic.data.SearchData
import com.youssef.mochimusic.screens.HomeScreen
import com.youssef.mochimusic.screens.SearchScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ui.feice.mochi.theme.MochiTheme

/**
 * How many tracks reach the player when he taps a track in a real list.
 *
 * This goes through the screens themselves rather than calling the player, because the question
 * is not what next() does with a queue, it is what queue a real tap produces. If a tap hands
 * over a single track, next and previous are correctly wired and correctly do nothing, and the
 * fix belongs in the screen, not in the player.
 */
@RunWith(AndroidJUnit4::class)
class RealTapQueueTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val tracks = (1..5).map { i ->
        Track("t$i", "Title $i", "Artist $i", "Album", 180_000L, i)
    }

    @Test
    fun aSearchResultRowHandsTheWholeResultListToPlay() {
        var queueSize = -1
        var tappedId = ""
        rule.setContent {
            MochiTheme {
                SearchScreen(
                    query = "test",
                    onQueryChange = {},
                    state = Loadable.Ready(
                        SearchData(tracks = tracks, albums = emptyList(), artists = emptyList()),
                    ),
                    onPlay = { track, queue, _ ->
                        tappedId = track.id
                        queueSize = queue.size
                    },
                    onOpenAlbum = { _, _ -> },
                    onRetry = {},
                )
            }
        }
        rule.waitForIdle()
        rule.onAllNodesWithText("Title 3")[0].performClick()
        rule.waitForIdle()
        println("real tap queue: search row -> track=" + tappedId + " queueSize=" + queueSize)
        assertEquals("search tapped the wrong track", "t3", tappedId)
        assertEquals("search handed the player " + queueSize + " track(s), not the result list", 5, queueSize)
    }

    @Test
    fun aHomeShortcutTileHandsTheShortcutListToPlay() {
        var queueSize = -1
        rule.setContent {
            MochiTheme {
                HomeScreen(
                    state = Loadable.Ready(
                        HomeData(
                            shortcuts = tracks,
                            madeForYou = emptyList(),
                            topMixes = emptyList(),
                            newReleases = emptyList(),
                        ),
                    ),
                    washArt = null,
                    onPlay = { _, queue, _ -> queueSize = queue.size },
                    onOpenAlbum = { _, _ -> },
                    onRetry = {},
                )
            }
        }
        rule.waitForIdle()
        rule.onAllNodesWithText("Title 2")[0].performClick()
        rule.waitForIdle()
        println("real tap queue: home shortcut -> queueSize=" + queueSize)
        assertEquals("home handed the player " + queueSize + " track(s), not the shortcut list", 5, queueSize)
    }
}

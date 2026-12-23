package com.youssef.mochimusic

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.youssef.mochimusic.audio.PreviewPlayer
import com.youssef.mochimusic.data.HomeData
import com.youssef.mochimusic.data.Loadable
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Switching tabs and coming back keeps the tab where it was.
 *
 * The sheet's nav bar replaced the library's tab scaffold, which kept all three screens composed.
 * Ours draws one screen at a time, so each tab's scroll has to be held somewhere else. This
 * scrolls Home, leaves for Library, comes back, and fails unless Home is still scrolled.
 */
@RunWith(AndroidJUnit4::class)
class TabScrollTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val tracks = (1..8).map { i ->
        Track("t$i", "Song $i", "Artist $i", "Album", 180_000L, i)
    }

    private fun text(id: Int) = rule.activity.getString(id)

    // Home's list, tied by node identity. Before the switch it is the only list on screen, so its
    // semantics node id pins every later measurement to that same list: if the switch recreates
    // Home, the id is gone and the test says so rather than measuring whatever list is on screen.
    // This is what keeps the number Home's, so it cannot pass because another list happens to be
    // scrolled.
    private fun homeListNode(): SemanticsNode =
        rule.onAllNodes(hasScrollAction()).onFirst().fetchSemanticsNode()

    private fun offsetOf(node: SemanticsNode): Float =
        node.config[SemanticsProperties.VerticalScrollAxisRange].value()

    @Test
    fun aTabKeepsItsScrollAcrossASwitch() {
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
                initialLiked = Loadable.Ready(tracks),
                dark = true,
                skipEntry = true,
                checkUpdates = false,
            )
        }
        rule.waitForIdle()

        val home = homeListNode()
        val homeId = home.id
        val before = offsetOf(home)
        rule.onAllNodes(hasScrollAction()).onFirst().performTouchInput { swipeUp() }
        rule.waitForIdle()
        val scrolled = offsetOf(homeListNode())
        assertTrue("Home did not scroll at all ($before -> $scrolled)", scrolled > before)

        // The library's tab cell clears the drawn label from the merged tree and publishes the
        // same string as the tab's contentDescription, which is what a screen reader reads. The
        // label text still exists in the unmerged tree; the tab is found by the name it exposes.
        rule.onNodeWithContentDescription(text(R.string.tab_library)).performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription(text(R.string.tab_home)).performClick()
        rule.waitForIdle()

        val lists = rule.onAllNodes(hasScrollAction()).fetchSemanticsNodes()
        val afterNode = lists.firstOrNull { it.id == homeId }
        assertTrue(
            "Home's own list is gone after the switch: it was node $homeId, and the lists on " +
                "screen are ${lists.map { it.id to offsetOf(it) }}",
            afterNode != null,
        )
        val after = offsetOf(afterNode!!)
        assertTrue(
            "Home came back at the top: $scrolled before the switch, $after after",
            after >= scrolled - 1f,
        )
    }
}

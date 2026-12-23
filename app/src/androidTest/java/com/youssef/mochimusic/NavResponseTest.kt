package com.youssef.mochimusic

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.youssef.mochimusic.audio.PreviewPlayer
import com.youssef.mochimusic.auth.PreviewAccount
import com.youssef.mochimusic.auth.PreviewAuthGateway
import com.youssef.mochimusic.data.HomeData
import com.youssef.mochimusic.data.Loadable
import com.youssef.mochimusic.data.SearchData
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * "The nav buttons and the back button stop responding, when I am in some place."
 *
 * A page replaces the tab screen rather than covering it, so with the profile page open the bar
 * was drawn over a screen it could not affect: a tab tap changed a tab nothing could see, and the
 * buttons read as dead. Back was worse: a page is Compose state, not a navigation destination, so
 * the system back button popped the activity and left the app instead of closing the page.
 *
 * Both are driven here with real taps on the bar and a real back press, on the state he would be
 * in when it happens: a page open over the tabs.
 */
@RunWith(AndroidJUnit4::class)
class NavResponseTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val tracks = (1..4).map { i -> Track("n$i", "Song $i", "Artist $i", "Album", 180_000L, i) }

    private fun text(id: Int) = rule.activity.getString(id)

    private fun tagExists(tag: String): Boolean =
        rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    private fun exists(label: String): Boolean =
        rule.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()

    /**
     * The library's tab cell clears the drawn label from the merged tree and publishes the same
     * string as the tab's contentDescription, which is the name a screen reader reads out. The tab
     * is found by that name; the label text is only in the unmerged tree.
     */
    private fun tabExists(label: String): Boolean =
        rule.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(label: String, block: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 8_000L
        while (System.currentTimeMillis() < deadline) {
            rule.waitForIdle()
            if (block()) return
            Thread.sleep(100)
        }
        throw AssertionError("timed out waiting for $label")
    }

    private fun openAppOnTheProfilePage() {
        rule.setContent {
            MusicApp(
                player = PreviewPlayer(initialQueue = tracks),
                auth = PreviewAuthGateway(PreviewAccount),
                skipEntry = true,
                openProfilePageOnStart = true,
                checkUpdates = false,
                initialHome = Loadable.Ready(
                    HomeData(
                        shortcuts = tracks,
                        madeForYou = emptyList(),
                        topMixes = emptyList(),
                        newReleases = emptyList(),
                    ),
                ),
                initialSearch = Loadable.Ready(
                    SearchData(tracks = tracks, albums = emptyList(), artists = emptyList()),
                ),
            )
        }
        // The pencil is the page's marker: edit and share are in its sheet now, not in the body.
        waitFor("the profile page") { tagExists("profile_edit_top") }
    }

    @Test
    fun aTabTapLeavesThePageItIsDrawnOver() {
        openAppOnTheProfilePage()

        // The search field's own placeholder exists on the Search screen and nowhere else, so
        // this can only pass if the tab really changed. Both tab labels exist on every screen
        // and could not fail, so the tap goes to the tab by the name it exposes.
        assertFalse(
            "the search screen was already up before the tap",
            exists(text(R.string.search_placeholder)),
        )
        rule.onNodeWithContentDescription(text(R.string.tab_search)).performClick()
        rule.waitForIdle()

        assertFalse(
            "the bar is drawn over the page but tapping it left the page up",
            tagExists("profile_edit_top"),
        )
        assertTrue(
            "the search tab did not open",
            exists(text(R.string.search_placeholder)),
        )
    }

    @Test
    fun backClosesThePageInsteadOfTheApp() {
        openAppOnTheProfilePage()

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()

        assertFalse(
            "back left the page open instead of closing it",
            exists(text(R.string.profile_edit)),
        )
        assertTrue(
            "back closed the app instead of the page",
            tabExists(text(R.string.tab_home)) || tabExists(text(R.string.tab_search)),
        )
    }
}

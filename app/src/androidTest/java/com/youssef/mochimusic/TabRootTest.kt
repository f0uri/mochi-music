package com.youssef.mochimusic

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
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
 * His words: "when I go into some place and then press again to go to Library, Search or Home, it
 * stays in the same place."
 *
 * The bar's contract is that a tap on a tab lands on that tab's root. A page is Compose state drawn
 * above the tab, and the bar is drawn above the page, so a tap has to close the page it is drawn
 * over - on the tab you are already on as well as on another one, which is the case he is most
 * likely to hit now that the bar sits over every page.
 *
 * Driven with real taps on the bar, on the state he is in when it happens: a page open over a tab.
 */
@RunWith(AndroidJUnit4::class)
class TabRootTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val tracks = (1..4).map { i -> Track("r$i", "Song $i", "Artist $i", "Album", 180_000L, i) }

    private fun text(id: Int) = rule.activity.getString(id)

    private fun tagExists(tag: String): Boolean =
        rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    private fun exists(label: String): Boolean =
        rule.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(label: String, block: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 8_000L
        while (System.currentTimeMillis() < deadline) {
            rule.waitForIdle()
            if (block()) return
            Thread.sleep(100)
        }
        throw AssertionError("timed out waiting for $label")
    }

    /** The profile page open over Home, which is the state he described. */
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
        waitFor("the profile page") { tagExists("profile_edit_top") }
    }

    // The tab cells clear the drawn label from the merged tree and publish it as the tab's
    // contentDescription, so the tabs are found by that name.
    private fun tapTab(label: String) {
        rule.onNodeWithContentDescription(label).performClick()
        rule.waitForIdle()
    }

    @Test
    fun aTapOnAnotherTabClosesThePageAndLandsOnItsRoot() {
        openAppOnTheProfilePage()

        tapTab(text(R.string.tab_library))

        assertFalse(
            "the profile page is still up after a tap on the Library tab",
            tagExists("profile_edit_top"),
        )
        assertTrue(
            "the Library's own root is not on screen after a tap on the Library tab",
            exists(text(R.string.library_title)),
        )
    }

    @Test
    fun aTapOnTheTabThePageIsOpenOverClosesIt() {
        openAppOnTheProfilePage()

        // Home is the tab the profile page was opened from, so this is a tap on the tab already
        // selected: the tab index does not change and only the page has to close.
        tapTab(text(R.string.tab_home))

        assertFalse(
            "the profile page is still up after a tap on the Home tab it was opened from",
            tagExists("profile_edit_top"),
        )
        assertTrue(
            "Home's own root is not on screen after a tap on the Home tab",
            tagExists("home_settings"),
        )
    }
}

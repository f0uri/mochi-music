package com.youssef.mochimusic

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.click
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.youssef.mochimusic.audio.PreviewPlayer
import com.youssef.mochimusic.auth.PreviewAccount
import com.youssef.mochimusic.auth.PreviewAuthGateway
import com.youssef.mochimusic.data.Loadable
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Walks the screens this change adds, on the emulator, with real taps: the first-run screen,
 * guest entry, the account sheet, the profile page, all three tabs, an item's menu, and the
 * share sheet.
 *
 * These five screens had never run anywhere. A render failing on them is not evidence about a
 * phone, so this drives them the way a thumb would and fails on the first throw.
 */
@RunWith(AndroidJUnit4::class)
class IdentityFlowTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val tracks = (1..4).map { i ->
        Track("i$i", "Song $i", "Artist $i", "Album", 180_000L, i)
    }

    private fun text(id: Int) = rule.activity.getString(id)

    private fun waitFor(label: String, block: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 8_000L
        while (System.currentTimeMillis() < deadline) {
            rule.waitForIdle()
            if (block()) return
            Thread.sleep(100)
        }
        throw AssertionError("timed out waiting for $label")
    }

    private fun exists(label: String) = rule.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun theNewScreensOpenFromRealTaps() {
        rule.setContent {
            MusicApp(
                player = PreviewPlayer(initialQueue = tracks),
                auth = PreviewAuthGateway(PreviewAccount),
                initialHome = Loadable.Ready(
                    com.youssef.mochimusic.data.HomeData(
                        shortcuts = tracks,
                        madeForYou = emptyList(),
                        topMixes = emptyList(),
                        newReleases = emptyList(),
                    ),
                ),
                initialSearch = Loadable.Ready(
                    com.youssef.mochimusic.data.SearchData(
                        tracks = tracks,
                        albums = emptyList(),
                        artists = emptyList(),
                    ),
                ),
                initialLiked = Loadable.Ready(tracks),
                dark = false,
                forceEntry = true,
                checkUpdates = false,
            )
        }

        // 1. The first-run screen draws, and it is the first thing a new install sees.
        rule.waitForIdle()
        assertTrue("the entry screen did not draw", exists(text(R.string.entry_tagline)))

        // 2. Continue as guest is a real choice and it gets into the app.
        rule.onNodeWithText(text(R.string.entry_continue_guest)).performClick()
        waitFor("the entry screen to close") { !exists(text(R.string.entry_tagline)) }
        waitFor("home to draw") {
            rule.onAllNodesWithTag("home_settings").fetchSemanticsNodes().isNotEmpty()
        }

        // 3. The gear on Home opens the account sheet.
        rule.onNodeWithTag("home_settings").performTouchInput { click() }
        waitFor("the account sheet") { exists(text(R.string.account_title)) }

        // 4. The account row opens the profile page.
        rule.onAllNodesWithText("Youssef", substring = true)[0].performTouchInput { click() }
        waitFor("the profile page") { exists(text(R.string.profile_share)) }

        // 5. Each of the three tabs draws its own content.
        rule.onNodeWithTag("tab_liked").performClick()
        waitFor("the liked grid") { exists("Song 1") }
        rule.onNodeWithTag("tab_reposted").performClick()
        waitFor("the reposted empty state") { exists(text(R.string.profile_empty_reposted)) }
        rule.onNodeWithTag("tab_published").performClick()
        waitFor("the published empty state") { exists(text(R.string.profile_publish_song)) }

        // 6. An item's menu opens, and Repost marks the item and says who reposted it.
        rule.onNodeWithTag("tab_liked").performClick()
        waitFor("the liked grid again") { exists("Song 1") }
        // The sheet lets the grid run under the bar (A-64 draws posters behind it), so on this
        // page the first row's overflow button can sit behind the bar and a tap there belongs to
        // the bar. Scroll the page up the way a thumb would, then tap.
        val beforeTap = rule.onAllNodesWithTag("poster_menu")[0].fetchSemanticsNode().boundsInRoot
        rule.onRoot().performTouchInput { swipeUp() }
        rule.waitForIdle()
        val afterSwipe = rule.onAllNodesWithTag("poster_menu")[0].fetchSemanticsNode().boundsInRoot
        println("MOCHI bounds before=$beforeTap afterSwipe=$afterSwipe root=${rule.onRoot().fetchSemanticsNode().boundsInRoot}")
        rule.onAllNodesWithTag("poster_menu")[0].performTouchInput { click() }
        rule.waitForIdle()
        println(
            "MOCHI afterTap repost=${exists(text(R.string.menu_repost))} " +
                "like=${exists(text(R.string.menu_like))} save=${exists(text(R.string.menu_save))}",
        )
        waitFor("the item menu") { exists(text(R.string.menu_repost)) }
        rule.onNodeWithText(text(R.string.menu_repost)).performClick()
        waitFor("the reposted line") { exists(text(R.string.profile_reposted_by)) }

        // 7. The share sheet opens from the profile and says what leaves the phone.
        rule.onNodeWithText(text(R.string.profile_share)).performClick()
        waitFor("the share sheet") { exists(text(R.string.share_title)) }
        assertTrue("the share sheet does not name the link", exists(text(R.string.share_copy_link)))
        rule.onNodeWithText(text(R.string.share_copy_link)).performClick()
        rule.waitForIdle()
    }
}

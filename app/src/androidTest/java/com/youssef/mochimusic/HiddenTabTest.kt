package com.youssef.mochimusic

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.youssef.mochimusic.audio.PreviewPlayer
import com.youssef.mochimusic.auth.PreviewAccount
import com.youssef.mochimusic.auth.PreviewAuthGateway
import com.youssef.mochimusic.data.HomeData
import com.youssef.mochimusic.data.Loadable
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The three tab screens stay composed while another tab is open, which is what keeps a scroll
 * position from being lost to a tear-down. That is only safe while a hidden screen is genuinely
 * hidden, and "genuinely hidden" is four separate mechanisms that a later refactor can quietly
 * take away. This is the test that notices: the hidden screen is not in the semantics tree, and a
 * tap where its content sits does not reach it.
 *
 * Only the parts a test can see are asserted here. That it is not drawn and does not page are
 * properties of the drawing and of the feed, not of the semantics tree.
 */
@RunWith(AndroidJUnit4::class)
class HiddenTabTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    // A title that appears on Home and nowhere else, so finding it after the switch means the
    // hidden Home screen is still answering.
    private val marker = "Hidden Marker"
    private val tracks = listOf(Track("hidden-1", marker, "Artist", "Album", 180_000L, 1))

    private fun text(id: Int) = rule.activity.getString(id)

    private fun count(label: String) =
        rule.onAllNodesWithText(label).fetchSemanticsNodes().size

    @Test
    fun aHiddenTabIsOutOfTheTreeAndTakesNoTaps() {
        rule.setContent {
            MusicApp(
                player = PreviewPlayer(initialQueue = tracks),
                auth = PreviewAuthGateway(PreviewAccount),
                skipEntry = true,
                checkUpdates = false,
                initialHome = Loadable.Ready(
                    HomeData(
                        shortcuts = tracks,
                        madeForYou = emptyList(),
                        topMixes = emptyList(),
                        newReleases = emptyList(),
                    ),
                ),
            )
        }
        rule.waitForIdle()
        Thread.sleep(1_000)
        assertTrue(
            "Home's own content is not on screen to begin with, so this test would prove nothing",
            count(marker) > 0,
        )

        rule.onNodeWithContentDescription(text(R.string.tab_library)).performClick()
        rule.waitForIdle()
        Thread.sleep(1_000)

        assertTrue(
            "Home's content is still in the semantics tree while Library is the tab on screen: " +
                "the hidden screen is not hidden",
            count(marker) == 0,
        )

        // A tap in the middle of the page, where a Home tile sits. The hidden screen must not
        // receive it: nothing may change, and the tab must still be Library.
        rule.onRoot().performTouchInput { click(Offset(width / 2f, height * 0.45f)) }
        rule.waitForIdle()
        Thread.sleep(500)

        assertTrue(
            "a tap on the Library screen reached the hidden Home screen: it is back in the tree",
            count(marker) == 0,
        )
        assertTrue(
            "the tab changed under a tap that should have landed on the Library screen",
            count(text(R.string.library_title)) > 0,
        )
    }
}

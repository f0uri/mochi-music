package com.youssef.mochimusic

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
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

    // Home's own list, found by a section only Home draws: the library scaffold keeps a tab you
    // have visited in composition, so "the first scrollable on screen" is not necessarily Home's.
    // Unmerged: in the merged tree the labels are folded into the list itself and there is no
    // descendant left to match on, which is why the tagged and the merged attempts found nothing.
    private fun homeList() = rule
        .onAllNodes(
            // Section labels are drawn upper-cased, so the text on screen is not the string
            // resource's own case.
            hasScrollAction() and
                hasAnyDescendant(hasText(text(R.string.section_made_for_you), ignoreCase = true)),
            useUnmergedTree = true,
        )
        .onFirst()

    private fun homeScrollOffset(): Float =
        homeList().fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()

    private fun everyScrollOffset(): List<Float?> =
        rule.onAllNodes(hasScrollAction()).fetchSemanticsNodes().map { node ->
            node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.value()
        }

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

        val before = homeScrollOffset()
        homeList().performTouchInput { swipeUp() }
        rule.waitForIdle()
        val scrolled = homeScrollOffset()
        assertTrue("Home did not scroll at all ($before -> $scrolled)", scrolled > before)

        // The library's tab cell clears the drawn label from the merged tree and publishes the
        // same string as the tab's contentDescription, which is what a screen reader reads. The
        // label text still exists in the unmerged tree; the tab is found by the name it exposes.
        rule.onNodeWithContentDescription(text(R.string.tab_library)).performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription(text(R.string.tab_home)).performClick()
        rule.waitForIdle()

        val after = homeScrollOffset()
        assertTrue(
            "Home came back at the top: $scrolled before the switch, $after after. " +
                "Every scrollable on screen, in tree order: ${everyScrollOffset()}",
            after >= scrolled - 1f,
        )
    }
}

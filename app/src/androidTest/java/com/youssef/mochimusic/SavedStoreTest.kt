package com.youssef.mochimusic

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.youssef.mochimusic.audio.PreviewPlayer
import com.youssef.mochimusic.auth.PreviewAccount
import com.youssef.mochimusic.auth.PreviewAuthGateway
import com.youssef.mochimusic.data.HomeData
import com.youssef.mochimusic.data.Loadable
import com.youssef.mochimusic.data.SavedStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Saving a track, seeing it in the profile's Saved tab, and taking it out again.
 *
 * The store half is the record; the screen half is the tab he asked for. Both are needed: a tab
 * that reads a store nobody writes, or a store nothing shows, is the same dead control.
 */
@RunWith(AndroidJUnit4::class)
class SavedStoreTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val tracks = (1..4).map { i -> Track("s$i", "Saved $i", "Artist $i", "Album", 180_000L, i) }

    @Test
    fun theStoreSavesAndRemoves() {
        val track = tracks.first()
        SavedStore.toggle(context, track)
        assertTrue("the track was not saved", track.id in SavedStore.ids(context))
        val afterAdd = SavedStore.saved(context).first { it.id == track.id }
        assertEquals("the saved track lost its title", track.title, afterAdd.title)

        SavedStore.toggle(context, track)
        assertTrue("saving twice did not remove it", track.id !in SavedStore.ids(context))
    }

    @Test
    fun theSavedTabDrawsWhatTheStoreHolds() {
        val track = tracks.first()
        if (track.id !in SavedStore.ids(context)) SavedStore.toggle(context, track)
        rule.setContent {
            MusicApp(
                player = PreviewPlayer(initialQueue = tracks),
                initialHome = Loadable.Ready(
                    HomeData(shortcuts = tracks, madeForYou = emptyList(), topMixes = emptyList(), newReleases = emptyList()),
                ),
                initialLiked = Loadable.Ready(tracks),
                dark = true,
                skipEntry = true,
                checkUpdates = false,
                // The profile page is only drawn for a signed-in account, so without this the page
                // never opens and this test waits for a tab that could not be on screen. That is
                // how he sees it too: the profile is behind the account.
                auth = PreviewAuthGateway(PreviewAccount),
                openProfilePageOnStart = true,
            )
        }
        rule.waitForIdle()
        Thread.sleep(1_500)
        // The strip is the library's own tab bar, which publishes each cell by its label rather
        // than by a test tag: the tab is found the way a screen reader names it.
        val savedLabel = rule.activity.getString(R.string.profile_tab_saved)
        fun savedTabs() = rule.onAllNodesWithContentDescription(savedLabel).fetchSemanticsNodes().size
        // This configuration opens the profile page on start; if it did not, go there from Home.
        var waited = 0
        while (savedTabs() == 0 && waited < 5_000) {
            Thread.sleep(500)
            waited += 500
        }
        if (savedTabs() == 0) {
            runCatching { rule.onNodeWithTag("home_settings").performClick() }
            rule.waitForIdle()
            Thread.sleep(1_000)
        }
        val empty = rule.activity.getString(R.string.profile_empty_saved)
        val tabs = savedTabs()
        assertTrue("the Saved tab is not on screen after waiting and trying Home: $tabs matches", tabs > 0)
        rule.onNodeWithContentDescription(savedLabel).performClick()
        rule.waitForIdle()
        Thread.sleep(500)
        val emptyShown = rule.onAllNodesWithText(empty).fetchSemanticsNodes().isNotEmpty()
        val trackShown = rule.onAllNodesWithText(track.title).fetchSemanticsNodes().isNotEmpty()
        println("saved test: empty=$emptyShown track=$trackShown")
        assertTrue("the Saved tab showed its empty state while the store held a track", trackShown && !emptyShown)
        SavedStore.toggle(context, track)
    }
}

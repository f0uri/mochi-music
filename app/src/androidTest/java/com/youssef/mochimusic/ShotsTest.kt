package com.youssef.mochimusic

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.youssef.mochimusic.audio.PlaybackHolder
import com.youssef.mochimusic.components.loadWashArt
import com.youssef.mochimusic.data.MusicRepository
import kotlinx.coroutines.runBlocking
import java.io.File
import org.junit.Rule
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * One screenshot of the installed app, chosen by instrumentation arguments.
 *
 * `-e shot entry|profile -e lang en|ar`. Each run is a cold process with one language and one
 * screen, because two passes in one process was how an Arabic frame ended up under an English
 * name. The picture is the platform's own screen capture.
 */
@RunWith(AndroidJUnit4::class)
class ShotsTest {

    private val args get() = InstrumentationRegistry.getArguments()
    private val what get() = args.getString("shot") ?: "profile"
    private val lang get() = args.getString("lang") ?: "en"

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    /** What this picture must contain: the page's own title, when the page has one. */
    private var expectedText: String? = null

    /** For the populated profile shot: a title that must be on the grid. */
    private var seededTitle: String? = null

    /** What it must not contain: words that only the tab screen underneath says. */
    private var forbiddenText: List<String> = emptyList()

    @get:Rule(order = 0)
    val prepare: org.junit.rules.ExternalResource = object : org.junit.rules.ExternalResource() {
        override fun before() {
            DebugFlags.previewAccount = true
            DebugFlags.forceEntry = what == "entry"
            DebugFlags.forceHome = what == "home"
            // The album page opens on launch with a real album from the catalog, so the shot
            // needs no taps and no playback: the page supplies its own cover to the wash.
            DebugFlags.openGenre = if (what == "genre") BrowseCategories.firstOrNull() else null
            DebugFlags.openArtist = if (what == "artist") {
                runBlocking {
                    runCatching {
                        val page = MusicRepository().home()
                        val name = page.madeForYou.firstOrNull()?.artist ?: return@runCatching null
                        MusicRepository().search(name).artists.firstOrNull()
                    }.getOrNull()
                }
            } else {
                null
            }
            DebugFlags.openAlbumId = if (what == "album" || what == "album-scrolled") {
                runBlocking {
                    runCatching { MusicRepository().home().madeForYou.firstOrNull()?.id }.getOrNull()
                }
            } else {
                null
            }
            // The tab screens the gate photographs: which tab, what the search field holds,
            // which library segment and whether it is a grid. All inert outside debug builds.
            DebugFlags.initialTab = when (what) {
                "search", "results" -> 1
                "library-list", "library-grid" -> 2
                else -> 0
            }
            DebugFlags.initialQuery = if (what == "results") "tame impala" else ""

            // A page shot must be that page and nothing else. The greetings belong to Home, so
            // any of them on an album, artist or genre picture means the tab screen is in the
            // frame, which is what the artist, album and genre shots were doing.
            if (what == "album" || what == "artist" || what == "genre") {
                forbiddenText = listOf("Good morning", "Good afternoon", "Good evening")
            }
            if (what == "home") {
                // The player is a full-screen page over the tab. If it is in the frame, this is
                // not a picture of Home and the shot fails instead of being published under the
                // wrong name - which is exactly what happened at 10:54 today.
                forbiddenText = listOf(context.getString(R.string.playing_from))
            }
            if (what == "album") {
                expectedText = runBlocking {
                    runCatching { MusicRepository().home().madeForYou.firstOrNull()?.title }.getOrNull()
                }
            }
            if (what == "artist") {
                expectedText = runBlocking {
                    runCatching {
                        val name = MusicRepository().home().madeForYou.firstOrNull()?.artist
                            ?: return@runCatching null
                        MusicRepository().search(name).artists.firstOrNull()?.name
                    }.getOrNull()
                }
            }
            if (what == "results") {
                expectedText = "tame impala"
            }
            DebugFlags.librarySegment = if (what.startsWith("library")) 1 else 0
            DebugFlags.libraryGrid = what == "library-grid"
            DebugFlags.openShare = what == "share"
            // The account sheet, in the state he is actually in (signed in) and as a guest. It was
            // never photographed, which is how it shipped with rows missing.
            DebugFlags.openAccount = what == "account" || what == "account-guest"
            DebugFlags.openMenu = what == "menu"
            DebugFlags.openPlayer = what == "player"
            // The two sheets that were never photographed: the edit-profile sheet he found
            // untouched, and the language sheet.
            DebugFlags.openEditProfile = what == "edit"
            DebugFlags.openLanguage = what == "language"
            // The order of badge, emoji and name is what he reported, and the preview account has
            // neither a badge nor an emoji. The name ends with the droplet on purpose: a trailing
            // emoji is the case bidi used to move to the wrong end.
            DebugFlags.previewDisplayName =
                if (what == "profile-badge") "Youssef Mansouri \uD83D\uDCA7" else null
            DebugFlags.previewVerified = what == "profile-badge"
            if (what == "account-guest") DebugFlags.previewAccount = false
            // Page shots run over the leak sentinel: if any of them shows magenta, the page is
            // not opaque and check-shots.py fails the job.
            // Pages only: a sheet is translucent over the page behind it by design, so the
            // sentinel would be visible through the sheet's own dim and mean nothing.
            DebugFlags.leakSentinel = what == "album" || what == "artist" || what == "genre" ||
                what == "profile" || what == "profile-grid"
            // The profile page with its grid populated has never been photographed: every profile
            // shot so far is an empty profile. The likes live in the library's own store, so the
            // shot seeds that store before the activity is created, with real catalog ids the
            // page can then read back.
            if (what == "profile-grid") {
                val ids = runBlocking {
                    runCatching { MusicRepository().search("tame impala").tracks.take(6).map { it.id } }
                        .getOrDefault(emptyList())
                }
                seededTitle = runBlocking {
                    runCatching { MusicRepository().search("tame impala").tracks.firstOrNull()?.title }
                        .getOrNull()
                }
                context.getSharedPreferences("library", android.content.Context.MODE_PRIVATE)
                    .edit().putStringSet("liked", ids.toSet()).apply()
            }
            // The Library is the play log now, and an emulator that has played nothing would
            // photograph an empty screen. The log is seeded with real catalog tracks and the
            // shot asserts one of their titles is on screen, so an empty Library fails.
            if (what == "library-list" || what == "library-grid") {
                val seeded = runBlocking {
                    runCatching { MusicRepository().search("tame impala").tracks.take(6) }
                        .getOrDefault(emptyList())
                }
                context.getSharedPreferences("play_log", android.content.Context.MODE_PRIVATE)
                    .edit().clear().apply()
                seeded.forEach { com.youssef.mochimusic.data.PlayLog.record(context, it) }
                expectedText = seeded.lastOrNull()?.title
            }
            // A real cover behind the header, because the header's glass is judged against what is
            // behind it: on a bare wash the white glass controls are nearly invisible and the shot
            // says nothing about the app he will actually see.
            // The empty state is what a new account sees, so it gets its own shot: the same page
            // with no cover at all, which is how the app opens for him the first time.
            if (what == "profile-nocover") {
                runCatching { com.youssef.mochimusic.data.ProfileImages(context).clear() }
            }
            if (what == "profile" || what == "profile-grid" || what == "profile-actions" ||
                what == "profile-brightcover"
            ) {
                runCatching {
                    // Per shot, not one shared file: the bright-cover shot reused the dark cover
                    // an earlier shot had written into the same cache and photographed it, so the
                    // pale case was never actually photographed.
                    val file = java.io.File(context.cacheDir, "shot-cover-$what.png")
                    // Always rewritten: a stale file from an earlier run is how the bright-cover
                    // shot ended up photographed with a dark cover, and then with no cover at all.
                    file.delete()
                    if (true) {
                        val bitmap = android.graphics.Bitmap.createBitmap(1080, 620, android.graphics.Bitmap.Config.ARGB_8888)
                        val canvas = android.graphics.Canvas(bitmap)
                        val paint = android.graphics.Paint()
                        // A pale cover for one shot: the name over a near-white photograph is the
                        // case where a fade that is only decorative loses the name, so it is
                        // photographed rather than assumed.
                        val colours = if (what == "profile-brightcover") {
                            intArrayOf(
                                android.graphics.Color.rgb(246, 242, 232),
                                android.graphics.Color.rgb(232, 236, 244),
                                android.graphics.Color.rgb(250, 248, 246),
                            )
                        } else {
                            intArrayOf(
                                android.graphics.Color.rgb(28, 32, 88),
                                android.graphics.Color.rgb(120, 40, 140),
                                android.graphics.Color.rgb(220, 96, 64),
                            )
                        }
                        paint.shader = android.graphics.LinearGradient(
                            0f, 0f, 1080f, 620f,
                            colours,
                            null,
                            android.graphics.Shader.TileMode.CLAMP,
                        )
                        canvas.drawRect(0f, 0f, 1080f, 620f, paint)
                        file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                    }
                    com.youssef.mochimusic.data.ProfileImages(context)
                        .saveCover(context, android.net.Uri.fromFile(file))
                }
            }
            LocaleStore.write(context, if (lang == "ar") LocaleStore.ARABIC else LocaleStore.ENGLISH)
        }

        override fun after() {
            DebugFlags.previewAccount = false
            DebugFlags.forceEntry = false
            DebugFlags.forceHome = false
            DebugFlags.openAlbumId = null
            DebugFlags.openArtist = null
            DebugFlags.openGenre = null
            DebugFlags.openShare = false
            DebugFlags.openAccount = false
            DebugFlags.openMenu = false
            DebugFlags.openPlayer = false
            DebugFlags.openEditProfile = false
            DebugFlags.openLanguage = false
            DebugFlags.previewDisplayName = null
            DebugFlags.previewVerified = false
            DebugFlags.initialTab = 0
            DebugFlags.initialQuery = ""
            DebugFlags.librarySegment = 0
            DebugFlags.libraryGrid = false
            DebugFlags.leakSentinel = false
        }
    }

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    private fun mode(): String {
        val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        return if (night) "dark" else "light"
    }

    @Test
    fun photograph() {
        val label: String? = when (what) {
            "entry" -> context.getString(R.string.entry_continue_guest)
            // Home is the only screen whose wash carries artwork, so it is the one that shows
            // whether the glass is actually frosting it. The tab label is always there; the
            // catalog needs a moment after it.
            "home" -> context.getString(R.string.tab_home)
            // These pages cover the tab bar, so wait on nothing and let them settle instead.
            "album", "artist", "genre" -> null
            // The tab screens are identified by the app's own tab labels, but the shot is of the
            // page, so nothing is waited on here: the settle below is the wait.
            "search", "results", "library-list", "library-grid", "share" -> null
            // The profile page no longer carries a Share row (both actions moved under the
            // pencil), so these wait on nothing and the settle below is the wait. The sheet shot
            // waits on its own first row instead.
            "profile", "profile-grid", "profile-nocover", "profile-brightcover",
            "profile-badge", "edit-art" -> null
            // The two sheets wait on their own titles, so a shot of an empty sheet fails instead
            // of photographing nothing.
            "edit" -> context.getString(R.string.edit_profile_title)
            "language" -> context.getString(R.string.language_title)
            "profile-actions" -> context.getString(R.string.profile_edit)
            // The account sheet: wait for the language row, one of the three that was missing on
            // his phone. If the rows are not there the shot fails instead of photographing an
            // empty sheet.
            "account", "account-guest" -> context.getString(R.string.language_title)
            else -> context.getString(R.string.profile_tab_liked)
        }
        if (label != null) {
            val deadline = System.currentTimeMillis() + 12_000L
            while (System.currentTimeMillis() < deadline) {
                rule.waitForIdle()
                if (rule.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()) break
                Thread.sleep(150)
            }
        }
        rule.waitForIdle()
        if (what == "album" || what == "artist" || what == "genre") {
            // The catalog read is what the page waits on; give it time and then let it settle.
            Thread.sleep(6_000)
        } else if (what == "results" || what == "library-list" || what == "library-grid") {
            // A catalog read stands behind each of these: results for the query, and Home's
            // albums for the library's albums segment.
            Thread.sleep(7_000)
        } else if (what == "profile-grid") {
            // Each liked track is read back through the catalog, so the grid fills a beat later.
            Thread.sleep(7_000)
            val title = seededTitle
            assertTrue(
                "profile-grid: the liked grid did not fill, so this shot proves nothing",
                title != null && rule.onAllNodesWithText(title, substring = true)
                    .fetchSemanticsNodes().isNotEmpty(),
            )
        } else if (what == "profile-actions") {
            // Open it the way he does: the pencil, then wait for the menu's own first row. The
            // launch flag this used to use is gone, because the menu is the page's own surface now.
            // performClick, not a raw click inside performTouchInput: this Compose version has
            // no click() in the touch scope, and the unresolved reference kept the whole
            // instrumented source set from compiling, which is why no gate has run a test since.
            rule.onAllNodesWithTag("profile_edit_top")[0].performClick()
            rule.waitForIdle()
            val deadline = System.currentTimeMillis() + 8_000L
            while (System.currentTimeMillis() < deadline) {
                rule.waitForIdle()
                if (rule.onAllNodesWithText(context.getString(R.string.profile_edit))
                        .fetchSemanticsNodes().isNotEmpty()
                ) {
                    break
                }
                Thread.sleep(150)
            }
            Thread.sleep(1_000)
        } else if (what == "search" || what == "share") {
            Thread.sleep(1_500)
        } else if (what == "album-scrolled") {
            // The album page photographed after a scroll, so a track row is actually under the
            // bar: the point of the picture is the glass pane over moving content, and at the
            // top of the page there is nothing under the bar to see.
            Thread.sleep(1_500)
            val device = androidx.test.uiautomator.UiDevice.getInstance(
                InstrumentationRegistry.getInstrumentation(),
            )
            // Not from 1900: that is inside the system's gesture area, so the swipe went home and
            // the picture was of the launcher rather than the album. Start well inside the page.
            device.swipe(540, 1500, 540, 600, 24)
            Thread.sleep(1_200)
        } else if (what == "edit-art") {
            // The sheet's glass can only be judged over something. On an empty page its pane is
            // the page's own pale wash and proves nothing - which is exactly the flat light sheet
            // he caught. So the grid is scrolled up first and the sheet is opened over the posters
            // with the pencil, the way it opens for him on a profile he has scrolled.
            Thread.sleep(1_500)
            val device = androidx.test.uiautomator.UiDevice.getInstance(
                InstrumentationRegistry.getInstrumentation(),
            )
            // A gentle swipe, not a full page: the pencil lives in the header, and the first
            // attempt scrolled it off the screen, so the click never happened and the shot failed
            // with the page underneath - which is the failure it was built to catch, working.
            device.swipe(540, 1400, 540, 980, 20)
            Thread.sleep(1_200)
            val pencils = rule.onAllNodesWithTag("profile_edit_top").fetchSemanticsNodes()
            assertTrue("edit-art: the pencil is not on screen after the swipe", pencils.isNotEmpty())
            // The pencil opens a menu, and the sheet is behind the menu's own first row. Tapping
            // the pencil and waiting for the sheet's title was the whole failure: the tap landed,
            // the menu opened, and nothing ever asked for the row that opens the sheet.
            rule.onAllNodesWithTag("profile_edit_top")[0].performClick()
            val menuDeadline = System.currentTimeMillis() + 8_000L
            while (System.currentTimeMillis() < menuDeadline) {
                rule.waitForIdle()
                if (rule.onAllNodesWithTag("profile_edit_row").fetchSemanticsNodes().isNotEmpty()) break
                Thread.sleep(150)
            }
            assertTrue(
                "edit-art: the pencil's menu did not open after the swipe",
                rule.onAllNodesWithTag("profile_edit_row").fetchSemanticsNodes().isNotEmpty(),
            )
            rule.onAllNodesWithTag("profile_edit_row")[0].performClick()
            val deadline = System.currentTimeMillis() + 8_000L
            while (System.currentTimeMillis() < deadline) {
                rule.waitForIdle()
                if (rule.onAllNodesWithText(context.getString(R.string.edit_profile_title))
                        .fetchSemanticsNodes().isNotEmpty()
                ) {
                    break
                }
                Thread.sleep(150)
            }
            Thread.sleep(800)
            // A shot named for the sheet that shows the page underneath is the same lie as a Home
            // shot that shows the player, so this fails rather than publishing it.
            assertTrue(
                "edit-art: the edit sheet did not open over the grid",
                rule.onAllNodesWithText(context.getString(R.string.edit_profile_title))
                    .fetchSemanticsNodes().isNotEmpty(),
            )
        } else if (what == "player") {
            // The player needs something playing: its wash is the cover and its controls are the
            // live ones. Same bright track as Home, for the same reason.
            startABrightTrack()
            Thread.sleep(2_500)
        } else if (what == "home") {
            // Home is the tab, and nothing else. This used to start a bright track so the wash
            // behind the cards had colour, but playing a track opens the player, and on a runner
            // where the resolver is bot-gated the picture that came back named "home" was the
            // player's error screen: a shot whose name lies is worse than a missing shot, because
            // it is what a release is judged on. The mini player needs playback and cannot be
            // photographed here at all, which is recorded in PARITY rather than faked.
            Thread.sleep(2_500)
        } else {
            Thread.sleep(800)
        }
        expectedText?.let { text ->
            val seen = rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
            assertTrue("$what: expected to find '$text' on this screen and did not", seen)
        }
        forbiddenText.forEach { text ->
            val seen = rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
            assertTrue("$what: '$text' belongs to the tab screen and is in this picture", !seen)
        }
        // The cover is read from disk by the app after it composes, so a capture taken straight
        // after the save photographs the page before its cover exists - which is exactly the
        // bright-cover shot the reviewer asked for, arriving with no cover on it.
        rule.waitForIdle()
        Thread.sleep(2_500)
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            ?: throw AssertionError("the device refused a screenshot")
        File(context.filesDir, "shot-$what-$lang-${mode()}.png").outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
    }

    /** Plays the shortcut on Home whose cover is brightest, so the wash behind it has colour. */
    private fun startABrightTrack() {
        val notes = StringBuilder()
        val track = runBlocking {
            val page = runCatching { MusicRepository().home() }
            page.exceptionOrNull()?.let { notes.appendLine("catalog failed: $it") }
            val data = page.getOrNull() ?: return@runBlocking null
            notes.appendLine("shortcuts: ${data.shortcuts.size}")
            val scored = data.shortcuts.map { track -> track to brightnessOf(track.artUrl) }
            scored.maxByOrNull { it.second }?.first
        }
        if (track == null) {
            notes.appendLine("no track to play")
            writeNotes(notes)
            return
        }
        notes.appendLine("picked: ${track.title} ${track.artUrl}")
        val nodes = rule.onAllNodesWithText(track.title).fetchSemanticsNodes()
        notes.appendLine("matching tiles on screen: ${nodes.size}")
        if (nodes.isNotEmpty()) rule.onAllNodesWithText(track.title)[0].performClick()
        val player = PlaybackHolder.ensure(context)
        val deadline = System.currentTimeMillis() + 25_000L
        while (System.currentTimeMillis() < deadline && !player.isPlaying) Thread.sleep(200)
        notes.appendLine("playing: ${player.isPlaying} current: ${player.current?.title} problem: ${player.problem}")
        writeNotes(notes)
    }

    /** CI hides stdout, so what the shot saw goes to a file the workflow pulls. */
    private fun writeNotes(notes: StringBuilder) {
        runCatching {
            File(context.filesDir, "shot-home-diagnostics.txt").writeText(notes.toString())
        }
    }

    /** Mean luminance of a cover, from the same tiny decode the wash uses. -1 when there is none. */
    private suspend fun brightnessOf(url: String?): Double {
        if (url == null) return -1.0
        val art = runCatching { loadWashArt(url) }.getOrNull() ?: return -1.0
        val pixels = art.toPixelMap()
        var total = 0.0
        for (x in 0 until pixels.width) {
            for (y in 0 until pixels.height) {
                val c = pixels[x, y]
                total += (c.red + c.green + c.blue) / 3.0
            }
        }
        return total / (pixels.width * pixels.height).coerceAtLeast(1)
    }
}

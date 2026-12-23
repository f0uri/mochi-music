package com.youssef.mochimusic.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.youssef.mochimusic.R
import com.youssef.mochimusic.Track
import com.youssef.mochimusic.artBrush
import com.youssef.mochimusic.initialsOf
import com.youssef.mochimusic.isArabicUi
import com.youssef.mochimusic.components.GlassCard
import com.youssef.mochimusic.rememberTap
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

internal data class ProfileUi(
    val displayName: String,
    val handle: String,
    val photoUrl: String? = null,
    val coverUrl: String? = null,
    val birthDate: String = "",
    val playlists: Int = 0,
    val liked: Int = 0,
    val followers: Long = 0,
    val downloaded: Int = 0,
    /**
     * Whether this account is verified. Decided by the signed-in account, never by the handle:
     * the old `handle == "f0uri"` check verified everyone, because everyone was given that handle.
     */
    val verified: Boolean = false,
)

private enum class ProfileTab { Liked, Saved, Reposted, Published }

// Values are the approved sheet's own: tokens.md section 7, and the profile page CSS.
private val NameStyle = TextStyle(fontSize = 19.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp)
private val HandleStyle = TextStyle(fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Normal)
private val StatValueStyle = TextStyle(fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold)
private val StatLabelStyle = TextStyle(fontSize = 9.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium)
private val ButtonStyle = TextStyle(fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
private val TabStyle = TextStyle(fontSize = 11.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold)
private val TileTitleStyle = TextStyle(fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold)
private val TileMetaStyle = TextStyle(fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium)
private val CountStyle = TextStyle(fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium)
private val RepostedByStyle = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Normal)
private val EmptyTitleStyle = TextStyle(fontSize = 13.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
private val EmptyBodyStyle = TextStyle(fontSize = 11.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal)

/**
 * The profile page, drawn to the approved sheet rather than to taste: a 200px cover with its two
 * scrims, the 92px photo straddling the cover edge, the display name growing upward from that
 * edge and the handle just below it, then the numbers, the two buttons, the three tabs and the
 * 3:4 grid.
 */
@Composable
internal fun ProfilePageScreen(
    profile: ProfileUi,
    likedTracks: List<Track>,
    /* What he saved, from the saved store: the profile's second tab draws this and nothing else. */
    savedTracks: List<Track> = emptyList(),
    onToggleSave: (Track) -> Unit = {},
    /* The account's reposts, from the library: the same store the likes live in. */
    reposted: Set<String>,
    onToggleRepost: (String) -> Unit,
    onClose: () -> Unit,
    onOpenMenu: () -> Unit = {},
    onPlay: (Track, List<Track>, String) -> Unit,
    onToggleLike: (String) -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onPickCover: () -> Unit = {},
    // The bar is drawn over this page and its glass samples the wash rather than what is behind
    // it, so a row that scrolls under it is hidden rather than frosted: the content ends above it.
    bottomInset: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val tap = rememberTap()
    val scheme = MochiTheme.colorScheme
    var tab by remember { mutableStateOf(ProfileTab.Liked) }
    // The pencil's menu: his instruction, the two actions live under the pencil in a small glass
    // surface sized to them, not in a sheet that fills the screen with two rows in it.
    var actionsOpen by remember { mutableStateOf(false) }
    val saved = savedTracks.map { it.id }.toSet()
    val likedLabel = stringResource(R.string.profile_tab_liked)
    val isDark = scheme.isDark
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    // The page is opaque against everything except its own wash: the wash is translucent, so
    // without this base the tab screen underneath showed through the profile.
    // The status bar is drawn over the cover, so the controls have to clear it, and the cover
    // has to be tall enough that the avatar clears the controls.
    val topInset = androidx.compose.foundation.layout.WindowInsets.statusBars
        .asPaddingValues().calculateTopPadding()
    val screenWidth = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
    val coverHeight = maxOf(screenWidth * 0.26f, topInset + 96.dp)
    // The pencil's menu closes on the system back, like any other overlay.
    androidx.activity.compose.BackHandler(enabled = actionsOpen) { actionsOpen = false }

    Box(modifier.fillMaxSize().background(scheme.background)) {
        // No veil here: the veil fades the artwork into the page towards the bottom, and on a
        // grid that runs to the edge it dissolved the last cards into the background instead of
        // letting the screen edge cut them.
        com.youssef.mochimusic.components.ArtworkWash(artUrl = profile.coverUrl, withVeil = false)

        // The viewport is the whole screen now, and the bar's height is padding inside the
        // scrolling content instead. With the inset on the viewport the grid stopped above the
        // bar and the last row was cut by nothing: it dissolved into the bar's glass. Content
        // runs under the bar and the screen edge cuts it, which is what he asked for.
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            // His screenshot measures the cover at 281px of a 1080px width, 0.26, and it starts at
            // y=0 behind the status bar. Ours was a flat 200dp, about twice as tall.
            //
            // The cover is never shorter than the header needs, though. His controls sit inside
            // the status bar inset and his avatar starts about 24dp below them; at 0.26 of the
            // width on a phone those two collide, which is what the first shots showed, the
            // avatar drawn over the chevron. So the height is the larger of the ratio and the room
            // the header needs: inset + button row + a 24dp gap + the 27dp the avatar hangs below
            // the edge.
            // The whole cover is laid out left to right whatever the language, because alignment
            // inside a Box resolves against the Box's own direction: a provider around a child does
            // not move its align(), which is why the first RTL fix left the avatar and the two
            // controls mirrored. The text block re-provides the app's direction for its contents.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(Modifier.fillMaxWidth().height(coverHeight)) {
                if (profile.coverUrl != null) {
                    AsyncImage(
                        model = profile.coverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        // His instruction: no hard edge under the cover, it fades away so the photo
                        // reads, the way TikTok does it. The photograph fades itself out into what
                        // is behind it, which is the wash derived from that same photograph, so the
                        // two meet with nothing between them: no fixed colour to disagree with the
                        // page, and the fade follows whatever cover he sets. Alpha only, from 50%
                        // down, so the top of the photo is untouched.
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                compositingStrategy =
                                    androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                            }
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0f to Color.Black,
                                        // 0.72, not 0.50: at half way the photograph lost its
                                        // colour and his cover read as a muddy blur. The fade is
                                        // the last quarter now, so the picture keeps its colour
                                        // and only the edge hands over to the page.
                                        0.72f to Color.Black,
                                        1f to Color.Transparent,
                                    ),
                                    blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                                )
                            },
                    )
                } else {
                    // The sheet's empty cover (A-profile-empty-light-ar.html): the accent gradient,
                    // a faint image glyph, and the "Add a cover" pill centred over it. Production
                    // passes no cover, so this is the state the page is actually in, not a corner
                    // case. The pill opens the system photo picker and the pick is copied in.
                    Box(
                        Modifier.fillMaxSize().drawBehind {
                            // base.py draws this cover gradient at 150deg, which is measured
                            // clockwise from "up"; Compose's default linearGradient is 135, so the
                            // direction is worked out here rather than left to the default.
                            val angle = Math.toRadians(150.0)
                            val dx = kotlin.math.sin(angle).toFloat()
                            val dy = -kotlin.math.cos(angle).toFloat()
                            val reach = kotlin.math.abs(dx) * size.width + kotlin.math.abs(dy) * size.height
                            val start = Offset(size.width / 2f - dx * reach / 2f, size.height / 2f - dy * reach / 2f)
                            val end = Offset(size.width / 2f + dx * reach / 2f, size.height / 2f + dy * reach / 2f)
                            drawRect(
                                Brush.linearGradient(
                                    listOf(
                                        scheme.primary.copy(alpha = 0.62f),
                                        scheme.primary.copy(alpha = 0.22f),
                                        Color(0xFF7A5CFF).copy(alpha = 0.46f),
                                    ),
                                    start = start,
                                    end = end,
                                ),
                            )
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        MochiLucideIcon("image", tint = Color.White.copy(alpha = 0.30f), size = 76.dp)
                        AddCoverPill(onClick = { tap.tap(); onPickCover() })
                    }
                }
                // Top scrim so the controls read on any photograph.
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.52f),
                            0.30f to Color.Black.copy(alpha = 0.10f),
                            0.62f to Color.Transparent,
                        ),
                    ),
                )
                // The bottom fade used to be drawn here as a gradient to a fixed near-white or
                // near-black, and that fixed colour meeting the page's own wash is the line he
                // saw under the cover. The photograph now fades itself out instead (above), so
                // there is nothing here to disagree with the page.

                // The sheet draws a back chevron here, not a down chevron, and chevrons mirror in
                // RTL (tokens.md section 10), so the glyph flips instead of pointing the wrong way.
                // His rule: the controls keep their sides in Arabic and only the text mirrors.
                // Alignment.TopStart in RTL would put this circle on the right, so the cover's
                // controls are laid out left to right whatever the language.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    // His choice: this is a menu, not a way out. The way out is still the system
                    // back gesture, which the page has always answered.
                    GlassCircle(
                        Modifier.align(Alignment.TopStart).padding(top = topInset + 9.dp, start = 7.dp).testTag("profile_menu"),
                        onClick = { tap.tap(); onOpenMenu() },
                    ) {
                        MochiLucideIcon("menu", tint = scheme.onSurface, size = 17.dp)
                    }
                    // The two extra circles that used to sit here (a cover-image control and an
                    // ellipsis that opened nothing) are gone: the pencil is the edit action, and
                    // the chevron on the other side is this page's way out.
                    GlassCircle(
                        Modifier.align(Alignment.TopEnd).padding(top = topInset + 9.dp, end = 7.dp).testTag("profile_edit_top"),
                        onClick = { tap.tap(); actionsOpen = !actionsOpen },
                    ) {
                        MochiLucideIcon("pencil", tint = scheme.onSurface, size = 17.dp)
                    }
                }

                // Name and handle stacked beside the avatar and vertically centred with it, as
                // one block: his correction, twice, that they sit beside the photo and not under
                // it. The avatar stays on the left in both directions, so this block is laid out
                // from the leading edge in both; only the text inside follows the language.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 96.dp, end = 16.dp)
                        .offset(y = 18.dp),
                    verticalArrangement = Arrangement.Top,
                ) {
                CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // After the name in both directions, which is where the sheet's own Arabic
                    // render puts it: A-101-profile-badge-light-ar.jpg draws the badge at the left
                    // end of an RTL name, and profile.py places it after the name with
                    // margin-inline-start. tokens.md line 175 says "leading edge in RTL" and is
                    // wrong on this one; the render is the tie-breaker.
                    Text(
                        profile.displayName,
                        // Over a cover the wash is whatever he chose, pale or dark, so the name
                        // carries a soft shadow: his own point, that the fade is there so the name
                        // shows. No cover, no shadow, exactly as before.
                        style = if (profile.coverUrl != null) {
                            NameStyle.copy(
                                shadow = androidx.compose.ui.graphics.Shadow(
                                    color = Color.Black.copy(alpha = 0.45f),
                                    blurRadius = 10f,
                                ),
                            )
                        } else {
                            NameStyle
                        },
                        // tokens.md: --label, which is #0a0a0c in light and #fff in dark. White in
                        // both modes put his own name on a cover fade that reaches near-white.
                        color = scheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (profile.verified) {
                        Spacer(Modifier.width(5.dp))
                        com.youssef.mochimusic.components.VerifiedBadge(
                            size = 17.dp,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    com.youssef.mochimusic.bidiHandle(profile.handle),
                    style = if (profile.coverUrl != null) {
                        HandleStyle.copy(
                            shadow = androidx.compose.ui.graphics.Shadow(
                                color = Color.Black.copy(alpha = 0.40f),
                                blurRadius = 8f,
                            ),
                        )
                    } else {
                        HandleStyle
                    },
                    // Over a cover the handle was onSurfaceVariant, which is a grey that loses
                    // itself on a pale photograph. It takes the name's own weight of colour.
                    color = if (profile.coverUrl != null) scheme.onBackground else scheme.onSurfaceVariant,
                )
                }
                }
                }

                // The photo straddles the edge: half above, half below, on the leading side.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 8.dp)
                        .offset(y = 47.dp)
                        .size(75.dp),
                ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        // Opaque first, then the accent over it. The accent is a translucent
                        // gradient and the ring was 0.92, so the cover's bottom edge, which runs
                        // straight through the photo, showed through both: the top half of his
                        // face sat on the darker cover and the bottom half on the lighter body,
                        // with a seam between them. A solid disc under the photo and an opaque
                        // ring are what stop that edge showing through the avatar.
                        .background(scheme.background)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    scheme.primary.copy(alpha = 0.70f),
                                    scheme.primary.copy(alpha = 0.34f),
                                ),
                            ),
                        )
                        // A hairline, not a border: 3dp of near-black read as a frame around the
                        // photo. 1.5dp separates it without drawing a ring on his face.
                        .border(1.5.dp, if (isDark) Color(0xFF2A2A32) else Color.White.copy(alpha = 0.85f), CircleShape)
                        .clickable { tap.tap(); onEdit() },
                    contentAlignment = Alignment.Center,
                ) {
                    if (profile.photoUrl != null) {
                        AsyncImage(
                            model = profile.photoUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        // The sheet's fallback avatar: the initials, 30/30 700 in white on the
                        // accent gradient ("YM" for a Latin name, "ي" for an Arabic one).
                        Text(
                            initialsOf(profile.displayName),
                            style = TextStyle(fontSize = 25.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                    }
                }
                    // The sheet's camera chip: 28 at radius 14, a 2dp white .94 ring, a 14 plus,
                    // its end 3 past the photo's and 2 above its bottom.
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 3.dp, y = (-2).dp)
                            .size(23.dp)
                            .clip(CircleShape)
                            .background(scheme.primary)
                            .border(2.dp, Color.White.copy(alpha = 0.94f), CircleShape)
                            .clickable { tap.tap(); onEdit() },
                        contentAlignment = Alignment.Center,
                    ) {
                        MochiLucideIcon("plus", tint = Color.White, size = 14.dp)
                    }
                }
                }
            }

            }

            // The avatar hangs 0.07 of the width below the cover edge; the block beside it ends
            // where the avatar does, so the space under the cover matches it.
            // 38, not 58: the avatar hangs 47 below the edge and the block beside it ends with it,
            // so 58 left a hole between the handle and the stats row that he saw straight away.
            Spacer(Modifier.height(38.dp))

            StatsRow(profile)
            Spacer(Modifier.height(11.dp))

            // The Edit profile and Share row that sat here is gone: both actions moved under the
            // pencil at the top right, which opens a small sheet with the two of them. The body
            // now goes from the stats straight to the tab strip.
            // His tab row: icons in a floating glass strip, the active one stronger with an
            // underline under it, not filled pills with words. The order is his (like, save,
            // repost, lock, grid); we have content for three of the five, and the two without a
            // section behind them are not drawn, because a tab that opens nothing is the dead
            // control he already complained about.
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(52.dp), corner = 26.dp) {
                // His icon order does not mirror in Arabic: heart first, grid last, both ways.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(Modifier.fillMaxSize()) {
                // The same drop of water as the bottom bar, at this strip's smaller size, so the
                // two read as one family. The glass strip is still the container that holds it.
                com.youssef.mochimusic.components.DropletIndicator(
                    count = 4,
                    selected = tab.ordinal,
                    itemHeight = 44.dp,
                    modifier = Modifier.fillMaxSize().padding(vertical = 4.dp),
                    inset = 6.dp,
                )
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // His four, in his order: like, save, repost, publish. There is no lock
                    // tab: he took it out of the row himself.
                    TabItem("heart", "tab_liked", tab == ProfileTab.Liked, Modifier.weight(1f)) {
                        tap.tick(); tab = ProfileTab.Liked
                    }
                    TabItem("bookmark", "tab_saved", tab == ProfileTab.Saved, Modifier.weight(1f)) {
                        tap.tick(); tab = ProfileTab.Saved
                    }
                    TabItem("repeat", "tab_reposted", tab == ProfileTab.Reposted, Modifier.weight(1f)) {
                        tap.tick(); tab = ProfileTab.Reposted
                    }
                    TabItem("library", "tab_published", tab == ProfileTab.Published, Modifier.weight(1f)) {
                        tap.tick(); tab = ProfileTab.Published
                    }
                }
                }
                }
            }

            Spacer(Modifier.height(13.dp))
            when (tab) {
                // No "Publish a song" button: nothing is behind it. A button that does nothing
                // is worse than no button, so publishing waits until there is a flow to open.
                ProfileTab.Published -> EmptyTab(
                    text = stringResource(R.string.profile_empty_published),
                    action = null,
                    onAction = {},
                    icon = "library",
                )
                ProfileTab.Reposted -> EmptyTab(
                    text = stringResource(R.string.profile_empty_reposted),
                    action = null,
                    onAction = {},
                    icon = "repeat",
                )
                // Saved reads the saved store: the bookmark on the player and the one in a
                // tile's menu both write it, and this tab is the only place that shows it.
                ProfileTab.Saved -> {
                    if (savedTracks.isEmpty()) {
                        EmptyTab(
                            text = stringResource(R.string.profile_empty_saved),
                            action = null,
                            onAction = {},
                            icon = "bookmark",
                        )
                    } else {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(13.dp),
                        ) {
                            savedTracks.chunked(2).forEach { pair ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                                    pair.forEach { track ->
                                        ProfileTile(
                                            track = track,
                                            liked = track.id in likedTracks.map { it.id },
                                            reposted = track.id in reposted,
                                            saved = true,
                                            profileName = profile.displayName,
                                            profilePhotoUrl = profile.photoUrl,
                                            onLike = { tap.tap(); onToggleLike(track.id) },
                                            onRepost = { tap.tap(); onToggleRepost(track.id) },
                                            onSave = { tap.tap(); onToggleSave(track) },
                                            modifier = Modifier.weight(1f),
                                            onClick = { tap.tap(); onPlay(track, savedTracks, profile.displayName) },
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                ProfileTab.Liked -> {
                    if (likedTracks.isEmpty()) {
                        EmptyTab(
                            text = stringResource(R.string.profile_empty_liked),
                            action = null,
                            onAction = {},
                        )
                    } else {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(13.dp),
                        ) {
                            likedTracks.chunked(2).forEach { pair ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                                    pair.forEach { track ->
                                        ProfileTile(
                                            track = track,
                                            liked = true,
                                            reposted = track.id in reposted,
                                            saved = track.id in saved,
                                            profileName = profile.displayName,
                                            profilePhotoUrl = profile.photoUrl,
                                            onLike = { tap.tap(); onToggleLike(track.id) },
                                            onRepost = { tap.tap(); onToggleRepost(track.id) },
                                            onSave = { tap.tap(); onToggleSave(track) },
                                            modifier = Modifier.weight(1f),
                                            onClick = { tap.tap(); onPlay(track, likedTracks, likedLabel) },
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(40.dp + bottomInset))
        }
        // The pencil's menu, anchored under the pencil and sized to its two rows. A tap anywhere
        // else closes it, and so does the system back. It is glass, the same surface as the bar
        // and the cards, sitting over the page rather than over black.
        if (actionsOpen) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                    ) { actionsOpen = false },
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                GlassCard(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = topInset + 9.dp + 46.dp, end = 7.dp)
                        .width(androidx.compose.foundation.layout.IntrinsicSize.Max),
                    corner = 18.dp,
                ) {
                    Column(Modifier.padding(vertical = 6.dp)) {
                        CompositionLocalProvider(
                            LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                        ) {
                            PencilMenuRow(
                                icon = "pencil",
                                label = stringResource(R.string.profile_edit),
                                onClick = { actionsOpen = false; onEdit() },
                            )
                            PencilMenuRow(
                                icon = "share",
                                label = stringResource(R.string.profile_share),
                                onClick = { actionsOpen = false; onShare() },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun Set<String>.toggle(id: String): Set<String> = if (id in this) this - id else this + id

private val PillStyle = TextStyle(fontSize = 11.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.SemiBold)

/**
 * The sheet's "Add a cover" pill: 32 high, radius 16, 0/14 padding, 6 between the plus and the
 * label, white at .62 behind it and a 1px dashed accent border around it.
 */
@Composable
private fun AddCoverPill(onClick: () -> Unit) {
    val scheme = MochiTheme.colorScheme
    Row(
        Modifier
            .height(32.dp)
            .clickable(onClick = onClick)
            .clip(MochiRoundedRectangle(16.dp))
            .background(Color.White.copy(alpha = 0.62f))
            .drawBehind {
                drawRoundRect(
                    color = scheme.primary.copy(alpha = 0.65f),
                    cornerRadius = CornerRadius(16.dp.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                    ),
                )
            }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MochiLucideIcon("plus", tint = scheme.primary, size = 13.dp)
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.profile_add_cover), style = PillStyle, color = scheme.primary)
    }
}

/** A 36dp glass circle, the sheet's own control size. */
@Composable
private fun GlassCircle(
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    GlassCard(modifier.size(36.dp), corner = 18.dp) {
        Box(Modifier.fillMaxSize().clickable(onClick = onClick), contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun StatsRow(profile: ProfileUi) {
    val scheme = MochiTheme.colorScheme
    // His instruction: the four counters sit in the middle of the profile's width with even
    // spacing between them, not crowded into a corner. SpaceEvenly gives each of the four the same
    // slot whatever the numbers are.
    // Forced left to right, so the order does not mirror in Arabic.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Stat(abbreviate(profile.playlists.toLong()), stringResource(R.string.profile_stat_playlists), scheme, profile)
        Stat(abbreviate(profile.liked.toLong()), stringResource(R.string.profile_stat_liked), scheme, profile)
        Stat(abbreviate(profile.followers), stringResource(R.string.profile_stat_followers), scheme, profile)
        Stat(abbreviate(profile.downloaded.toLong()), stringResource(R.string.profile_stat_downloaded), scheme, profile)
    }
    }
}

@Composable
private fun Stat(
    value: String,
    label: String,
    scheme: ui.feice.mochi.theme.MochiColorScheme,
    profile: ProfileUi,
    modifier: Modifier = Modifier,
) {
    // Over a cover the counters were washed out: onSurfaceVariant is a grey that disappears into
    // artwork. They carry the same soft shadow the name and handle carry over a cover, and the
    // label takes the body colour instead of the grey, so all four read against whatever cover he
    // picked. No cover, no shadow, exactly as the name does it.
    val shadow = if (profile.coverUrl != null) {
        androidx.compose.ui.graphics.Shadow(color = Color.Black.copy(alpha = 0.45f), blurRadius = 9f)
    } else {
        null
    }
    val valueStyle = if (shadow != null) StatValueStyle.copy(shadow = shadow) else StatValueStyle
    val labelStyle = if (shadow != null) StatLabelStyle.copy(shadow = shadow) else StatLabelStyle
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = valueStyle, color = scheme.onBackground)
        Spacer(Modifier.height(1.dp))
        Text(
            label,
            style = labelStyle,
            color = if (profile.coverUrl != null) scheme.onBackground else scheme.onSurfaceVariant,
        )
    }
}

/**
 * 1.2K / 1.2M in English, 1.2 ألف / 1.2 مليون in Arabic, one decimal, no trailing .0.
 *
 * The digits stay Western in both languages, so the decimal is formatted with Locale.US: the
 * app's own locale is Arabic, and there %.1f prints Arabic-Indic digits and an Arabic separator.
 * Which scale word to use comes from the language the UI is actually in, not from comparing a
 * translated string to its English text.
 */
@Composable
private fun abbreviate(value: Long): String {
    val arabic = isArabicUi()
    fun one(x: Double): String {
        val text = String.format(java.util.Locale.US, "%.1f", x)
        return if (text.endsWith(".0")) text.dropLast(2) else text
    }
    return when {
        value >= 1_000_000 -> one(value / 1_000_000.0) + if (arabic) " مليون" else "M"
        value >= 1_000 -> one(value / 1_000.0) + if (arabic) " ألف" else "K"
        else -> value.toString()
    }
}

@Composable
private fun TabItem(glyph: String, tag: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scheme = MochiTheme.colorScheme
    Column(
        modifier
            .fillMaxHeight()
            .testTag(tag)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        MochiLucideIcon(
            glyph,
            tint = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
            size = 22.dp,
        )
        // The underline used to mark the active tab. The droplet carries that now, in this strip
        // and in the bottom bar, so two markers would be one too many.
        Spacer(Modifier.height(6.dp))
    }
}

/**
 * One item in the grid: 3:4 art, the heart top-trailing, the repost chip top-leading, the
 * overflow capsule bottom-trailing, then title, artist and the counts row.
 */
@Composable
private fun ProfileTile(
    track: Track,
    liked: Boolean,
    reposted: Boolean,
    saved: Boolean,
    profileName: String,
    profilePhotoUrl: String?,
    onLike: () -> Unit,
    onRepost: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MochiTheme.colorScheme
    val tap = rememberTap()
    var menuOpen by remember { mutableStateOf(false) }

    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .clip(MochiRoundedRectangle(18.dp))
                .background(artBrush(track.artSeed))
                .clickable(onClick = onClick),
        ) {
            if (track.artUrl != null) {
                AsyncImage(
                    model = track.artUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.18f),
                            0.34f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.10f),
                        ),
                    ),
            )

            // Heart: 30dp, top 6, end 6, on its own frosted disc.
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0A0C12).copy(alpha = 0.42f))
                    .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                    .testTag("poster_like")
                    .clickable { tap.tap(); onLike() },
                contentAlignment = Alignment.Center,
            ) {
                MochiLucideIcon(
                    "heart",
                    tint = if (liked) Color(0xFFFF375F) else Color.White,
                    size = 15.dp,
                )
            }

            if (reposted) {
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 7.dp, start = 7.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(scheme.primary.copy(alpha = 0.92f))
                        .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    com.youssef.mochimusic.components.RepostMark(tint = Color.White, size = 13.dp)
                }
            }

            // Overflow: 24dp, bottom 7, end 7.
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 7.dp, end = 7.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0A0C12).copy(alpha = 0.46f))
                    .testTag("poster_menu")
                    .clickable { tap.tap(); menuOpen = !menuOpen },
                contentAlignment = Alignment.Center,
            ) {
                com.youssef.mochimusic.components.CapsuleDots(tint = Color.White)
            }

            if (menuOpen) {
                GlassCard(
                    Modifier.align(Alignment.BottomEnd).padding(bottom = 36.dp, end = 7.dp),
                    corner = 16.dp,
                ) {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        MenuRow(
                            label = stringResource(if (liked) R.string.menu_unlike else R.string.menu_like),
                            checked = liked,
                        ) { tap.tap(); onLike(); menuOpen = false }
                        MenuRow(
                            label = stringResource(if (reposted) R.string.menu_unrepost else R.string.menu_repost),
                            checked = reposted,
                        ) { tap.tap(); onRepost(); menuOpen = false }
                        MenuRow(stringResource(R.string.menu_save), saved) { tap.tap(); onSave(); menuOpen = false }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(track.title, style = TileTitleStyle, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(1.dp))
        Text(track.artist, style = TileMetaStyle, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        // The sheet's own line: the reposter's 22dp avatar, then the label at 11/14 in label2.
        // No handle, because on your own profile the reposter is you.
        if (reposted) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(scheme.primary.copy(alpha = 0.70f), scheme.primary.copy(alpha = 0.34f)),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (profilePhotoUrl != null) {
                        AsyncImage(
                            model = profilePhotoUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(
                            com.youssef.mochimusic.initialsOf(profileName),
                            style = TextStyle(fontSize = 9.sp, lineHeight = 9.sp, fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.profile_reposted_by),
                    style = RepostedByStyle,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MenuRow(label: String, checked: Boolean, onClick: () -> Unit) {
    val scheme = MochiTheme.colorScheme
    Row(
        Modifier.clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = ButtonStyle, color = scheme.onSurface, modifier = Modifier.width(78.dp))
        if (checked) {
            com.youssef.mochimusic.components.CheckMark(tint = scheme.primary, size = 13.dp)
        }
    }
}

/** One row of the pencil's menu: 48dp, icon on the leading edge, label in his language. */
@Composable
private fun PencilMenuRow(icon: String, label: String, onClick: () -> Unit) {
    val scheme = MochiTheme.colorScheme
    Row(
        Modifier
            .height(48.dp)
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MochiLucideIcon(icon, tint = scheme.onSurface, size = 18.dp)
        Spacer(Modifier.width(10.dp))
        Text(label, style = ButtonStyle, color = scheme.onSurface)
    }
}

@Composable
private fun EmptyTab(text: String, action: String?, onAction: () -> Unit, icon: String = "heart") {
    val scheme = MochiTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassCard(Modifier.size(62.dp), corner = 31.dp) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                MochiLucideIcon(icon, tint = scheme.onSurfaceVariant, size = 26.dp)
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(text, style = EmptyTitleStyle, color = scheme.onSurface)
        }
        if (action != null) {
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .height(36.dp)
                    .clip(MochiRoundedRectangle(18.dp))
                    .background(scheme.primary)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(action, style = TabStyle, color = Color.White)
            }

        }
    }
}

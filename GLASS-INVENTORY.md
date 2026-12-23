# Glass inventory

Every surface in the app, one row each: where it lives, what it is now, and what it becomes in
this pass. The rule this list exists to enforce: **no surface is described as glass until it
draws a pane, a rim and a highlight.** A tinted rectangle is not glass, and a surface that cannot
carry glass is named here with its reason rather than skipped.

**Until 2026-12-23 every "glass" surface in this app was opaque.** `GlassCard` began its draw with
`drawRect(scheme.background)`, so nothing behind a card could be seen through it: the count of
genuinely see-through surfaces was **zero**, and every one of them was a painted rectangle with a
picture of the wash on it. That fill is gone. A surface that becomes unreadable without it gets a
stronger pane or a stronger veil, never the fill back.

**Words over a variable background carry their own protection.** His third standing rule of the
night, in his words: *"some words are not visible, so make the type adapt so it stays readable over
any background."* A text block that sits over artwork, a wash or a glass surface gets a halo or a
scrim of its own, through one shared style (`components/Legibility.kt`, `legibleOverBackground`),
not per screen, so a new screen cannot forget it. It works both ways: in the dark theme the type is
light and the halo is dark; in the light theme the type is dark and the halo is light, because a
dark halo under dark type smears over a pale cover. Text on a surface with no artwork behind it
inherits that surface's contrast and does not get a halo: the rule is for variable backgrounds, not
a licence to shadow everything.

**The bar is the reference.** He picked it on screen and then said "apply it to every button". Every
button gets the same family - glass shell with pane, rim, highlight and lift - and the same press
and travel response, defined once and reused, not per button. Where a button cannot carry it, the
reason goes in this table rather than the button being quietly skipped.

Two facts behind the whole list:

- `GlassCard` (components/Pieces.kt:541) draws page colour, a sample of the **wash artwork**
  (Frost.kt:198 `drawBackdrop`), the veil, then a pane, a hairline at the top edge and a 1dp
  border. It does **not** sample the composited screen. So a card reads as glass only where the
  wash behind it carries colour, and it never shows the content that scrolls under it. The Haze
  rebase replaces that sample with a real backdrop; until it lands, "glass" here means pane + rim
  + highlight, not true refraction.
- Everything named `Mochi*` comes from the design library (`ui.feice.mochi.*`) and is flat or a
  system default. Those are the rows that need an app-side replacement, because they cannot be
  restyled from here.

Legend: **now** = what draws today. **becomes** = the target. **why** = reason where the target
is not plain glass.

## Now playing (`screens/NowPlayingScreen.kt`)

| Surface | Where | Now | Becomes | Why |
| --- | --- | --- | --- | --- |
| Cover artwork | :118 `Artwork` | image, rounded corners, 1.5dp blur, no pane | floating glass card: artwork under a pane, hairline rim catching light at the top edge, soft shadow, wash behind | his instruction, three times |
| Transport capsule | :196 `GlassCard` 33dp | pane + rim | unchanged | already the family |
| Quality row | :231 `GlassCard` 22dp | pane + rim | unchanged | added tonight |
| Play button | Pieces.kt:433 `PlayButton` | glass circle, accent tint, accent glyph | unchanged | in the family now |
| Shuffle / skip / repeat | :205-220 `RoundIconButton` | glyph on the capsule, no own surface | unchanged | controls on a pane, not surfaces |
| Collapse and more | :101, :120 `RoundIconButton` 36dp | glass circle | unchanged | |
| Seek bar | :269 `ProgressBlock` | flat track and thumb | accent track, glass thumb with rim | small surface, cheap |
| Error card | :230 `PlaybackProblemCard` | `GlassCard` 14dp | unchanged | |
| Copy diagnostics row | :358 `CopyDiagnosticsRow` | `GlassCard` | unchanged | |

## Home (`screens/HomeScreen.kt`, `components/Pieces.kt`)

| Surface | Where | Now | Becomes | Why |
| --- | --- | --- | --- | --- |
| Header menu and search buttons | HomeScreen.kt:77, :84 `MochiBarIconButton` | library flat circle | app glass circle | library primitive |
| Poster cards | Pieces.kt:111 `PosterCard` → :129 `Artwork` | image + text, no pane | glass card: pane, rim, highlight, shadow | his main complaint |
| Section titles / chips | Pieces.kt `QualityChip`, section headers | text only | text only | not a surface |
| Greeting block | HomeScreen.kt header | text over wash | text over wash | not a surface |

## Search (`screens/SearchScreen.kt`)

| Surface | Where | Now | Becomes | Why |
| --- | --- | --- | --- | --- |
| Search field | :55 `MochiTextField` | library flat field | app glass field: pane, rim, accent focus | library primitive |
| Artist section | :98 `MochiListSection` | library container with a shared fill | `GlassListSection` (app) | one pane per section, rows as cards |
| Artist rows | :100 `MochiListRow` | library flat row | `GlassListRow` | |
| Track rows | `TrackRow` in results | text rows on the section fill | `GlassListRow` per row | |
| Retry / skeleton | :92 `RetryCard` | `GlassCard` | unchanged | |

## Library (`screens/LibraryScreen.kt`)

| Surface | Where | Now | Becomes | Why |
| --- | --- | --- | --- | --- |
| Row capsules | :105 `GlassCard` 18dp | pane + rim, 7dp gap | unchanged | fixed to the sheet's 18/7 tonight |
| Empty state | `LibraryEmpty` | `GlassCard` circle + text | unchanged | |
| Header button | :75 `MochiBarIconButton` | library flat | app glass circle | |

## Album / Genre (`screens/AlbumScreen.kt`, `GenreScreen.kt`)

| Surface | Where | Now | Becomes | Why |
| --- | --- | --- | --- | --- |
| Header cover | AlbumScreen.kt header | image with a fade | floating glass card, as the player's cover | same surface, same rule |
| Track list | AlbumScreen.kt:146 `GlassCard` 22dp | pane + rim | unchanged | |
| Play button | :135 `PlayButton` | glass | unchanged | |
| Genre cards | GenreScreen.kt:132 `GlassCard` | pane + rim | unchanged | |

## Artist (`screens/ArtistScreen.kt`)

| Surface | Where | Now | Becomes | Why |
| --- | --- | --- | --- | --- |
| Avatar ring | :97 border 1dp white 0.28 | ring on an image | glass ring: rim + highlight | |
| Track rows | :135 `TrackRow` | flat rows | `GlassListRow` per row | |

## Profile page (`screens/ProfilePageScreen.kt`)

| Surface | Where | Now | Becomes | Why |
| --- | --- | --- | --- | --- |
| Grid cards | tab content `Artwork` cards | image + text, no pane | glass card per card, cut by the screen edge | |
| Tab strip | :437 `GlassCard` 26dp + droplet | pane + rim + droplet | unchanged | |
| Pencil and menu buttons | :644 `GlassCircle`, menu `GlassCard` | glass | unchanged | |
| Stats row | :655 `StatsRow` | text | text | not a surface |
| Cover | :154 `ArtworkWash` | wash, no veil | unchanged | |

## Sheets

| Surface | Where | Now | Becomes | Why |
| --- | --- | --- | --- | --- |
| Account sheet container | `GlassSheet` | app glass container | unchanged | replaces the library sheet, in PARITY |
| Account rows | `ProfileSheet.kt` `GlassListSection`/`GlassListRow` | pane per section, row cards | unchanged | |
| Error-report switch | `GlassSwitch` (Pieces.kt) | accent track, white knob | unchanged | replaced the library's green switch |
| Language rows | LanguageSheet.kt:29, :34 `MochiListRow` | library flat | `GlassListRow` | |
| Language done pill | LanguageSheet.kt:24 `MochiBarButton` | library flat | app glass pill | |
| Share sheet card | ShareSheet.kt:77 `GlassCard` | pane + rim | unchanged | |
| Share sheet rows | ShareSheet.kt:155, :160 `MochiListRow` | library flat | `GlassListRow` | |
| Share link box | ShareSheet.kt:135 fill + border | flat tinted box | glass box with rim | |
| Queue rows | QueueSheet.kt:42, :63 `TrackRow` | flat rows on the sheet | `GlassListRow` per row | |
| Queue done pill | QueueSheet.kt:35 `MochiBarButton` | library flat | app glass pill | |
| Edit profile fields | EditProfileSheet.kt:75 `MochiTextField` | library flat field | app glass field | |
| Edit profile photo buttons | :120 `ProfilePictureButton` | `GlassCard` 20dp | unchanged | |
| Edit profile done pill | :60 `MochiBarButton` | library flat | app glass pill | |
| Left menu drawer | App.kt:892, :899 `MochiListRow` | library flat rows | `GlassListRow` | |

## Bars and global chrome

| Surface | Where | Now | Becomes | Why |
| --- | --- | --- | --- | --- |
| Bottom bar capsule | `MochiNavBar` (library) + `DropletIndicator` | library capsule, app droplet | app glass capsule with the droplet inside | library primitive |
| Mini player | MiniPlayer.kt:44 `GlassCard` 20dp | pane + rim | unchanged | |
| Update banner | UpdateBanner.kt:74 `GlassCard` | pane + rim | unchanged | |
| Page surfaces | App.kt `PageSurface` | `ArtworkWash` over the page colour | unchanged | |
| Window / system bars | MainActivity + App.kt SideEffect | edge to edge, icons follow the theme | unchanged | |

## Entry screen (`screens/EntryScreen.kt`)

| Surface | Where | Now | Becomes | Why |
| --- | --- | --- | --- | --- |
| Sign in with Google | :126 fill `scheme.primary` | flat accent pill | glass pill with accent glyph and rim | it is a button, not a slab |
| Continue as guest | :132 white circle + text | flat white pill | glass pill | |
| Hero wash | :62 `Color.Black` base + blurred hero | image + veil | keep, but the base becomes the page colour | the black base is the black band he saw |

## States (`components/States.kt`)

| Surface | Where | Now | Becomes | Why |
| --- | --- | --- | --- | --- |
| Retry card | :36 `GlassCard` 18dp | pane + rim | unchanged | |
| Retry button | :55 fill primary 0.12 | tinted pill | glass pill | |
| Skeletons | :84 `SkeletonCard` | `GlassCard` | unchanged | |

## Not surfaces, listed so the list is complete

Text, icons, glyphs, section headers, the droplet indicator itself (it is a lens on a pane),
the album art inside a card (content, not surface), progress track fill, badges
(`VerifiedBadge`), and the Google mark. None of them draw a panel and none of them will.

## Order of work

1. Now playing cover (his instruction, tonight).
2. Poster cards, album header, profile grid cards: the image surfaces.
3. Library primitives out: `MochiListRow`, `MochiListSection`, `MochiTextField`, `MochiBarButton`,
   `MochiBarIconButton`, `MochiNavBar`.
4. Entry screen and the small boxes.
5. Haze under all of it, replacing the wash sample in `GlassCard`.

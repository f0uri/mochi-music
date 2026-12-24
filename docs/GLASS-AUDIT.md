# Glass and legibility audit

Every surface in the app, enumerated from the code on 2026-12-24 morning, after he found the
edit-profile sheet untouched. The rule he gave is "طبق التصميم على جميع نقطة في التطبيق ماتغفلش
على حتى نقطة", and the reason this file exists is that `GLASS-INVENTORY.md` was describing
intentions rather than the build.

Columns: **host** = what actually draws the surface. **verified** = `build` if a screenshot of it
exists from a gate run, `source` if the only evidence is the code.

## 1. Sheets and overlays

| Surface | Host | verified |
| --- | --- | --- |
| Account sheet | our `GlassSheetSurface` | build (`shot-account-ar-light`, `shot-account-guest-en-light`) |
| Left menu | our `GlassSheetSurface` | build (`shot-menu-en-light`, `shot-menu-en-dark`) |
| Light-theme sheet pane | The sheet drew at the card's default pane, white 72%, which over a pale page read as a flat white panel while the bar on the same screen read as glass. It is now white 42% in the light theme, the same material with less of it, and the rim and shadow carry the edge. | shot in the next gate |
| Edit-profile sheet | **was the library's `MochiSheet`** (opaque at full height). Now our `GlassSheetSurface`, with a glass name field, glass picture buttons, a glass Done pill and the sheet's handle on glass. | shot added (`shot-edit-*`), first taken in the next gate |
| Language sheet | **was the library's `MochiSheet`**. Now our host; its rows were already `GlassListRow`. | shot added (`shot-language-*`), first taken in the next gate |
| Share sheet | **was the library's `MochiSheet`**. Now our host; its rows were already `GlassListRow`. | build for the rows (`shot-share-en-light`), source for the host |
| Queue sheet | **was the library's `MochiSheet`**. Now our host, and its rows sit in `GlassListSection` cards rather than lying on the pane. | source |
| Now-playing page (full screen) | our `PageSurface` + `ArtworkWash` | build (`shot-player-en-light`, `shot-player-en-dark`) |
| Mini player | our `GlassCard` | **no shot and none possible on the runner**: it only appears with a playing track, and resolving one needs the catalog the runner's IP is bot-gated out of. Same list as the populated profile grid. It has to come from his phone. |
| Update banner | our `GlassCard` | source |
| Language picker inside the account sheet | `GlassListRow` | build (account shots) |

The library's `MochiSheet` is glass only at its medium detent and crossfades to an opaque surface
at full height, so every sheet hosted by it was opaque whenever it mattered. Four were. This was
one broken host, not four separate misses, which is why the fix is at the host.

## 2. Screens

| Screen | Host and surfaces | verified |
| --- | --- | --- |
| Entry | `EntryScreen`: hero image + veil, two pills (sign in, guest), hero wash | build (`shot-entry-*`) |
| Home | `MochiLargeTitleScaffold` + `ArtworkWash`; poster cards `PosterCard` → `Artwork`; header buttons our `GlassIconButton`; empty/error `States` | build (`shot-home-*`) |
| Search | scaffold + wash; search field **was `MochiTextField`**, now `GlassTextField`; artist section `GlassListSection`/`GlassListRow`; category cards | build (`shot-search-*`) |
| Library | scaffold + wash; header button our `GlassIconButton`; segment control `MochiSegmentedControl` (library); row capsules `GlassCard`; empty state `GlassCard` | build (`shot-library-*`) |
| Album | `MochiLargeTitleScaffold` header with the cover, page title and subtitle; track list `GlassCard`; play button `PlayButton` | build (`shot-album-*`, `shot-album-scrolled-*`) |
| Artist | `MochiCompactTitleScaffold`; avatar ring; track rows `TrackRow`; album posters | build (`shot-artist-*`) |
| Genre | `MochiLargeTitleScaffold`; genre cards `GlassCard` | build (`shot-genre-*`) |
| Profile page | cover `ArtworkWash`, name + badge `NameWithBadge`, stats, tab strip `MochiTabBar` (library), grid cards `Artwork`, pencil/menu our `GlassIconButton` | build (`shot-profile-*`) |
| Now playing | `ArtworkWash`, floating cover card, transport capsule `GlassCard`, quality capsule, seek bar, queue sheet | build (`shot-player-*`) |
| States (`States.kt`) | retry card `GlassCard`, retry button, skeletons `GlassCard` | source; no shot injects a non-Ready state |
| Edit profile | sheet only, no screen | source |

Library primitives still actually drawn, after this sweep: `MochiAvatar` in `ProfileSheet` (the
account row's avatar), `MochiTabBar` in `ProfilePageScreen` (the profile's tab strip), and the
page scaffolds (`MochiLargeTitleScaffold`, `MochiCompactTitleScaffold`). The `MochiBarIconButton`,
`MochiTextField`, `MochiBarButton`, `MochiSheet`, `MochiListRow` and `MochiListSection` imports
that remain in `HomeScreen`, `LibraryScreen`, `SearchScreen` and `App.kt` have no call sites and
should be deleted in a tidy pass; they are not drawn anywhere.

## 3. Text legibility

`legibleOverBackground` exists and is applied in exactly one screen: the profile page, for the
name, the handle and the four counters, over whatever cover he picked. Every other screen draws
its text either on a glass pane (where it inherits the pane's contrast) or directly over the
artwork wash with no protection at all.

| Text | Background it actually sits on | Protection | verified |
| --- | --- | --- | --- |
| Profile name, handle, counters | his cover | halo, both themes | build (`shot-profile-brightcover-*`, the pale case) |
| Page titles and subtitles on Home, Search, Library, Album, Artist, Genre | the artwork wash, drawn by the library scaffold | the profile's halo, built into the `largeTitle` and `subhead` styles in `Theme.kt`, because the scaffold takes no colour or shadow | source; shot in the next gate |
| Album header title and meta over the cover | the cover image and its fade | the same halo, through the scaffold's styles | build, but only with the app's own cover |
| Now-playing track title and artist | the cover wash | **none** | build, with "Nothing playing" only |
| Search placeholder | the gradient behind the field | was the grey variant; now the body colour at 72% on a stronger pane | source |
| Category labels on Search | their own gradient cards | **none** | build (`shot-search-*`) |
| Entry screen text | the hero image + veil | **none** | build (`shot-entry-*`) |
| Sheet titles, rows, values | the sheet's glass pane | inherited | source |
| Empty and error states | the page wash, on cards | inherited from the card | source; no shot injects them |

The finding, stated plainly: the app had one legibility mechanism and it was used on one screen.
Every headline drawn over a wash or a cover elsewhere was unprotected, and the wash is derived
from the artwork, so a pale cover in the light theme and a bright one in the dark theme are the
two cases where it can disappear. That is the same class as the search placeholder he caught, and
it is the most likely cause of "some text does not show".

The fix keeps one mechanism. The library scaffold draws the page title itself and accepts no
colour and no shadow, and replacing it with our own Text would have cost its blur, its collapse
and its pull, which he has protected twice. So the halo - the same one the profile's name gets,
white in the light theme and dark in the dark one, blurred 10px - is built into the `largeTitle`
and `subhead` styles in `Theme.kt`, and every title the scaffold draws inherits it. It is
invisible over a flat page and only shows over artwork, which is exactly where it is needed.

## 4. Where this file and the build disagree

- **The Home and Library header controls.** `RELEASE_NOTES.md` for 0.10.0 says they are glass
  rather than flat grey discs. I first read this as false, because both files still import
  `MochiBarIconButton`. It is true: both call our `GlassIconButton`, and the import is a leftover.
  The notes stand, and the import goes.
- **`GLASS-INVENTORY.md` rows marked "unchanged" for the four library sheets.** They were not
  glass; they were the library's opaque sheet. Corrected here.
- **"Language rows: library flat"** in the inventory. They were already `GlassListRow` before this
  sweep, so the inventory was behind the build rather than ahead of it.
- **The profile's tab strip.** The inventory calls it `GlassCard` + droplet. It is the library's
  `MochiTabBar`, which draws its own capsule; the droplet is ours, drawn inside it. Worth knowing
  before someone "fixes" it.

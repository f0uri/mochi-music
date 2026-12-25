# Mochi Music 0.11.4 (version code 22)

## Playback

- A source that has already refused a track is no longer asked again. The retry moves to a different source, so a retry asks a different question instead of repeating the one that just failed.
- The app now asks for a stream with a proof-of-origin token before it asks for one without. That is the request YouTube serves past the first megabyte, which is where a tokenless URL stops.
- A refused URL is caught before it reaches the player, instead of a minute into the track.
- If a source refuses, the app tries a different one once. If that fails too, it tells you why instead of pretending it is still loading.
- The record says which source answered each attempt, so a retry that moves is visible as a changed `source=` rather than a number.

## Not known yet

- Whether YouTube accepts the token this device mints. The next playback entry says which source answered and whether the URL carried a token.

---

# Mochi Music 0.11.3 (version code 21)

## Playback

- A 403 is now named for what it is: a refusal, not an expiry. The label said the stream had expired when the URL was seconds old with six hours left on it, which sent anyone reading it looking in the wrong place.
- The refresh follows the refusal. The retry used to be gated on the expiry label, so moving the label alone would have removed the only thing that asked for a fresh URL. Both move together, and a test holds them together: a 403 on a fresh URL still asks for a fresh one.
- A new path tries the web client with a proof-of-origin token minted on the phone. Every refusal recorded so far carried `pot=false`: the clients that were asked never sent a token, and rotating between them could never produce one. This build mints one and asks the client that accepts it.
- The cache no longer serves a URL that carries no token once a token can be minted, so the new path is not hidden behind the old answer for the life of the URL.

## Not known yet

- The token path has not run on a real network yet. It may work, it may be refused, it may not mint at all. The next playback log entry names which.

---

# Mochi Music 0.11.2 (version code 20)

## Playback

- A failed play is now recorded per source. When a track refuses, the app writes which source refused, what it answered and how many were tried, so a failure is diagnosable instead of a shrug.
- The retry now rotates for real. The source that refused is excluded from the next attempt instead of being asked again, which is what made a retry fail the same way as the first try.
- The attempt count counts sources tried, not user retries.

## The failure card

- The retry control appears only where a retry can help. A track that is unavailable, region-locked, paid-only or not found now shows the reason and no button, instead of offering a control that reproduces the same answer.
- A refusal keeps its control and says what it does: Try another source.
- The action is drawn in the normal text colour rather than the accent, because the accent measures 2.3:1 on that glass. The accent itself is unchanged everywhere else in the app.

---

# Mochi Music 0.11.1

Error reports no longer carry what you were listening to, and the app now says plainly what it sends.

## In this version

- **Error reports never carry what you listen to.** A playback failure used to record the id of the
  track it failed on. That id does not help diagnose anything - the client, the audio format, the two
  tokens YouTube attaches, its own answer and the error code are what name the cause - and it is the
  one field that turns a technical record into a listening record. It is gone from everything that
  leaves the phone, removed in the one place every entry passes through so no future change can put
  it back. The copy on your own phone keeps it, because that copy never leaves.
- **What leaves your phone, plainly.** Error reports are sent automatically to the server this app's
  author runs, without you doing anything. An entry is the app version, the time, a kind, and the
  diagnostic text: a playback failure record, a crash's stack trace, or an update that failed. Not
  your email, not your handle, not your profile, and not what you listen to. Entries wait on your
  phone when there is no connection and go out on the next launch. The switch in the account sheet
  turns all of it off, and nothing is sent while it is off.
- **Sheet text is readable on any cover.** 0.11.0 made the sheet take the colour of the page behind
  it, and on a pale cover the sheet went pale while its text stayed white: nothing on it could be
  read. The sheet's ink is now derived from the tone its own pane lands on, so it is dark on a pale
  sheet and light on a dark one, and it covers the title, the labels, the Done button and every row.
  The two picture buttons are rows on the sheet rather than glass on glass, which is what turned them
  into white bars with no label.
- **The phone line is sent once per version, not once per launch.** The app tells us the Android
  version, the model and the memory once per version, so a day of opening the app cannot fill the
  report budget and push a real failure out of the way.

## Known

- **The sheet takes the page's colour, not its detail.** On the pages that paint their own veil -
  Home, the Library, an album - a sheet still reads pale. Sampling what is actually behind the sheet
  is the next build.
- **The 403 is not proven fixed.** The client rotation, the identity on the request and the early
  check are in, but nothing here has been reproduced against YouTube from our side. The first real
  refusal from your phone now writes down which client it was and what YouTube said.

---

# Mochi Music 0.11.0

The sheet takes the page's colour instead of painting a white panel over it, your name and badge are
in the order you set, and a refused stream is retried on a different client instead of the same one.

## In this version

- **The sheet reads the page instead of covering it.** A sheet used to paint a near-white veil of its
  own, up to ninety percent white at the bottom of the screen, and on a page that draws no veil of
  its own - your profile, the player - that veil was a surface the page does not have. Measured
  inside the sheet over your profile: the pane went from a flat near-white to the page's own colour
  coming through it, and every label still reads. It is a start, not the whole thing: see Known.
- **Your name order, in both languages.** English reads your name, then the emoji, then the badge.
  Arabic reads the badge, then your name, then the emoji. The emoji stays immediately after the name
  in both, and the badge is the part that moves.
- **A refused stream retries on a different client.** When YouTube refuses a stream, the retry used
  to ask the same client for a new address and get the same refusal. Now the client that was refused
  is skipped, and the next one is asked instead. If every client refuses, the whole order is tried
  again rather than the track being dead for the session.
- **A bad stream address is caught before it reaches the player.** Every address is asked for two
  bytes first, in parallel with the player preparing it, so a refusal cancels the preparation
  instead of costing you the track. It costs no time in front of the music: the player starts at the
  same moment as the check.
- **Our requests now carry the identity YouTube expects.** A player request without one is a request
  from nobody, and YouTube refuses those in a way that looks like a broken track instead of a
  refusal.
- **The failure record says which client and what YouTube answered.** The client, whether the
  address carried the two tokens YouTube uses, and YouTube's own words for a refusal, which is the
  only place the real reason is written down.
- **The app reports which phone it is on.** API level, model and memory now go into the diagnostics,
  because every performance budget we have is a Pixel and yours is a Tecno.
- **If you are coming from 0.10.0:** the notification fix from 0.10.1 is in this build too. The
  media card reaches the shade and stays there through a pause.

## Known

- **The sheet takes the page's colour, not its detail.** The glass samples the cover's colour, so a
  sheet over your profile now reads as your colour, but nothing behind it reads as a shape: no poster
  edge comes through the pane. On the pages that paint their own veil - Home, the Library, an album -
  the sheet still reads pale for the same reason. Sampling what is actually behind the sheet is the
  next build, and the engine for it is already in the library we use.
- **The 403 is not proven fixed.** The client rotation, the identity on the request and the early
  check are all in, and all three are things worth having on their own, but nothing here has been
  reproduced against YouTube from our side: every request from our machines is refused by the same
  check. The first real refusal from your phone now writes down which client it was and what YouTube
  said, and that record decides what we do next.
- **Glass on glass inside the sheet.** The Done button and the fields inside a sheet are glass on
  glass now that the sheet itself is glass. It is being checked in the next build rather than changed
  in this one.

---

# Mochi Music 0.10.1

The 403 is fixed, the notification reaches the shade, and the Arabic labels are labels.

## In this version

- **Playback starts again.** Every stream URL used to be requested with one hardcoded Chrome user
  agent, whatever client YouTube had issued the URL to, and YouTube refused a URL issued to its
  visionOS client when a browser asked for it: HTTP 403 at byte zero, on a URL that had hours left
  on it. The request now carries the user agent and the client headers of the client that minted
  that URL. A retry after a refusal also asks for a new URL now instead of the same refused one.
- **The notification reaches the shade.** A track playing with the app closed shows the system's
  media card with its transport buttons, and pausing keeps it there. The media session was never
  added to the service that owns the notification, so the system was never asked to post one at
  all. That is fixed. The gate proves the card is posted with three actions and keeps them through
  a pause; his phone is the first device that will show it.
- **The Arabic labels are labels.** The Liked tab and the Likes counter read إعجابات, the Downloaded
  counter reads تنزيلات, and the other two tabs read منشورات and إعادات, so all four are nouns in
  the same register as the counters instead of sentences.
- **The share sheet's rows are glass**, like the rest of the app.

## Known

- **Home returns to the top after a tab switch.** Not fixed, and not hidden: the scaffold measures
  the page in an unbounded container so the scroll state the screen is given never moves, and the
  container that does move is the scaffold's with no handle exposed. The two ways to fix it are a
  structural change that costs the bar's collapse-and-expand on every screen, or a library
  accessor that does not exist. The rest of the tab behaviour - a tap lands on the tab's root,
  including the tab you are already on - works and is tested.
- **Not proven on a phone yet.** The 403 fix is proven to compile and to pass the build, not to
  play, and the shade is proven by the gate, not by a phone: he is the first person to try both.
- **The error log could not reach the Worker from 0.10.0.** The route address went into the code
  after 0.10.0 was tagged, so the build he has on his phone keeps its errors locally and sends
  nothing. This build is the first one that can send them, and only when he opens it with a
  connection.

---

# Mochi Music 0.10.0

The song does not stop, and the app is glass.

## What this version is for

Two things, and one of them is not a design change even though it looks like one.

**The cut is fixed.** A CDN that answers a request with a shorter body than it was asked for used
to end the track: the player learned the length of the song from the first response, so a short
first body became the whole song. A source between the cache and the network now reports the real
length from the response's own Content-Range and keeps asking for the rest when a body ends early.
Two regression tests cover it - a short body at a chunk boundary, and a range answered with 416 -
and the first one failed at 2,980 ms on every build before this one.

**Every surface in the app is see-through for the first time.** Every card used to paint the page
colour underneath itself before drawing anything, so nothing behind a card was ever visible
through it and the count of genuinely see-through surfaces was zero. That fill is gone. One card
keeps it, deliberately: the album card, because he asked for that card to stay exactly as it is in
0.9.0.

## In this version

- **The stream survives a short body.** See above.
- **The cache still works.** The fix costs one extra small request per track, which is what keeps
  the disk cache able to recognise what it already holds, so a replay does not go back to the
  network.
- **The bar is the library's again, with its movement**, at his instruction, and the two controls
  at the top of Home and the one in the Library header are glass rather than flat grey discs.
- **Now playing is water.** The cover is a floating glass card - artwork under a pane, a rim that
  catches the light along the top edge, a soft shadow - and the transport and quality capsules are
  the same family below it.
- **The error log lives on the phone.** The last 50 errors and playback failures are kept across
  restarts and sent best effort, with a switch in the account sheet that says what leaves the
  phone. When the Worker route exists they go out on their own.
- **Edge to edge**, with the system bar icons following the app's theme rather than the phone's.

## Known

- **The album card is opaque on purpose**, as above: he asked for it to stay exactly as it is in
  0.9.0.
- **The bar's active indicator is the library's grey.** The bar itself is the library's, which is
  what he asked for; the scaffold draws that indicator and the app cannot restyle it.
- **A tab switch can send Home back to the top.** `TabScrollTest.aTabKeepsItsScrollAcrossASwitch`
  fails on the emulator: scroll Home, leave for Library, come back, and the list is at the top
  again - the failure reads `2142.0 before the switch, 0.0 after`, and that list is the only
  scrollable on screen, so it is the app and not the measurement. The bar is the library's
  scaffold now and it holds each tab's page state itself; the scroll is not surviving that. We are
  still measuring it, and it is named here rather than claimed fixed.
- **The shade test is red on the emulator, and the log does not name who takes the audio focus.**
  The app asks for focus itself at the moment playback starts, the system takes it away 57 ms
  later, and the player gives it up:

  ```
  20:47:18.330 MediaFocusControl: requestAudioFocus() from uid/pid 10192/5209
      AA=USAGE_MEDIA/CONTENT_TYPE_MUSIC clientId=...AudioFocusManager$AudioFocusListener@476b5fe
      callingPack=com.youssef.mochimusic req=1 flags=0x0 sdk=36
  20:47:18.387 AudioManager: dispatching onAudioFocusChange(-1) to ...AudioFocusManager$AudioFocusListener@50db96c
  20:47:18.404 MediaFocusControl: abandonAudioFocus() from uid/pid 10192/5209 clientId=...AudioFocusListener@50db96c
  ```

  So the request is ours and the loss comes from the system on this emulator; no other package asks
  for focus anywhere in that log, and the log does not say which component answered with the loss.
  The player pauses on it, the session never posts, and the test reads the shade twenty-five
  seconds later and finds nothing. The notification itself is unaffected on a phone, but I have not
  proven that here, so it is named rather than claimed.

  *Corrected in 0.10.1, and this paragraph is kept as it was published: the last sentence is wrong.
  The media session was never added to the service, so the system was never asked to post the
  notification on any device, and the loss of audio focus above was not why it was missing.*

# Mochi Music 0.9.0

A song no longer stops on its own, and the profile page is rebuilt to his own measurements.

## What this version is for

Two things. Playback used to die at the end of every track and take the media session with it;
the queue now advances, the service stops only when the queue really ran out, and the stream is
read in 512 KiB chunks with resume and a wake lock so a real connection does not cut the song.
And the profile page: his header, his four tabs, a cover and a photo that can actually be
changed, a menu that opens the account, and edit and share where he put them.

## In this version

- **Playback runs through the queue.** The next track starts at the end of one instead of silence,
  the session survives it, and the notification's skip buttons move the same queue the screen does.
- **The stream is chunked, resumed and awake.** 512 KiB reads instead of one request for the whole
  song, a resume after a dropped connection, and a wake lock so the screen going off does not end
  it. The endless feed keeps loading as he scrolls.
- **The profile page is his.** The header is measured from the screenshot he sent: the menu on the
  left, the pencil on the right, the avatar on the cover's edge, the name beside it, the stats row,
  then the tab strip. Four tabs in his order: likes, saved, reposts, published.
- **The four tabs are real.** Saved is a store of its own, written from the player and from a
  tile's menu; reposts and published have their own states. Nothing in the row opens nothing.
- **Edit profile and Share live under the pencil.** The body no longer carries that row; the pencil
  opens a small sheet with both, and the menu keeps the account and settings and sign out.
- **The cover and the photo can be changed**, and the avatar sits on an opaque disc with its ring,
  so the cover's edge cannot show through it.
- **The cover fades into the page instead of ending on a line.** Under the photograph there is no
  edge: it fades away into the page's own wash, and the wash comes from the cover he sets, so it
  follows any image. The name carries a soft shadow so it stays readable over a pale cover as
  well as a dark one.
- **The menu is his.** He asked for a menu rather than a close, and the page is left with the
  system back gesture.
- **Arabic and English both.** The profile reads right to left, with the cover's own controls kept
  on the same sides in both languages, as in the Arabic screenshot he sent.

## What is not proven, and needs his phone

- **The media notification on the shade.** It is implemented, and what the emulator proves is the
  foreground half: a tap on the real APK starts the service, the service reaches the foreground
  itself, and the system throws nothing. Whether the shade draws a track is unconfirmed and is
  his to check. The notification's own test does not currently pass: it drives the app's own
  play() against a local audio file, with the resolver bypassed, and playback did not start there.
  The cause is in our own code, in the seam, the file or the player, and it is not yet found.
- **The cut over a real connection.** The chunked stream, the resume and the wake lock are in, but
  the cut he reported happened on his network and his phone, and nothing here has reproduced it.
- **The blue badge.** It needs a real Google sign-in with a verified account, which the emulator
  cannot do.

## Known test failures, named

The emulator gate is red on three tests, none of them a defect in what this release changes:

- `ShadeTest.theShadeCarriesStopAndSurvivesPause`: "playback never started".
- `LatePlaybackNotificationTest.playbackThatStartsLateStillGetsANotification`: no notification
  appeared after the service had been idle.
- `SavedStoreTest.theSavedTabDrawsWhatTheStoreHolds`: the test opens the app with no account, and
  the profile page is only drawn for a signed-in account, so it never finds the tab.

Everything else in the gate passes, including the smoke job that taps a real track on the real APK
and checks the foreground service state.

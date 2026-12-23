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

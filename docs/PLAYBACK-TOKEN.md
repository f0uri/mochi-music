# The proof-of-origin token path: keep it, or remove it

Written 2026-12-25 evening, the day 0.11.4 played on his phone. This decision is open. It is written
down here because the next person to make it will otherwise make it from memory, and the memory of
this path is that it "was tried", which is not the same as it having worked.

## What it is

- `resolver/.../PoTokens.kt` mints a BotGuard token in a local WebView, behind the `PoTokenProvider`
  interface.
- `resolver/.../YouTubeAudioResolver.kt` asks the InnerTube `WEB` client with that token first, before
  any tokenless client, and carries `pot=` on the resolution record.
- `resolver/.../ResolutionCache.kt` (`requireToken`) stops serving a tokenless cached URL once a token
  can be minted, so the new path is not hidden behind an old answer.

## What it has actually done

Nothing that any record shows.

- Every playback entry the phone has ever sent carries `pot=false`, including both 0.11.4 entries on
  2026-12-25 (`18:14:38` and `18:25:05`, `source=newpipe:VISIONOS`, `code=403`,
  `body=tail=403 first=206 cause=probe`). `pot=false` means the URL that was tried carried no token.
  No entry has ever carried `pot=true`.
- The play that worked on 0.11.4 worked by rotation, not by token. The VISIONOS URL was refused at
  probe time, the refusal was recorded against that source, and a different client answered. That is
  the two-resolver fix. The token never entered the request that played.

## The cost of keeping it

The token attempt runs first on every resolve. A mint that throws does not disappear into nothing: it
adds one attempt ahead of every play, before the rotation that actually produces music can start. So
the price of an unproven subsystem here is paid on every track, on the path that works.

That is read from the code, not measured. Nothing has timed it on a phone, and this file does not
claim a number for it.

## What would settle it

- One entry with `pot=true` on an `innertube:WEB` line. That proves the mint produces something the
  app can use, and the path earns its place.
- One `mint | failed` line from the recovery instrumentation (commit `fef20cb`, not yet in a build),
  naming the mint's failure reason. That turns "never contributed" into a known failure, which is a
  thing that can be fixed rather than a thing that can only be guessed at.
- Neither, after a build that carries that instrumentation: remove it. An unproven subsystem in an app
  he wants to sell is a liability, and the removal is small: drop the WEB attempt, the minter, and the
  cache rule, and the rotation that plays music is untouched.

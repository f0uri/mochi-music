#!/usr/bin/env bash
# One instrument run, checked. The emulator action runs each script line in its own shell, so
# the check lives in a file instead of a function.
set -u
# Each call stands alone: the app is stopped first so every shot starts from a cold process.
adb shell am force-stop com.youssef.mochimusic || true
# Bounded. A shot whose screen never settles waits on Compose's idle signal for ever, and one
# hung run takes the whole screenshots job with it: three gates in a row ran twenty-five minutes
# and published no pictures at all. A shot that cannot finish in four minutes is a failed shot,
# and the rest of the set still gets taken.
timeout --signal=KILL 240 adb shell am instrument -w "$@" com.youssef.mochimusic.test/androidx.test.runner.AndroidJUnitRunner > /tmp/instrument.log 2>&1
rc=$?
tail -40 /tmp/instrument.log
# Pull what the device has written after every run, not once at the end: one failing screen must
# not throw away the proof the other screens already produced.
mkdir -p out
adb exec-out run-as com.youssef.mochimusic tar cf - -C files . 2>/dev/null | tar xf - -C out 2>/dev/null || true

if [ $rc -eq 137 ] || [ $rc -eq 124 ]; then
  mkdir -p out
  echo "::error::instrument timed out after 240s: $*"
  cp /tmp/instrument.log "out/timeout-$(echo "$*" | tr ' /' '__').log" || true
  exit 1
fi

if [ $rc -ne 0 ] || ! grep -q '^OK (' /tmp/instrument.log; then
  # A failing shot needs its trace, not a tail: the crash buffer and the last logcat lines go
  # into the artifact so the next run explains itself.
  mkdir -p out
  adb logcat -d -b crash -t 400 >> /tmp/instrument.log 2>&1 || true
  adb logcat -d -t 800 >> /tmp/instrument.log 2>&1 || true
  cp /tmp/instrument.log "out/failed-$(echo "$*" | tr ' /' '__').log" || true
  echo "::error::instrument failed: $*"
  exit 1
fi

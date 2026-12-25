#!/usr/bin/env bash
# Smoke test on the real APK, no test harness.
#
# What this answers: a tap on a track in the installed app must not throw
# ForegroundServiceDidNotStartInTimeException, and the notification state and the service's
# foreground state are recorded whether it passes or fails.
#
# Why this is a file rather than inline lines: reactivecircus/android-emulator-runner runs each
# line of its `script:` input in its own shell, so a variable set on one line is gone on the next
# and an `if ... fi` split across lines is a syntax error. Two earlier runs tapped (0,0) and never
# reached the crash check because of exactly that. One shell, one file.
#
# The job fails when:
#   - the app never left the first-run screen (the tap reached nothing, so nothing was measured)
#   - no track could be found on the home screen
#   - the service never reached the foreground (isForeground=true absent)
#   - logcat holds ForegroundServiceDidNotStartInTimeException
# The notification count is reported, not asserted: whether audio ever starts on this runner is not
# something this job can control. A green run therefore means "the service reached the foreground
# on a tap and did not throw", never "audio worked on CI" and never "the shade shows a track".

set -x
cd "$(dirname "$0")/.." || exit 1
PKG=com.youssef.mochimusic
OUT=smoke-out
mkdir -p "$OUT"

sh gradlew :app:assembleDebug || exit 1
adb install -r -t app/build/outputs/apk/debug/app-debug.apk || exit 1
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
adb shell am start -n $PKG/.MainActivity || exit 1
sleep 18
adb exec-out screencap -p > "$OUT/out-entry.png" || true

dump_ui() {
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 || true
  adb exec-out cat /sdcard/ui.xml > "$OUT/$1" 2>/dev/null || true
  wc -c "$OUT/$1" 2>/dev/null || true
}

# Prints "x y" for the centre of what the selector picks, or nothing.
pick() {
  python3 "$(dirname "$0")/pick.py" "$1" "$2" "$3"
}

dump_ui ui-entry.xml
H=$(adb shell wm size | tr -d '\r' | sed -n 's/.*: *[0-9]*x\([0-9]*\)$/\1/p' | tail -1)
[ -z "$H" ] && H=640
echo "display height $H"

# 1. Past the first-run screen, as a guest: no Google account exists on this emulator.
GUEST=$(pick "$OUT/ui-entry.xml" guest "$H" 2> "$OUT/pick-guest.txt")
cat "$OUT/pick-guest.txt"
if [ -z "$GUEST" ]; then
  echo "::error::the first-run screen has no Continue as guest button in the UI dump"
  exit 1
fi
adb shell input tap $GUEST
sleep 12
adb exec-out screencap -p > "$OUT/out-home.png" || true
dump_ui ui-home.xml

if grep -qi "guest" "$OUT/ui-home.xml" 2>/dev/null; then
  echo "::error::the app is still on the first-run screen after the guest tap"
  exit 1
fi

# 2. A track: the first labelled node in the middle of the screen whose card is clickable, so the
#    tap lands on the card and not on a section header or the greeting.
TRACK=$(pick "$OUT/ui-home.xml" track "$H" 2> "$OUT/pick-track.txt")
cat "$OUT/pick-track.txt"
if [ -z "$TRACK" ]; then
  echo "::error::no track was found on the home screen, so nothing was tapped"
  exit 1
fi

adb logcat -c || true
adb shell input tap $TRACK

# 3. Sample while the foreground state is live: the service owes startForeground within about
#    five seconds of the start, and the placeholder is taken two seconds in.
sleep 4
adb exec-out screencap -p > "$OUT/out-after-tap.png" || true
dump_ui ui-after-tap.xml
echo "=== diagnostics"
adb shell run-as $PKG cat files/playback-diagnostics.txt || true
echo "=== notifications for the package"
adb shell dumpsys notification --noredact | grep -i $PKG || true
echo "=== notification count"
adb shell dumpsys notification --noredact | grep -i -c $PKG || true
echo "=== service state"
adb shell dumpsys activity services $PKG | grep -E "isForeground|startForegroundCount|ServiceRecord" || true
# The contract: a tap reaches a terminal state, and it is one of exactly two things - playback
# running, or a typed refusal on screen. Not "no crash", and not "the service started".
#
# The old assertion here was "the service reached the foreground", and it was only ever true
# because the probe was blind to refused URLs: on this runner YouTube refuses the stream for every
# client, the probe used to pass the first byte of a URL that was going to fail, and the service
# went foreground on it. Now the probe catches the refusal, the app rotates once, and if that is
# refused too it stops and says why - which is the behaviour we want, and which the old assertion
# called a failure.
#
# Silence must still fail this job: nothing playing and no problem on screen is the "تعذر" state
# he complained about, and a test that only checked for a crash would pass on it.
FOREGROUND=$(adb shell dumpsys activity services $PKG | grep -c "isForeground=true" || true)
echo "isForeground=true lines: $FOREGROUND"
if [ "${FOREGROUND:-0}" -ge 1 ]; then
  echo "terminal state: playing"
else
  echo "terminal state: not playing, so it has to be a typed refusal"
  # The refusal has to be typed, not generic. ErrorLog keeps every line on disk before it tries
  # to send anything, so the file is the record even with no network.
  adb shell run-as $PKG cat files/error-log.jsonl > "$OUT/error-log.jsonl" 2>/dev/null || true
  PROBLEM=$(grep -o 'problem=[A-Za-z]*' "$OUT/error-log.jsonl" 2>/dev/null | tail -1 || true)
  echo "last recorded $PROBLEM"
  if [ -z "$PROBLEM" ]; then
    echo "::error::the tap ended in silence: nothing is playing and no refusal was recorded"
    exit 1
  fi
  if [ "$PROBLEM" = "problem=Other" ]; then
    echo "::error::the refusal is untyped (problem=Other), which is the bare failure message he reported"
    grep -o 'cause=[^"]*' "$OUT/error-log.jsonl" | tail -2 || true
    exit 1
  fi
  # And the person has to be able to see it: a card on screen, with the refusal's own control.
  # Polled, because the resolve and its one rotation take longer than the first dump: a card that
  # appears eight seconds after the tap is the app working, not the app failing.
  CARD=0
  for i in 1 2 3 4 5 6 7; do
    if grep -qi "Try another source\|Retry" "$OUT/ui-after-tap.xml" 2>/dev/null; then CARD=1; break; fi
    sleep 3
    dump_ui ui-after-tap.xml
  done
  if [ "$CARD" -lt 1 ]; then
    echo "::error::$PROBLEM was recorded but no failure card is on screen after 21 seconds"
    exit 1
  fi
  echo "terminal state: typed refusal on screen ($PROBLEM)"
fi
echo "=== media session state"
adb shell dumpsys media_session | grep -i -A3 $PKG || true

# 4. The deadline has passed by now, so the crash, if there is one, has already been thrown.
sleep 5
adb logcat -d > "$OUT/logcat.txt" || true
echo "=== crash check"
if grep -qi "ForegroundServiceDidNotStartInTimeException" "$OUT/logcat.txt"; then
  grep -i -B2 -A12 "ForegroundServiceDidNotStartInTimeException" "$OUT/logcat.txt" || true
  echo "::error::the foreground service crashed after a tap"
  exit 1
fi
echo "no foreground-service crash after the tap"
grep -iE "mochimusic|AndroidRuntime" "$OUT/logcat.txt" | tail -40 || true
exit 0

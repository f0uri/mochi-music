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
#   - logcat holds ForegroundServiceDidNotStartInTimeException
# The notification count is reported, not asserted: the runner's IP is bot-gated by YouTube, so
# whether audio ever starts is not something this job can control.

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

# Prints "x y" for the centre of the node the selector picks, or nothing.
pick() {
  python3 - "$1" "$2" "$3" <<'PY'
import re, sys
import xml.etree.ElementTree as ET
path, mode, height = sys.argv[1], sys.argv[2], float(sys.argv[3])
try:
    root = ET.parse(path).getroot()
except Exception:
    sys.exit(0)
nav = {"home", "search", "library", "saved", "profile", "settings", "menu", "back"}
def label(n):
    return (n.get("text") or "") + " " + (n.get("content-desc") or "")
for n in root.iter("node"):
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds") or "")
    if not m:
        continue
    x1, y1, x2, y2 = map(int, m.groups())
    cx, cy = (x1 + x2) // 2, (y1 + y2) // 2
    text = label(n).strip()
    if mode == "guest":
        if "guest" in text.lower():
            print(cx, cy); print("PICKED guest: " + text, file=sys.stderr); sys.exit(0)
    else:
        if n.get("clickable") != "true" or not text:
            continue
        if text.lower().strip() in nav:
            continue
        if not (0.20 * height < cy < 0.80 * height):
            continue
        print(cx, cy); print("PICKED track: " + text, file=sys.stderr); sys.exit(0)
PY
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
sleep 8
adb exec-out screencap -p > "$OUT/out-home.png" || true
dump_ui ui-home.xml

if grep -qi "guest" "$OUT/ui-home.xml" 2>/dev/null; then
  echo "::error::the app is still on the first-run screen after the guest tap"
  exit 1
fi

# 2. A track: the first clickable, labelled node in the middle of the screen.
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

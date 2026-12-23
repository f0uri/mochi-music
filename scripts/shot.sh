#!/usr/bin/env bash
# One instrument run, checked. The emulator action runs each script line in its own shell, so
# the check lives in a file instead of a function.
set -u
adb shell am instrument -w "$@" com.youssef.mochimusic.test/androidx.test.runner.AndroidJUnitRunner > /tmp/instrument.log 2>&1
rc=$?
tail -6 /tmp/instrument.log
if [ $rc -ne 0 ] || ! grep -q '^OK (' /tmp/instrument.log; then
  echo "::error::instrument failed: $*"
  exit 1
fi

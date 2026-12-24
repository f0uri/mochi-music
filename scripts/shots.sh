#!/usr/bin/env bash
# The whole screenshot set, in one process.
#
# The emulator action runs every line of the workflow's script in its own shell, so a helper
# function or a counter kept in a variable does not survive from one line to the next: the first
# attempt at this wrote `run_shot() {` as a line of its own and the job died before it took a
# single picture. The set therefore lives in a file, called from the workflow as one line.
#
# Every shot runs whatever the one before it did. A shot that fails is named here, in the run
# summary and in the job's own error, and the job still ends red - but the pictures that did come
# out are published, because a red job that keeps its evidence is worth more than a red job that
# threw twenty shots away for one. His call, 1:55am.
set -u
FAILED=""
shot() {
  local label="$1"; shift
  if bash scripts/shot.sh "$@"; then
    echo "shot ok: $label"
  else
    echo "shot failed: $label"
    FAILED="$FAILED $label"
  fi
}
night() {
  adb shell cmd uimode night "$1" || true
  sleep 3
}
mkdir -p out

night no
shot entry-en -e class com.youssef.mochimusic.ShotsTest -e shot entry -e lang en
shot entry-ar -e class com.youssef.mochimusic.ShotsTest -e shot entry -e lang ar
shot profile-ar -e class com.youssef.mochimusic.ShotsTest -e shot profile -e lang ar
shot profile-en -e class com.youssef.mochimusic.ShotsTest -e shot profile -e lang en
shot profile-grid-en -e class com.youssef.mochimusic.ShotsTest -e shot profile-grid -e lang en
shot profile-nocover-en -e class com.youssef.mochimusic.ShotsTest -e shot profile-nocover -e lang en
shot profile-nocover-ar -e class com.youssef.mochimusic.ShotsTest -e shot profile-nocover -e lang ar
shot profile-actions-en -e class com.youssef.mochimusic.ShotsTest -e shot profile-actions -e lang en
shot profile-actions-ar -e class com.youssef.mochimusic.ShotsTest -e shot profile-actions -e lang ar
shot profile-brightcover-en -e class com.youssef.mochimusic.ShotsTest -e shot profile-brightcover -e lang en
shot profile-badge-en -e class com.youssef.mochimusic.ShotsTest -e shot profile-badge -e lang en
shot profile-badge-ar -e class com.youssef.mochimusic.ShotsTest -e shot profile-badge -e lang ar
shot edit-en -e class com.youssef.mochimusic.ShotsTest -e shot edit -e lang en
shot edit-art-en -e class com.youssef.mochimusic.ShotsTest -e shot edit-art -e lang en
shot edit-art-pale-en -e class com.youssef.mochimusic.ShotsTest -e shot edit-art-pale -e lang en
shot edit-badge-en -e class com.youssef.mochimusic.ShotsTest -e shot edit-badge -e lang en
shot language-en -e class com.youssef.mochimusic.ShotsTest -e shot language -e lang en
shot home-en -e class com.youssef.mochimusic.ShotsTest -e shot home -e lang en
shot album-en -e class com.youssef.mochimusic.ShotsTest -e shot album -e lang en
shot menu-en -e class com.youssef.mochimusic.ShotsTest -e shot menu -e lang en
shot player-en -e class com.youssef.mochimusic.ShotsTest -e shot player -e lang en
shot profile-brightcover-en -e class com.youssef.mochimusic.ShotsTest -e shot profile-brightcover -e lang en
shot artist-en -e class com.youssef.mochimusic.ShotsTest -e shot artist -e lang en
shot genre-en -e class com.youssef.mochimusic.ShotsTest -e shot genre -e lang en
shot search-en -e class com.youssef.mochimusic.ShotsTest -e shot search -e lang en
shot results-en -e class com.youssef.mochimusic.ShotsTest -e shot results -e lang en
shot results-ar -e class com.youssef.mochimusic.ShotsTest -e shot results -e lang ar
shot library-list-en -e class com.youssef.mochimusic.ShotsTest -e shot library-list -e lang en
shot share-en -e class com.youssef.mochimusic.ShotsTest -e shot share -e lang en
shot account-ar -e class com.youssef.mochimusic.ShotsTest -e shot account -e lang ar
shot account-guest-en -e class com.youssef.mochimusic.ShotsTest -e shot account-guest -e lang en
shot menu-en -e class com.youssef.mochimusic.ShotsTest -e shot menu -e lang en
shot player-en -e class com.youssef.mochimusic.ShotsTest -e shot player -e lang en
shot profile-brightcover-ar -e class com.youssef.mochimusic.ShotsTest -e shot profile-brightcover -e lang ar
shot album-scrolled-en -e class com.youssef.mochimusic.ShotsTest -e shot album-scrolled -e lang en
night yes
shot edit-art-en -e class com.youssef.mochimusic.ShotsTest -e shot edit-art -e lang en
shot edit-art-pale-en -e class com.youssef.mochimusic.ShotsTest -e shot edit-art-pale -e lang en
shot entry-en -e class com.youssef.mochimusic.ShotsTest -e shot entry -e lang en
shot entry-ar -e class com.youssef.mochimusic.ShotsTest -e shot entry -e lang ar
shot profile-ar -e class com.youssef.mochimusic.ShotsTest -e shot profile -e lang ar
shot profile-en -e class com.youssef.mochimusic.ShotsTest -e shot profile -e lang en
shot home-en -e class com.youssef.mochimusic.ShotsTest -e shot home -e lang en
shot album-en -e class com.youssef.mochimusic.ShotsTest -e shot album -e lang en
shot album-scrolled-en -e class com.youssef.mochimusic.ShotsTest -e shot album-scrolled -e lang en
shot menu-en -e class com.youssef.mochimusic.ShotsTest -e shot menu -e lang en
shot player-en -e class com.youssef.mochimusic.ShotsTest -e shot player -e lang en
shot profile-brightcover-en -e class com.youssef.mochimusic.ShotsTest -e shot profile-brightcover -e lang en
shot artist-en -e class com.youssef.mochimusic.ShotsTest -e shot artist -e lang en
shot genre-en -e class com.youssef.mochimusic.ShotsTest -e shot genre -e lang en
shot search-en -e class com.youssef.mochimusic.ShotsTest -e shot search -e lang en
shot results-en -e class com.youssef.mochimusic.ShotsTest -e shot results -e lang en
shot results-ar -e class com.youssef.mochimusic.ShotsTest -e shot results -e lang ar
shot library-list-en -e class com.youssef.mochimusic.ShotsTest -e shot library-list -e lang en
shot share-en -e class com.youssef.mochimusic.ShotsTest -e shot share -e lang en
shot edit-en -e class com.youssef.mochimusic.ShotsTest -e shot edit -e lang en
shot language-en -e class com.youssef.mochimusic.ShotsTest -e shot language -e lang en

# The app's own files, once, after the last shot: the diagnostics the tests write.
adb exec-out run-as com.youssef.mochimusic tar cf - -C files . 2>/dev/null | tar xf - -C out 2>/dev/null || true
ls -la out
CHECK=0
python3 scripts/check-shots.py out || CHECK=$?
if [ -n "$FAILED" ] || [ "$CHECK" -ne 0 ]; then
  {
    echo "### Shots"
    echo ""
    if [ -n "$FAILED" ]; then
      echo "Shots that failed:$FAILED"
    else
      echo "Every shot ran; check-shots failed (code $CHECK)."
    fi
  } >> "${GITHUB_STEP_SUMMARY:-/dev/null}"
  echo "::error::shot job failed - shots:$FAILED check-shots:$CHECK"
  exit 1
fi
echo "every shot ok"

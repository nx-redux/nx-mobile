#!/bin/bash
# Launches each game in a list through the GAME hook, lets it run, takes a screenshot, quits it with GAME_STOP and
# checks the log: the check for faults only a shrunk build has (a class or method the shrinker dropped).
#
#   tools/device-tests/launch_sweep.sh SERIAL GAMES.txt OUT_DIR
#
# GAMES.txt: one game a line, "TAG|absolute ROM path on the device|seconds to run" (seconds optional, 20).
# Needs a build with the test hooks (debug or perf) installed as NX Redux Dev. GAME_STOP quits as Save & Quit does,
# so each game's resume point moves: back up the home's .userdata and Saves first and put them back afterwards.
# A line fails when the game was not running, its process outlived the quit by 20 s, the device was locked, or the
# app's own log lines hold a crash, an ANR or a missing class, method or field. Look at the screenshots too: a game that never
# draws still passes.
set -u
S=$1; LIST=$2; OUT=$3; P=com.nxredux.mobile.dev
[ -f "$LIST" ] || { echo "no game list: $LIST" >&2; exit 2; }
mkdir -p "$OUT"
sh() { adb -s "$S" shell "$@" </dev/null; }
fails=0
while IFS='|' read -r tag rom boot; do
  [ -z "$tag" ] && continue
  n=$(echo "$tag-$(basename "$rom")" | tr -c 'A-Za-z0-9-\n' _)
  sh "if dumpsys window | grep -q isKeyguardShowing=true || dumpsys power | grep -q mWakefulness=Asleep; then input keyevent WAKEUP; sleep 1; input keyevent BUTTON_A; sleep 1.5; input keyevent HOME; sleep 2; fi"
  # Android 15 refuses a game started from the background: the app is brought to the front first.
  sh "am start -n $P/com.nxredux.mobile.LaunchActivity" >/dev/null 2>&1; sleep 4
  since=$(sh "date '+%m-%d %H:%M:%S.000'" | tr -d '\r')
  sh "am start -n $P/com.nxredux.mobile.test.NxTestActivity -a com.nxredux.mobile.test.GAME --es path '$(printf %s "$rom" | sed "s/'/'\\\\''/g")' --es tag '$tag'" >/dev/null 2>&1
  sleep "${boot:-20}"
  locked=$(sh "dumpsys window | grep -c isKeyguardShowing=true" | tr -d '\r')
  pid=$(sh "pidof $P:game" | tr -d '\r')
  sh "screencap -p /sdcard/nxtest-shot.png"; adb -s "$S" pull /sdcard/nxtest-shot.png "$OUT/$n.png" >/dev/null 2>&1
  sh "am start -n $P/com.nxredux.mobile.test.NxGameStopActivity -a com.nxredux.mobile.test.GAME_STOP" >/dev/null 2>&1
  t=0; while [ $t -lt 20 ] && [ -n "$(sh "pidof $P:game" | tr -d '\r')" ]; do sleep 1; t=$((t+1)); done
  left=$(sh "pidof $P:game" | tr -d '\r'); [ -n "$left" ] && sh "am force-stop $P"
  adb -s "$S" logcat -d -t "$since" > "$OUT/$n.log" 2>/dev/null
  # Only lines from the app's two processes, or naming it: another app's crash is not this game's.
  mainpid=$(sh "pidof $P" | tr -d '\r')
  bad=$(grep -E "FATAL EXCEPTION|JNI DETECTED ERROR|NoSuchFieldError|NoSuchMethodError|ClassNotFoundException|NoClassDefFoundError|AbstractMethodError|Fatal signal|am_anr|stopped responding" "$OUT/$n.log" \
    | grep -c -E " (${pid:-x}|${mainpid:-x}) |$P")
  ok=ok; { [ -z "$pid" ] || [ -n "$left" ] || [ "$bad" != 0 ] || [ "$locked" != 0 ]; } && { ok=FAIL; fails=$((fails+1)); }
  echo "$ok $tag | $(basename "$rom") | running=${pid:+yes} closed_in=${t}s left=${left:-no} log_faults=$bad locked=$locked"
  sleep 2
done < "$LIST"
sh "rm -f /sdcard/nxtest-shot.png"
exit $((fails > 0))

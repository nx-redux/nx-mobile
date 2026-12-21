#!/bin/bash
# One automated round of Wii U Local Online on two phones (HOST, JOINER; a Fold serial switches to its gamepad keys and
# cover screen): install the dev APK (md5-checked), restart Mario Kart 8 on both, drive each into Online - One Player >
# (MODE: 0 Worldwide, 1 Regional) (host first), wait, then save screenshots and both Cemu logs. Local Online must be on
# in both phones' Wii U settings; one of them serves (the app's election). Mario Kart 8 keeps the last online row it
# was on, so MODE counts from there. The screen probes read the TV: Big Screen = TV for the game on both phones (SWAP
# once in the game; until picked, one display shows the GamePad).
#   HOST=<serial> HOST_GAME=<path on the host> JOINER=<serial> [JOINER_GAME=<path>] wiiu_local_online.sh <out dir> [--no-install]
# A Fold as the joiner also needs FOLD_SERIAL (its serial again) and FOLD_COVER (its cover display's id, from
# `dumpsys SurfaceFlinger --display-id`).
set -euo pipefail
OUT=${1:?out dir}; shift || true
INSTALL=1; [ "${1:-}" = "--no-install" ] && INSTALL=0
mkdir -p "$OUT"
cd "$(dirname "$0")/../.."
APP=com.nxredux.mobile.dev
APK=androidApp/build/outputs/apk/github/debug/androidApp-github-debug.apk
# the host and the joiner (FOLD_SERIAL switches that phone to its gamepad keys and cover screen)
NOVA=${HOST:?HOST: the adb serial of the host phone}; FOLD=${JOINER:?JOINER: the adb serial of the joining phone}
NOVA_GAME=${HOST_GAME:?HOST_GAME: the path of Mario Kart 8 on the host}
FOLD_GAME=${JOINER_GAME:-'/storage/emulated/0/NXReduxDev/Roms/Nintendo Wii U (WIIU)/MARIO KART 8 (US).wua'}
[ -z "${FOLD_SERIAL:-}" ] || : "${FOLD_COVER:?FOLD_COVER: the id of the cover display}"
is_fold() { [ -n "${FOLD_SERIAL:-}" ] && [ "$1" = "$FOLD_SERIAL" ]; }

wait_s() { perl -e "select(undef,undef,undef,$1)"; }
# the Nova's keys go through plain keyevents, the Fold's as a gamepad
press() { if ! is_fold "$1"; then adb -s "$1" shell input keyevent --longpress "KEYCODE_$2"; else adb -s "$1" shell input gamepad keyevent --longpress "KEYCODE_$2"; fi; wait_s "$3"; }
shot() { if is_fold "$1"; then adb -s "$1" exec-out "screencap -p -d $FOLD_COVER" > "$OUT/$2.png"; else adb -s "$1" exec-out screencap -p > "$OUT/$2.png"; fi; sips -Z 560 "$OUT/$2.png" >/dev/null; }
# Mario Kart 8's title screen is white where its menus are not
is_title() {
  shot "$1" probe-$1
  sips -s format bmp "$OUT/probe-$1.png" --out "$OUT/probe-$1.bmp" >/dev/null 2>&1
  # the Novas show the TV alone (Single screen: a 16:9 band from 12.5% to 87.5%); the Fold its skin's TV over GamePad
  if is_fold "$1"; then fx=0.12 fy=0.12; else fx=0.07 fy=0.26; fi
  read -r r g b < <(python3 -I tools/device-tests/wiiu_pixel.py "$OUT/probe-$1.bmp" $fx $fy)
  [ "$r" -gt 235 ] && [ "$g" -gt 235 ] && [ "$b" -gt 235 ]
}
# the main menu's selected row is yellow; rows as fractions of each phone's screenshot
yellow_at() { # <device> <fx> <fy>
  shot "$1" probe-$1
  sips -s format bmp "$OUT/probe-$1.png" --out "$OUT/probe-$1.bmp" >/dev/null 2>&1
  read -r r g b < <(python3 -I tools/device-tests/wiiu_pixel.py "$OUT/probe-$1.bmp" "$2" "$3")
  [ $((r - b)) -gt 80 ] && [ $((g - b)) -gt 60 ]
}
row_one() { if ! is_fold "$1"; then yellow_at "$1" 0.15 0.40; else yellow_at "$1" 0.11 0.146; fi; }
row_two() { if ! is_fold "$1"; then yellow_at "$1" 0.15 0.486; else yellow_at "$1" 0.11 0.183; fi; }
select_online_one() { # moves the main menu cursor to Online - One Player, correcting a missed or repeated press
  local d=$1 i
  for i in $(seq 1 10); do
    row_one "$d" && return 0
    if row_two "$d"; then press "$d" DPAD_UP 1.2; else press "$d" DPAD_DOWN 1.2; fi
  done
  echo "$d: could not select Online - One Player"; return 1
}
to_menu() { # waits for the title screen (up to 3 minutes), then presses A until it is gone
  local d=$1 i
  for i in $(seq 1 36); do is_title "$d" && break; wait_s 5; done
  is_title "$d" || { echo "$d: no title screen"; return 1; }
  for i in 1 2 3 4; do press "$d" BUTTON_A 6; is_title "$d" || return 0; done
  echo "$d: still on the title screen"; return 1
}
launch() { adb -s "$1" shell am start -n $APP/com.nxredux.mobile.test.NxTestActivity -a com.nxredux.mobile.test.GAME --es path "'$2'" --es tag WIIU >/dev/null; }
stop() { adb -s "$1" shell am start -n $APP/com.nxredux.mobile.test.NxTestActivity -a com.nxredux.mobile.test.GAME_STOP >/dev/null 2>&1 || true; }
online() { # main menu (Single Player) to the VS Race lobby
  local d=$1
  select_online_one "$d"
  press "$d" BUTTON_A 14   # Online - One Player: connects
  for _ in $(seq 1 ${MODE:-0}); do press "$d" DPAD_DOWN 0.8; done   # MODE: 0 Worldwide, 1 Regional
  press "$d" BUTTON_A 6    # the mode
  press "$d" BUTTON_A 6    # VS Race
  press "$d" BUTTON_A 3    # character
  press "$d" BUTTON_A 1.5; press "$d" BUTTON_A 1.5; press "$d" BUTTON_A 1.5   # kart, wheels, glider
}

for d in $NOVA $FOLD; do
  if [ $INSTALL = 1 ]; then
    adb -s $d install -r "$APK" >/dev/null
    p=$(adb -s $d shell pm path $APP | head -1 | sed 's/package://' | tr -d '\r')
    [ "$(adb -s $d shell md5sum "$p" | cut -d' ' -f1)" = "$(md5 -q "$APK")" ] || { echo "$d: installed APK does not match"; exit 1; }
  else
    stop $d
  fi
done
echo "installed/stopped; launching"
launch $NOVA "$NOVA_GAME"; launch $FOLD "$FOLD_GAME"
to_menu $NOVA; to_menu $FOLD
shot $NOVA nova-menu; shot $FOLD fold-menu
online $NOVA; shot $NOVA nova-lobby
# SKIP_JOINER=1: the joiner is left on the main menu (a new mode's menus are driven by hand first)
[ -n "${SKIP_JOINER:-}" ] && { echo "host in its lobby; joiner on the main menu"; exit 0; }
wait_s 5
online $FOLD
wait_s 30
shot $NOVA nova-joined; shot $FOLD fold-joined
# the vote, the race start, and the race itself; both hold A (accelerate), since Mario Kart 8 drops a player who
# sits idle in an online race. The Nova's own pad is written directly (a held button); the Fold, without a pad,
# gets back-to-back long presses.
hold_a() { if is_fold "$1"; then return 1; fi; adb -s "$1" shell "sendevent /dev/input/event7 1 304 $2; sendevent /dev/input/event7 0 0 0"; }
hold_a $NOVA 1; hold_a $FOLD 1 || fold_taps=1
end=$(( $(date +%s) + ${RACE_WAIT:-150} ))
while [ "$(date +%s)" -lt "$end" ]; do
  if [ -n "${fold_taps:-}" ]; then adb -s $FOLD shell input gamepad keyevent --longpress KEYCODE_BUTTON_A >/dev/null 2>&1; else sleep 1; fi
done
hold_a $NOVA 0; hold_a $FOLD 0 || true
shot $NOVA nova-end; shot $FOLD fold-end
for d in $NOVA $FOLD; do
  f=$(adb -s $d shell 'ls -t /storage/emulated/0/NXReduxDev/Logs/*WIIU-cemu.log | head -1' | tr -d '\r')
  adb -s $d pull "$f" "$OUT/cemu-$d.log" >/dev/null
  grep 'NX local online' "$OUT/cemu-$d.log" | grep -v 'resolve\|token' > "$OUT/trace-$d.txt" || true
done
echo "done: $OUT"

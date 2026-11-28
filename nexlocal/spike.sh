#!/bin/bash
# Wii U local online spike: point a phone's Cemu at the local game server, or back to offline.
#   spike.sh on  <adb serial> <server address> <pid>   writes system/Cemu/nx_local_online.txt (pid unique per phone)
#   spike.sh off <adb serial>                         removes it: Cemu is offline again
#   spike.sh log <adb serial> [out]                   pulls Cemu's log.txt (the "NX local online" lines show the mode)
# The server: ./gradlew :nexlocal:run --args="<server address>" (or nexlocal/build/install/nexlocal/bin/nexlocal).
set -euo pipefail
APP=com.nxredux.mobile.dev
CFG=files/system/Cemu/nx_local_online.txt
cmd=${1:-}; serial=${2:-}
[ -n "$cmd" ] && [ -n "$serial" ] || { sed -n '2,6p' "$0"; exit 1; }
case "$cmd" in
  on)
    host=$3; pid=$4
    adb -s "$serial" shell "run-as $APP sh -c 'mkdir -p files/system/Cemu && printf \"host=$host\nport=60000\npid=$pid\n\" > $CFG && cat $CFG'"
    ;;
  off)
    adb -s "$serial" shell "run-as $APP rm -f $CFG" && echo "removed"
    ;;
  log)
    out=${3:-cemu-$serial.log}
    adb -s "$serial" exec-out "run-as $APP cat files/system/Cemu/log.txt" > "$out"
    grep -n "NX local online\|nex\|NEX" "$out" | tail -40 || true
    echo "full log: $out"
    ;;
  *) sed -n '2,6p' "$0"; exit 1 ;;
esac

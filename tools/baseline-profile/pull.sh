#!/bin/bash
# Rewrites androidApp/src/main/baseline-prof.txt from the profile Android recorded on a device.
#
#   ./gradlew :androidApp:assembleGithubPerf -PnxNoShrink      the unshrunk build: its names are the source's, which
#   adb install -r androidApp/build/outputs/apk/github/perf/*.apk   is what the build expects in the profile
#   (use the app: start it, step through every Home and Games layout, open the other tabs; then leave it a minute)
#   tools/baseline-profile/pull.sh [adb serial]
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
pkg=com.nxredux.mobile.dev
adb=(adb); [ $# -gt 0 ] && adb=(adb -s "$1")
tmp=$(mktemp)
trap 'rm -f "$tmp"' EXIT
"${adb[@]}" shell pm dump-profiles --dump-classes-and-methods "$pkg" >/dev/null
"${adb[@]}" exec-out cat "/data/misc/profman/$pkg-primary.prof.txt" > "$tmp"
# No profile saved yet, or another package: the dump is empty or an error line, and must not replace the file.
[ "$(grep -c '^[HSP]*L' "$tmp")" -gt 1000 ] || { echo "no usable profile for $pkg on the device" >&2; exit 1; }
# The build's profile format has no inline-cache suffix ("+]...") and no array classes.
sed -e 's/+.*$//' "$tmp" | grep -v -e '^\[' -e '^$' | LC_ALL=C sort -u > "$root/androidApp/src/main/baseline-prof.txt"
wc -l < "$root/androidApp/src/main/baseline-prof.txt"

#!/usr/bin/env bash
# Device check of when the extra folders' art moves home: only on a user's Rescan or a Fetch by console, never on app
# start or resume; and a Replace fetch on an extra copy keeps a pick the copies share.
#
# Usage: extra-art-trigger-check.sh <adb serial> [home path] [extra id] [game]
#   home path: the app's home folder (default /sdcard/NXReduxDev)
#   extra id:  the extra's folder under Roms/.sources (default: the first one there)
#   game:      a Game Boy game on the extra folder only, with a hero in the home's .media/hero (default Donkey Kong)
# Needs the dev build (com.nxredux.mobile.dev) installed, the extra folder added in Settings -> Library and SteamGridDB
# on for the Replace step (it makes one request). Run by hand; it moves one hero file back and forth, and puts it back.
# Offline extras are not checked: adb cannot unmount the SD card without root.
set -u

SERIAL=${1:?usage: $0 <adb serial> [home path] [extra id] [game]}
HOME_DIR=${2:-/sdcard/NXReduxDev}
EXTRA_ID=${3:-}
NAME=${4:-Donkey Kong}
PKG=com.nxredux.mobile.dev
RECEIVER=$PKG/com.nxredux.mobile.test.NxTestReceiver
ACTION=com.nxredux.mobile.test
# The app reports refs by the real path (/storage/emulated/0/...), not the /sdcard link.
HOME_DIR=$(adb -s "$SERIAL" shell realpath "$HOME_DIR" | tr -d '\r')
GB_DIR="$HOME_DIR/Roms/Game Boy (GB)"
HHERO="$GB_DIR/.media/hero"
FAILS=0
COPIED_ROM=""

adb_() { adb -s "$SERIAL" "$@"; }
sh_() { adb_ shell "$@" | tr -d '\r'; }

pass() { echo "PASS  $1"; }
fail() { echo "FAIL  $1"; FAILS=$((FAILS + 1)); }
note() { echo "      $*"; }

WAIT=240
RESULT=""
send() {
    local act=$1 name=$2; shift 2
    adb_ shell "run-as $PKG rm -f files/nxtest/$name.json" >/dev/null 2>&1
    # adb shell joins its arguments into one remote command line: quote each, as paths hold spaces.
    local q=() a
    for a in "$@"; do q+=("'$a'"); done   # the values used here hold no single quote
    adb_ shell "am broadcast -n '$RECEIVER' -a '$ACTION.$act' ${q[*]}" >/dev/null 2>&1
    local end=$((SECONDS + WAIT)) out state
    while [ $SECONDS -lt $end ]; do
        out=$(adb_ exec-out run-as "$PKG" cat "files/nxtest/$name.json" 2>/dev/null | tr -d '\r')
        state=$(printf '%s' "$out" | python3 -c 'import sys,json
try: print(json.load(sys.stdin).get("state",""))
except Exception: print("")')
        if [ -n "$state" ] && [ "$state" != running ]; then RESULT=$out; return 0; fi
        sleep 2
    done
    RESULT=${out:-"{}"}
    return 1
}

py() { printf '%s' "$RESULT" | python3 -c "import sys,json; j=json.load(sys.stdin); $1"; }
REFPATH='lambda r: None if r is None else r.replace("file://","",1).split("?")[0]'

has_file() { [ "$(sh_ "[ -f '$1' ] && echo y")" = y ]; }
# The game's hero file in a folder, as a file name (empty when none).
hero_in() { sh_ "ls '$1' 2>/dev/null" | grep -i -m1 "^$NAME\\.\\(png\\|jpg\\|jpeg\\|webp\\)\$"; }

launch_app() { adb_ shell "monkey -p $PKG -c android.intent.category.LAUNCHER 1" >/dev/null 2>&1; }

# The hero back in the home folder, the copied ROM removed: whatever a step left.
restore() {
    local in_mirror
    in_mirror=$(hero_in "$MIRROR")
    if [ -n "${in_mirror:-}" ] && [ -z "$(hero_in "$HHERO")" ]; then
        sh_ "mkdir -p '$HHERO' && mv '$MIRROR/$in_mirror' '$HHERO/$in_mirror'"
        note "restore: hero moved back to the home folder"
    fi
    if [ -n "$COPIED_ROM" ]; then sh_ "rm -f '$COPIED_ROM'"; note "restore: copied ROM removed"; fi
}

if [ -z "$EXTRA_ID" ]; then
    EXTRA_ID=$(sh_ "ls '$HOME_DIR/Roms/.sources' 2>/dev/null" | head -1)
    : "${EXTRA_ID:?no extra folder under $HOME_DIR/Roms/.sources: pass its id}"
fi
MIRROR="$HOME_DIR/Roms/.sources/$EXTRA_ID/Game Boy/.media/hero"
trap restore EXIT

# prep: the game's hero into the extra's mirror, the marker cleared so the move looks at the extra again.
prep() {
    local h
    h=$(hero_in "$HHERO")
    if [ -n "$h" ]; then
        sh_ "mkdir -p '$MIRROR' && mv '$HHERO/$h' '$MIRROR/$h'" || return 1
    else
        h=$(hero_in "$MIRROR")
    fi
    [ -n "$h" ] || return 1
    HERO=$h
    # The hooks answer only with a menu running (an install or a force-stop leaves none): start it and ask again.
    local i
    for i in 1 2 3 4 5 6; do
        send ART_MOVED art_moved --ez clear true && py "sys.exit(0 if j.get('ok') and not j.get('marker') else 1)" && return 0
        launch_app
        sleep 5
    done
    return 1
}

# Moved home: the file is in the home folder and not in the mirror, the game's hero ref reads the home folder, the marker lists the extra.
assert_moved() {
    local label=$1 i
    # The rescan's move runs in the background after the scan ends: give it time to land.
    for i in $(seq 1 15); do has_file "$HHERO/$HERO" && ! has_file "$MIRROR/$HERO" && break; sleep 2; done
    if has_file "$HHERO/$HERO" && ! has_file "$MIRROR/$HERO"; then pass "$label: $HERO is in the home .media/hero, gone from the mirror"
    else fail "$label: home has it: $(has_file "$HHERO/$HERO" && echo y || echo n), mirror has it: $(has_file "$MIRROR/$HERO" && echo y || echo n)"; fi
    send ART_DUMP art_dump --es name "$NAME" || fail "$label: ART_DUMP did not answer"
    local r
    r=$(py "
rp = $REFPATH
hs = [rp(g['art']['hero']) for g in j.get('games', []) if g['art']['hero']]
print('ok' if hs and all(h.startswith('$HHERO/') for h in hs) else 'hero refs: %s' % hs)")
    if [ "$r" = ok ]; then pass "$label: the game's hero ref is in the home folder"; else fail "$label: $r"; fi
    send ART_MOVED art_moved
    if py "sys.exit(0 if '|$EXTRA_ID' in j.get('marker','') else 1)"; then pass "$label: the marker lists $EXTRA_ID"; else fail "$label: the marker lacks $EXTRA_ID: $(py "print(j.get('marker'))")"; fi
}

# Still in the mirror: not moved by whatever ran.
assert_stays() {
    if has_file "$MIRROR/$HERO" && [ -z "$(hero_in "$HHERO")" ]; then pass "$1: $HERO still in the mirror, not in the home .media/hero"
    else fail "$1: mirror has it: $(has_file "$MIRROR/$HERO" && echo y || echo n), home has one: $([ -n "$(hero_in "$HHERO")" ] && echo y || echo n)"; fi
}

echo "extra-art-trigger-check on $SERIAL: home $HOME_DIR, extra $EXTRA_ID, game $NAME"

echo "== a: prep"
HERO=""
if prep; then pass "a: $HERO is in $MIRROR, marker cleared"; else fail "a: no hero of $NAME in the home folder or the mirror"; echo "$FAILS CHECK(S) FAILED"; exit 1; fi

echo "== b: app start does not move it"
adb_ shell am force-stop "$PKG"
launch_app
sleep 25
assert_stays "b"

echo "== c: resume does not move it"
adb_ shell input keyevent HOME
sleep 2
launch_app
sleep 10
assert_stays "c"

echo "== d: the user's rescan moves it"
send ART_RESCAN art_rescan || fail "d: ART_RESCAN did not finish in ${WAIT}s"
assert_moved "d"

echo "== e: Fetch by console moves it before the queue"
if prep; then
    send ART_BULK art_bulk --es tag GB || fail "e: ART_BULK did not finish"
    note "bulk: $(printf '%s' "$RESULT" | tr -d '\n')"
    assert_moved "e"
else fail "e: prep found no hero"; fi

echo "== f: Replace keeps a pick the copies share"
EXTRA_ROM=$(sh_ "find /storage -maxdepth 5 -ipath '*/Roms/Game Boy/*' -iname '$NAME.*' -not -path '*/.media/*' -not -path '*/.sources/*' 2>/dev/null" | head -1)
if [ -z "$EXTRA_ROM" ]; then fail "f: no ROM of $NAME in an extra folder's Game Boy folder"; else
    ROM_FILE=$(basename "$EXTRA_ROM")
    COPIED_ROM="$GB_DIR/$ROM_FILE"
    sh_ "mkdir -p '$GB_DIR' && cp '$EXTRA_ROM' '$COPIED_ROM'"
    send ART_RESCAN art_rescan || fail "f: ART_RESCAN did not finish"
    send ART_DUMP art_dump --es name "$NAME" || fail "f: ART_DUMP did not answer"
    EXTRA_PATH=$(py "
g = [g for g in j['games'] if g['hidden'] or g['sourceId'] != 'home']
print(g[0]['gamePath'] if g else '')")
    if [ -z "$EXTRA_PATH" ]; then fail "f: no extra copy behind the home copy"; else
        SQ_BEFORE=$(py "print([g for g in j['games'] if not g['hidden'] and g['sourceId']=='home'][0]['art']['square'])")
        # Picking the option already in use writes nothing: option 1, then option 2 when 1 left the square as it was.
        send ART_PICK art_pick --es game "$EXTRA_PATH" --es kind SQUARE --ei index 1 || fail "f: ART_PICK did not finish"
        send ART_DUMP art_dump --es name "$NAME"
        if [ "$(py "print([g for g in j['games'] if not g['hidden'] and g['sourceId']=='home'][0]['art']['square'])")" = "$SQ_BEFORE" ]; then
            send ART_PICK art_pick --es game "$EXTRA_PATH" --es kind SQUARE --ei index 2 || fail "f: ART_PICK did not finish"
            send ART_DUMP art_dump --es name "$NAME"
        fi
        SQ=$(py "print(($REFPATH)([g for g in j['games'] if not g['hidden'] and g['sourceId']=='home'][0]['art']['square']) or '')")
        SQ_SUM=$(sh_ "md5sum '$SQ' 2>/dev/null" | cut -d' ' -f1)
        note "picked square: $SQ ($SQ_SUM)"
        if [ -z "$SQ" ] || [ -z "$SQ_SUM" ]; then fail "f: the pick left no square file"; else
            send ART_FETCH art_fetch --es game "$EXTRA_PATH" --ez replace true || fail "f: ART_FETCH did not finish"
            note "fetch: $(printf '%s' "$RESULT" | tr -d '\n')"
            send ART_DUMP art_dump --es name "$NAME"
            SQ_AFTER=$(py "print(($REFPATH)([g for g in j['games'] if not g['hidden'] and g['sourceId']=='home'][0]['art']['square']) or '')")
            SUM_AFTER=$(sh_ "md5sum '$SQ_AFTER' 2>/dev/null" | cut -d' ' -f1)
            if [ "$SQ_AFTER" = "$SQ" ] && [ "$SUM_AFTER" = "$SQ_SUM" ]; then pass "f: the square ref and file are unchanged by Replace ($SUM_AFTER)"
            else fail "f: square ref $SQ -> $SQ_AFTER, md5 $SQ_SUM -> $SUM_AFTER"; fi
        fi
    fi
    sh_ "rm -f '$COPIED_ROM'"
    COPIED_ROM=""
    send ART_RESCAN art_rescan || fail "f: the closing ART_RESCAN did not finish"
    if has_file "$GB_DIR/$ROM_FILE"; then fail "f: the copied ROM is still there"; else note "copied ROM removed, library rescanned"; fi
fi

echo "== g: an offline extra"
echo "SKIP  g: needs the SD card unmounted, which adb cannot do without root (check by hand: eject the card, rescan, start a Fetch by console: its files stay in the mirror)"

echo
if [ -z "$(hero_in "$HHERO")" ]; then fail "end: the hero is not back in the home folder"; fi
if [ $FAILS -eq 0 ]; then echo "ALL CHECKS PASSED"; else echo "$FAILS CHECK(S) FAILED"; fi
exit $((FAILS > 0))

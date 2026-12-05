#!/usr/bin/env bash
# Device check of extra-folder art: the art of a game that lives in an extra folder and in the home goes to the home's
# console folder, picks/deletes/fetches on the extra copy reach the shared files, and nothing is written under .sources.
#
# Usage: extra-art-check.sh <adb serial> [home path] [extra ROM path]
#   home path:      the app's home folder (default /sdcard/NXReduxDev)
#   extra ROM path: a small Game Boy ROM in an extra folder (default /storage/3933-6330/Roms/Game Boy/Alleyway.gb)
# Needs the dev build (com.nxredux.mobile.dev) running in the menu, the extra folder added in Settings -> Library,
# SteamGridDB on (the square kind) and a connection. Run by hand; it changes only the home's Game Boy folder and its art.
set -u

SERIAL=${1:?usage: $0 <adb serial> [home path] [extra ROM path]}
HOME_DIR=${2:-/sdcard/NXReduxDev}
EXTRA_ROM=${3:-/storage/3933-6330/Roms/Game Boy/Alleyway.gb}
PKG=com.nxredux.mobile.dev
RECEIVER=$PKG/com.nxredux.mobile.test.NxTestReceiver
ACTION=com.nxredux.mobile.test
# The app reports refs by the real path (/storage/emulated/0/...), not the /sdcard link.
HOME_DIR=$(adb -s "$SERIAL" shell realpath "$HOME_DIR" | tr -d '\r')
GB_DIR="$HOME_DIR/Roms/Game Boy (GB)"
MEDIA="$GB_DIR/.media"
ROM_FILE=$(basename "$EXTRA_ROM")
NAME=${ROM_FILE%.*}
FAILS=0

adb_() { adb -s "$SERIAL" "$@"; }
sh_() { adb_ shell "$@" | tr -d '\r'; }

pass() { echo "PASS  $1"; }
fail() { echo "FAIL  $1"; FAILS=$((FAILS + 1)); }
note() { echo "      $*"; }

# send <ACTION> [am extras...]: clears the old result, broadcasts, waits for a state other than "running" (timeout in $WAIT).
WAIT=240
send() {
    local act=$1 name=$2; shift 2
    adb_ shell "run-as $PKG rm -f files/nxtest/$name.json" >/dev/null 2>&1
    # adb shell joins its arguments into one remote command line: quote each, as paths hold spaces.
    local q=() a
    for a in "$@"; do q+=("'$a'"); done   # the paths used here hold no single quote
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

# jq-free JSON reads: py '<expr on j>' with the JSON in $RESULT.
py() { printf '%s' "$RESULT" | python3 -c "import sys,json; j=json.load(sys.stdin); $1"; }

# dump: sets RESULT to the ART_DUMP of $NAME.
dump() { send ART_DUMP art_dump --es name "$NAME"; }

# The path part of a ref ("file:///x/y?v=1" -> "/x/y").
REFPATH='lambda r: None if r is None else r.replace("file://","",1).split("?")[0]'

# Both copies' art in one line each (for the evidence) and the consistency check.
show_games() { py "
for g in j.get('games',[]):
    print('      %s [%s%s]' % (g['gamePath'], g['sourceId'], ', hidden behind home' if g['hidden'] else ''))
    print('        ' + ' '.join('%s=%s' % (k, v) for k, v in g['art'].items() if v))
"; }

ls_media() { sh_ "ls -l '$MEDIA'/*/ 2>/dev/null | grep -i '$NAME'"; }

sources_files() { sh_ "find '$HOME_DIR/Roms/.sources' -path '*/.media/*' -type f 2>/dev/null | sort"; }

echo "extra-art-check on $SERIAL: home $HOME_DIR, extra ROM $EXTRA_ROM"
sh_ "[ -f '$EXTRA_ROM' ]" >/dev/null 2>&1 || { sh_ "ls -l '$EXTRA_ROM'" ; echo "FAIL  the extra ROM is not there"; exit 1; }
BEFORE_SOURCES=$(sources_files)
note ".sources files before: $(printf '%s' "$BEFORE_SOURCES" | grep -c .)"

# --- a: the home copy and the extra copy share the home console folder's art
echo "== a: copy to the home, rescan, dump"
sh_ "mkdir -p '$GB_DIR' && cp '$EXTRA_ROM' '$GB_DIR/$ROM_FILE'" || true
send ART_RESCAN art_rescan || fail "a: ART_RESCAN did not finish in ${WAIT}s"
note "rescan: $(printf '%s' "$RESULT" | tr -d '\n')"
dump || fail "a: ART_DUMP did not answer"
show_games
A=$(py "
rp = $REFPATH
games = j.get('games', [])
home = [g for g in games if g['sourceId'] == 'home' and not g['hidden']]
extra = [g for g in games if g['hidden'] or g['sourceId'] != 'home']
if not home or not extra: print('missing a copy: %d home, %d extra' % (len(home), len(extra))); sys.exit()
h, e = home[0]['art'], extra[0]['art']
if h != e: print('refs differ'); sys.exit()
refs = [v for v in h.values() if v]
if not refs: print('no art refs on either copy (fetch art for the game first)'); sys.exit()
bad = [v for v in refs if not rp(v).startswith('$MEDIA/')]
print('refs outside the home console folder: %s' % bad if bad else 'ok')
")
if [ "$A" = ok ]; then pass "a: both copies hold the same art refs, all in $MEDIA"; else fail "a: $A"; fi
ls_media

# --- b: pick on the extra copy
echo "== b: ART_PICK square on the extra copy"
EXTRA_PATH=$(py "
g = [g for g in j['games'] if g['hidden'] or g['sourceId'] != 'home']
print(g[0]['gamePath'] if g else '')")
SQ_BEFORE=$(py "print([g for g in j['games'] if not g['hidden'] and g['sourceId']=='home'][0]['art']['square'])")
if [ -z "$EXTRA_PATH" ]; then fail "b: no extra copy to pick on"; else
    # Picking the option already in use writes nothing: option 1, then option 2 when 1 left the square as it was.
    send ART_PICK art_pick --es game "$EXTRA_PATH" --es kind SQUARE --ei index 1 || fail "b: ART_PICK did not finish"
    dump >/dev/null
    if [ "$(py "print([g for g in j['games'] if not g['hidden'] and g['sourceId']=='home'][0]['art']['square'])")" = "$SQ_BEFORE" ]; then
        send ART_PICK art_pick --es game "$EXTRA_PATH" --es kind SQUARE --ei index 2 || fail "b: ART_PICK did not finish"
    fi
    note "pick: $(printf '%s' "$RESULT" | tr -d '\n')"
    dump
    show_games
    B=$(py "
rp = $REFPATH
games = j.get('games', [])
sq = [g['art']['square'] for g in games]
if len(sq) < 2: print('missing a copy'); sys.exit()
if sq[0] != sq[1]: print('square refs differ: %s' % sq); sys.exit()
if sq[0] is None: print('no square ref after the pick'); sys.exit()
if sq[0] == '$SQ_BEFORE': print('square ref unchanged'); sys.exit()
print(rp(sq[0]))
")
    case "$B" in
        "$MEDIA/square/"*) if [ "$(sh_ "[ -f '$B' ] && echo y")" = y ]; then pass "b: both copies' square changed and equal, file present: $B"; else fail "b: square file missing: $B"; fi ;;
        *) fail "b: $B" ;;
    esac
    sh_ "ls -l '$MEDIA/square/' | grep -i '$NAME'"
fi

# --- c: a missing hero (removed on disk, not a Change art Delete, which keeps fetches off it) is fetched back
echo "== c: hero file removed on disk, ART_FETCH on the extra copy"
if [ -z "$EXTRA_PATH" ]; then fail "c: no extra copy"; else
    sh_ "rm -f '$MEDIA/hero/$NAME'.*"
    send ART_RESCAN art_rescan || fail "c: ART_RESCAN did not finish"
    send ART_FETCH art_fetch --es game "$EXTRA_PATH" || fail "c: ART_FETCH did not finish"
    note "fetch: $(printf '%s' "$RESULT" | tr -d '\n')"
    dump || fail "c: ART_DUMP did not answer"
    show_games
    C=$(py "
rp = $REFPATH
hs = [g['art']['hero'] for g in j.get('games', [])]
if not all(hs): print('a copy shows no hero: %s' % hs); sys.exit()
if len(set(hs)) != 1: print('copies differ: %s' % hs); sys.exit()
print(rp(hs[0]))")
    case "$C" in
        "$MEDIA/hero/"*) if [ "$(sh_ "[ -f '$C' ] && echo y")" = y ]; then pass "c: hero fetched back into the home folder, both copies show it: $C"; else fail "c: hero file missing: $C"; fi ;;
        *) fail "c: $C" ;;
    esac
fi
echo "== d: no new files under Roms/.sources"
AFTER_SOURCES=$(sources_files)
NEW=$(comm -13 <(printf '%s\n' "$BEFORE_SOURCES") <(printf '%s\n' "$AFTER_SOURCES") | grep .)
if [ -z "$NEW" ]; then pass "d: no new .sources/*/.media files"; else fail "d: new files under .sources:"; printf '%s\n' "$NEW" | sed 's/^/      /'; fi

# --- e: cleanup
echo "== e: cleanup"
sh_ "rm -f '$GB_DIR/$ROM_FILE'"
send ART_RESCAN art_rescan || fail "e: the closing ART_RESCAN did not finish"
if [ "$(sh_ "[ -f '$GB_DIR/$ROM_FILE' ] && echo y")" = y ]; then fail "e: the copied ROM is still there"; else pass "e: copied ROM removed, library rescanned"; fi
note "the art fetched and picked above stays in $MEDIA (not removed)"

echo
if [ $FAILS -eq 0 ]; then echo "ALL CHECKS PASSED"; else echo "$FAILS CHECK(S) FAILED"; fi
exit $((FAILS > 0))

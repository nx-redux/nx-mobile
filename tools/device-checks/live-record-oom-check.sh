#!/usr/bin/env bash
# Issue #362 on an emulator shaped like the AYANEO Pocket Air Mini: a huge files/game-process/live crashed every start
# of v0.9.0 with an OutOfMemoryError; the fixed build starts and deletes it.
#
# Usage: live-record-oom-check.sh setup                 make and start the AVD (Apple Silicon: arm64 image, runs natively)
#        live-record-oom-check.sh check <apk> <package>  plant the file, start the app, say whether it crashed
#   v0.9.0:    check NXReduxMobile-v0.9.0.apk com.nxredux.mobile      (expect CRASH)
#   the fix:   ./gradlew -PskipCoreCheck :androidApp:assembleGithubPerf, then
#              check androidApp/build/outputs/apk/github/perf/*.apk com.nxredux.mobile.dev   (expect PASS)
#
# AVD: Android 11 (API 30, Google APIs, so adb root works), 2 GB RAM, 1280x960 landscape at 360 dpi (4.2"), and the
# device's heap: 256 MB growth limit (from the issue's trace: "growth limit 268435456"), 512 MB heap size.
# The first start must reach the menu (finish first setup by hand once if it asks). Needs ANDROID_HOME (Android Studio's SDK) with cmdline-tools on PATH.
set -eu

AVD=ayaneo_pocket_air_mini
# Every adb call goes to this emulator only: a phone attached beside it is never installed on or written to.
PORT=5570
export ANDROID_SERIAL=emulator-$PORT
IMAGE="system-images;android-30;google_apis;arm64-v8a"
BIG_MB=70   # the trace's failed allocation was 69 MB of chars, from a file of about 35 MB

case "${1:-}" in
setup)
    sdkmanager --install platform-tools emulator "platforms;android-30" "$IMAGE"
    echo no | avdmanager create avd -f -n "$AVD" -k "$IMAGE" -d pixel
    cfg="$HOME/.android/avd/$AVD.avd/config.ini"
    sed -E -i.bak '/^(hw\.ramSize|vm\.heapSize|hw\.lcd\.(width|height|density)|hw\.keyboard|skin\.)/d' "$cfg"
    printf '%s\n' hw.ramSize=2048 vm.heapSize=512 hw.lcd.width=1280 hw.lcd.height=960 hw.lcd.density=360 \
        hw.keyboard=yes skin.dynamic=no >> "$cfg"
    "$ANDROID_HOME/emulator/emulator" -avd "$AVD" -port "$PORT" -no-snapshot -no-boot-anim >/tmp/$AVD.log 2>&1 &
    adb wait-for-device
    until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 2; done
    adb root >/dev/null; adb wait-for-device
    # The AYANEO's Dalvik limits, applied to every app started from here on (restarts the framework).
    adb shell setprop dalvik.vm.heapgrowthlimit 256m
    adb shell setprop dalvik.vm.heapsize 512m
    adb shell stop; adb shell start
    until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 2; done
    sleep 10
    echo "ready: $(adb shell getprop ro.build.version.release | tr -d '\r'), heap $(adb shell getprop dalvik.vm.heapgrowthlimit | tr -d '\r'), $(adb shell wm size | tr -d '\r')"
    echo "note: setprop does not survive a reboot of the emulator; run setup again after one."
    ;;
check)
    APK=${2:?apk}; PKG=${3:?package}
    adb get-state >/dev/null 2>&1 || { echo "$ANDROID_SERIAL is not running: run setup first"; exit 2; }
    adb root >/dev/null; adb wait-for-device
    adb install -r "$APK" >/dev/null
    adb shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
    sleep 8   # first start: the files folder exists from here
    adb shell am force-stop "$PKG"
    DATA=/data/data/$PKG/files
    OWNER=$(adb shell stat -c %u:%g "$DATA" | tr -d '\r')
    adb shell "mkdir -p $DATA/game-process && yes xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx | head -c $((BIG_MB * 1024 * 1024)) > $DATA/game-process/live"
    adb shell "chown -R $OWNER $DATA/game-process && restorecon -R $DATA/game-process"
    echo "planted: $(adb shell ls -l $DATA/game-process/live | tr -d '\r')"
    adb logcat -b all -c
    adb shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
    sleep 15
    if adb logcat -d -b crash | grep -q "OutOfMemoryError"; then
        echo "CRASH  $PKG: OutOfMemoryError on start"; adb logcat -d -b crash | grep -m3 -A6 "FATAL EXCEPTION"
        exit 1
    fi
    if adb shell test -e "$DATA/game-process/live"; then echo "FAIL   $PKG: no crash, but the huge file is still there"; exit 1; fi
    echo "PASS   $PKG: started, the huge file is gone"
    ;;
*) sed -n 2,13p "$0"; exit 2 ;;
esac

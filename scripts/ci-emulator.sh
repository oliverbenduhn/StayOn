#!/usr/bin/env bash
# Provision an isolated Android device on the disposable GitHub runner.
set -euo pipefail
[[ ${GITHUB_ACTIONS:-} == true && $1 =~ ^[0-9]+$ && $2 =~ ^(quick|full)$ ]]
api=$1
image=default
if [[ $api == 33 ]]; then image=google_apis; fi
if (( api >= 37 )); then api+=.0; fi
package="system-images;android-$api;$image;x86_64"
sdkmanager --install emulator "$package"
# Keep the SDK tools and emulator on the same AVD directory on hosted runners.
export ANDROID_AVD_HOME="$HOME/.android/avd"
mkdir -p "$ANDROID_AVD_HOME"
avdmanager create avd --force --name stayon-ci --device pixel_6 --package "$package" <<<no
test -f "$ANDROID_AVD_HOME/stayon-ci.ini"
export ANDROID_SERIAL=emulator-5554
adb start-server
"$ANDROID_HOME/emulator/emulator" -avd stayon-ci -port 5554 -no-window -no-snapshot \
    -no-audio -no-boot-anim -gpu swiftshader_indirect -cores 2 -memory 2048 > build/emulator.log 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true; wait "$pid" || true' EXIT
for _ in {1..120}; do
    kill -0 "$pid" || { cat build/emulator.log; exit 1; }
    if [[ $(timeout 5 adb shell getprop sys.boot_completed 2>/dev/null) == 1 ]]; then
        [[ $(adb shell getprop ro.build.version.sdk) == "$1" ]]
        adb shell settings put secure immersive_mode_confirmations confirmed
        adb shell settings put secure show_ime_with_hard_keyboard 0
        adb shell wm dismiss-keyguard
        scripts/device-regression.sh "$ANDROID_SERIAL" "$2"
        exit 0
    fi
    sleep 2
done
echo 'Emulator boot timeout' >&2
exit 1

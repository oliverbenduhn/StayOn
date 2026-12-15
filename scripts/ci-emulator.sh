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
device=pixel_6
memory=2048
if [[ $1 == 37 ]]; then
    device=pixel_5
    memory=1536
fi
avdmanager create avd --force --name stayon-ci --device "$device" --package "$package" <<<no
test -f "$ANDROID_AVD_HOME/stayon-ci.ini"
if [[ $1 == 37 ]]; then
    # Match the Android 17 profile used for the local regression.
    config="$ANDROID_AVD_HOME/stayon-ci.avd/config.ini"
    sed -Ei '/^hw\.(lcd\.(height|width|density)|keyboard)[[:space:]]*=/d' "$config"
    cat >> "$config" <<'EOF'
hw.lcd.height=1600
hw.lcd.width=720
hw.lcd.density=320
hw.keyboard=yes
EOF
fi
export ANDROID_SERIAL=emulator-5554
adb start-server
"$ANDROID_HOME/emulator/emulator" -avd stayon-ci -port 5554 -no-window -no-snapshot \
    -no-audio -no-boot-anim -gpu swiftshader_indirect -cores 2 -memory "$memory" -no-metrics > build/emulator.log 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true; wait "$pid" || true' EXIT
services_ready() {
    local service
    for service in power alarm statusbar; do
        [[ $(timeout 5 adb shell service check "$service" 2>/dev/null) == "Service $service: found" ]] || return 1
    done
}

# boot_completed may precede a system-server restart on a cold emulator.
stable=0
for _ in {1..120}; do
    kill -0 "$pid" || { cat build/emulator.log; exit 1; }
    if [[ $(timeout 5 adb shell getprop sys.boot_completed 2>/dev/null) == 1 ]] && services_ready; then
        stable=$((stable + 1))
    else
        stable=0
    fi
    if (( stable >= 3 )); then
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

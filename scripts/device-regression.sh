#!/usr/bin/env bash
# Resets the debug app's data and Quick Settings tile on a disposable emulator.
set -euo pipefail

if [[ ! ${1:-} =~ ^emulator-[0-9]+$ || ! ${2:-} =~ ^(quick|full)$ ]]; then
    echo "Usage: $0 emulator-PORT quick|full (dedicated emulator only)" >&2
    exit 2
fi
export ANDROID_SERIAL=$1
app=de.obxy.stayon
tile=$app/.StayOnTileService
apk=app/build/outputs/apk/debug/app-debug.apk
shell() { timeout 240 adb shell "$@"; }
[[ $(shell getprop ro.kernel.qemu) == 1 ]]
api=$(shell getprop ro.build.version.sdk)
echo "API $api · $(shell getprop ro.product.model) · $2"
sha256sum "$apk"
adb install -r "$apk"
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

reset_app() {
    shell cmd statusbar collapse
    shell cmd statusbar remove-tile "$tile"
    shell pm clear "$app" | grep -Fx Success
    shell input keyevent WAKEUP
    shell wm dismiss-keyguard
}

instrument() {
    echo "RUN $1"
    result=$(shell am instrument -w --no-window-animation -e class "$app.$1" \
        "$app.test/androidx.test.runner.AndroidJUnitRunner")
    echo "$result"
    grep -Eq '^OK \([1-9][0-9]* tests?\)' <<<"$result"
    echo "PASS $1"
}

session() {
    local power alarms held scheduled
    for attempt in {1..20}; do
        power=$(shell dumpsys power)
        alarms=$(shell dumpsys alarm)
        # Match current entries only. Histories also retain released locks and cancelled alarms.
        grep -q 'Wake Locks: size=' <<<"$power" || return 1
        grep -q 'Alarm{' <<<"$alarms" || return 1
        held=no
        scheduled=no
        grep -Eq "SCREEN_[A-Z_]+[[:space:]]+'StayOn:Display'" <<<"$power" && held=yes
        grep -Eq 'Alarm\{[^}]* de\.obxy\.stayon\}' <<<"$alarms" && scheduled=yes
        if [[ $held == "$1" && $scheduled == "$1" ]]; then
            if [[ $1 == yes ]] && ! grep -Eq "SCREEN_BRIGHT_WAKE_LOCK[[:space:]]+'StayOn:Display'" <<<"$power"; then
                echo "FAIL StayOn did not hold a bright screen WakeLock" >&2
                return 1
            fi
            echo "PASS WakeLock and alarm present=$1"
            return
        fi
        sleep 0.4
    done
    echo "FAIL expected $1, WakeLock=$held, alarm=$scheduled" >&2
    return 1
}
wait_for_tile() {
    local tiles attempt
    for attempt in {1..30}; do
        tiles=$(shell settings get secure sysui_qs_tiles)
        if [[ ,$tiles, == *",custom($tile),"* ]]; then return; fi
        sleep 0.5
    done
    echo "Quick Settings did not register $tile" >&2
    return 1
}

tile_bound() {
    # A different service may already have a binding in the same dump.
    shell dumpsys activity services "$tile" | awk -v tile="$tile" '
        $1 == "*" && $2 ~ /^ServiceRecord[{]/ { target = ($4 == tile || $4 == tile "}") }
        target && /received=true hasBound=true/ { bound = 1 }
        END { exit !bound }
    '
}

click_tile() {
    local attempt
    # Opening the shade can race the transition to Home, and a newly added tile
    # has a transient binding before System UI starts listening. Never repeat a tap.
    for attempt in {1..30}; do
        if (( attempt % 6 == 1 )); then shell cmd statusbar expand-settings; fi
        if tile_bound; then
            sleep 0.5
            if tile_bound; then
                shell cmd statusbar click-tile "$tile"
                return
            fi
        fi
        sleep 0.5
    done
    echo "Quick Settings did not bind $tile" >&2
    return 1
}

reset_app
# Leaves a 30-minute limit selected, so the active session must have an expiry alarm.
instrument StayOnVisualAuditTest#durationRowsHaveUsableTouchTargetsAndSelectionStaysInPlace
echo "RUN tile start and cleanup on API $api"
shell input keyevent HOME
shell cmd statusbar add-tile "$tile"
trap 'shell cmd statusbar collapse; shell cmd statusbar remove-tile "$tile"; shell am force-stop "$app"' EXIT
wait_for_tile
session no
click_tile
session yes
click_tile
session no
echo "PASS tile start and cleanup on API $api"

if [[ $2 == full && $api == 33 ]]; then
    reset_app
    shell pm clear-permission-flags "$app" android.permission.POST_NOTIFICATIONS user-set user-fixed
    instrument StayOnJourneyTest#addTileAndUseSessionWithDeniedAndGrantedNotifications
    reset_app
    instrument StayOnJourneyTest#powerButtonTurnsOffDisplayAndHonorsBothScreenOffModes
    reset_app
    instrument StayOnJourneyTest#maximumDurationAndSwitchesPersistAfterClosingSettings
    reset_app
    instrument StayOnVisualAuditTest#activeSessionKeepsDifferentAppAwakeAcrossSystemTimeout
fi

#!/usr/bin/env bash
set -euo pipefail

apk=${1:?Usage: check-apk.sh <signed.apk>}
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
if [[ -z "$sdk" ]]; then
    echo "Set ANDROID_HOME to the Android SDK." >&2
    exit 1
fi

build_tools="$sdk/build-tools/36.0.0"
if [[ ! -f "$apk" ]]; then
    echo "APK not found: $apk" >&2
    exit 1
fi

"$build_tools/apksigner" verify "$apk"
metadata=$("$build_tools/aapt2" dump badging "$apk")
if ! grep -Fxq "minSdkVersion:'33'" <<< "$metadata"; then
    echo "The APK must support Android 13 (API 33)." >&2
    exit 1
fi
if grep -Fq "name='android.permission.INTERNET'" <<< "$metadata"; then
    echo "StayOn must work without Internet permission." >&2
    exit 1
fi

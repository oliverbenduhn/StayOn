#!/usr/bin/env bash
# Add drafts to a disposable debug build, never to the normal app.
set -euo pipefail
cd "$(dirname "$0")/.."
scripts/check-translations.py
preview=$(mktemp -d)
trap 'rm -rf "$preview"' EXIT
mkdir -p "$preview/app/src/debug/res"
cp -R gradle gradlew settings.gradle.kts "$preview/"
cp app/build.gradle.kts "$preview/app/"
cp -R app/src/main app/src/test "$preview/app/src/"
cp -R translations/values-* "$preview/app/src/debug/res/"
cp scripts/preview/DraftLanguageTest.kt "$preview/app/src/test/java/de/obxy/stayon/"
(
    cd "$preview"
    ./gradlew :app:testDebugUnitTest --tests '*DraftLanguageTest'
)
mkdir -p app/build/reports/translations
cp "$preview"/app/build/reports/translations/*.png app/build/reports/translations/

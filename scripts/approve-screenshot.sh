#!/usr/bin/env bash
# The reviewer supplies the digest of the image they inspected.
set -euo pipefail
if [[ -n ${CI:-} || ! ${1:-} =~ ^[a-z]+$ || ! ${2:-} =~ ^[a-f0-9]{64}$ || -z ${3:-} ]]; then
    echo "Local use only: $0 NAME REVIEWED_SHA256 'reason for approval'" >&2
    exit 2
fi
candidate=app/build/reports/screenshots/$1-after.png
destination=app/src/test/screenshots/$1
echo "$2  $candidate" | sha256sum --check
cp "$candidate" "$destination.png"
printf '%s %s\n' "$2" "$3" > "$destination.review"

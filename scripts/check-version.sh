#!/usr/bin/env bash
# Checks that Android and iOS have the same version, and that a release tag names it.
set -euo pipefail

readonly ANDROID=androidApp/build.gradle.kts
readonly IOS=iosApp/Configuration/Config.xcconfig

android_name=$(sed -nE 's/^ *versionName = "(.*)"$/\1/p' "$ANDROID")
android_code=$(sed -nE 's/^ *versionCode = ([0-9]+)$/\1/p' "$ANDROID")
ios_name=$(sed -nE 's/^MARKETING_VERSION=(.*)$/\1/p' "$IOS")
ios_code=$(sed -nE 's/^CURRENT_PROJECT_VERSION=(.*)$/\1/p' "$IOS")

if [[ -z "$android_name" || -z "$android_code" ]]; then
    echo "Could not read the version from $ANDROID" >&2
    exit 1
fi
if [[ "$android_name ($android_code)" != "$ios_name ($ios_code)" ]]; then
    echo "Android is $android_name ($android_code), but iOS is $ios_name ($ios_code)" >&2
    exit 1
fi
if [[ "${GITHUB_REF_TYPE:-}" == tag && "${GITHUB_REF_NAME:-}" != "v$android_name" ]]; then
    echo "The tag is $GITHUB_REF_NAME, but the app is $android_name" >&2
    exit 1
fi
echo "Version $android_name ($android_code) everywhere."

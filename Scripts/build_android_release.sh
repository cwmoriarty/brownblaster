#!/usr/bin/env bash
# Runs Android unit tests, builds R8-minified signed Google Play AAB and APK,
# and verifies the release signatures.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
ANDROID_DIR="${REPO_ROOT}/android"

if [[ -z "${JAVA_HOME:-}" && -d "/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home" ]]; then
  export JAVA_HOME="/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home"
  export PATH="${JAVA_HOME}/bin:${PATH}"
fi
export ANDROID_HOME="${ANDROID_HOME:-${HOME}/Library/Android/sdk}"

cd "${ANDROID_DIR}"
./gradlew testDebugUnitTest lintVitalRelease bundleRelease assembleRelease --no-daemon

AAB="${ANDROID_DIR}/app/build/outputs/bundle/release/app-release.aab"
APK="${ANDROID_DIR}/app/build/outputs/apk/release/app-release.apk"

jarsigner -verify "${AAB}" | grep -q "jar verified."
echo "✓ AAB signature verified (upload keystore)"

APKSIGNER="$(ls -d "${ANDROID_HOME}/build-tools"/*/apksigner 2>/dev/null | sort -V | tail -n 1 || true)"
if [[ -n "${APKSIGNER}" && -f "${APK}" ]]; then
  "${APKSIGNER}" verify --print-certs "${APK}"
fi

ls -lh "${AAB}" "${APK}"
echo "✓ Google Play AAB ready: ${AAB}"
echo "✓ Signed APK ready:      ${APK}"

#!/usr/bin/env bash
# Archive BrownBlaster for iOS with automatic cloud signing and upload to TestFlight.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

APPLE_KEYS_DIR="${APPLE_KEYS_DIR:-$HOME/Documents/dev/AppleKeys}"
if [[ -f "${APPLE_KEYS_DIR}/apple-signing.env" ]]; then
  # shellcheck source=/dev/null
  source "${APPLE_KEYS_DIR}/apple-signing.env"
fi

ARCHIVE_PATH="$ROOT/build/BrownBlaster.xcarchive"
EXPORT_PATH="$ROOT/dist/testflight"
rm -rf "$ARCHIVE_PATH" "$EXPORT_PATH"
mkdir -p "$ROOT/build" "$EXPORT_PATH"

AUTH_ARGS=()
if [[ -n "${APP_STORE_CONNECT_KEY_PATH:-}" && -f "${APP_STORE_CONNECT_KEY_PATH:-}" && -n "${APP_STORE_CONNECT_KEY_ID:-}" && -n "${APP_STORE_CONNECT_ISSUER_ID:-}" ]]; then
  AUTH_ARGS=(
    -authenticationKeyPath "$APP_STORE_CONNECT_KEY_PATH"
    -authenticationKeyID "$APP_STORE_CONNECT_KEY_ID"
    -authenticationKeyIssuerID "$APP_STORE_CONNECT_ISSUER_ID"
  )
fi

xcodebuild archive \
  -project "$ROOT/BrownBlaster.xcodeproj" \
  -scheme "BrownBlaster" \
  -configuration Release \
  -destination "generic/platform=iOS" \
  -archivePath "$ARCHIVE_PATH" \
  -allowProvisioningUpdates \
  "${AUTH_ARGS[@]}"

xcodebuild -exportArchive \
  -archivePath "$ARCHIVE_PATH" \
  -exportOptionsPlist "$ROOT/Config/ExportOptions.plist" \
  -exportPath "$EXPORT_PATH" \
  -allowProvisioningUpdates \
  "${AUTH_ARGS[@]}"

echo "Uploaded BrownBlaster to TestFlight."

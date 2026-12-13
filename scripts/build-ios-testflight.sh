#!/usr/bin/env bash
set -euo pipefail

# Run on macOS with Xcode 16+ installed to produce HomeHub.ipa ready for TestFlight upload.
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
FRONTEND_DIR="$(cd "${SCRIPT_DIR}/../frontend" && pwd)"
ARCHIVE_PATH="${FRONTEND_DIR}/ios/build/HomeHub.xcarchive"
EXPORT_DIR="${FRONTEND_DIR}/ios/build/ipa"

if [[ "$(uname -s)" != "Darwin" ]]; then
  echo "Error: Building an iOS IPA requires macOS with Xcode installed."
  exit 1
fi

cd "${FRONTEND_DIR}"
npm ci
npm run build:web
npx cap sync ios

xcodebuild -project ios/App/App.xcodeproj \
  -scheme App \
  -configuration Release \
  -destination "generic/platform=iOS" \
  -archivePath "${ARCHIVE_PATH}" \
  -allowProvisioningUpdates \
  clean archive

xcodebuild -exportArchive \
  -archivePath "${ARCHIVE_PATH}" \
  -exportOptionsPlist ios/ExportOptions-TestFlight.plist \
  -exportPath "${EXPORT_DIR}" \
  -allowProvisioningUpdates

echo "IPA exported successfully to ${EXPORT_DIR}"

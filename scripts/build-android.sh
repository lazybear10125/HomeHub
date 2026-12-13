#!/usr/bin/env bash
set -euo pipefail

# Build HomeHub Android APK (debug or release) and AAB (release) on Arch Linux / Linux
# Usage:
#   ./scripts/build-android.sh debug
#   ./scripts/build-android.sh release

MODE="${1:-debug}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
FRONTEND_DIR="$(cd "${SCRIPT_DIR}/../frontend" && pwd)"
ANDROID_DIR="${FRONTEND_DIR}/android"

if [[ -z "${JAVA_HOME:-}" && -d "${HOME}/.local/share/jvm/default" ]]; then
  export JAVA_HOME="${HOME}/.local/share/jvm/default"
fi
if [[ -z "${ANDROID_HOME:-}" && -d "${HOME}/Android/Sdk" ]]; then
  export ANDROID_HOME="${HOME}/Android/Sdk"
fi
export ANDROID_SDK_ROOT="${ANDROID_HOME:-}"
export PATH="${JAVA_HOME:-/usr/lib/jvm/default}/bin:${ANDROID_HOME:-}/cmdline-tools/latest/bin:${ANDROID_HOME:-}/platform-tools:${PATH}"

if [[ -n "${ANDROID_HOME:-}" && ! -f "${ANDROID_DIR}/local.properties" ]]; then
  echo "sdk.dir=${ANDROID_HOME}" > "${ANDROID_DIR}/local.properties"
fi

cd "${FRONTEND_DIR}"
npm run android:sync

cd "${ANDROID_DIR}"
if [[ "${MODE}" == "release" ]]; then
  ./gradlew assembleRelease bundleRelease --no-daemon
  echo "Release APK & AAB generated under ${ANDROID_DIR}/app/build/outputs/"
else
  ./gradlew assembleDebug --no-daemon
  echo "Debug APK generated at ${ANDROID_DIR}/app/build/outputs/apk/debug/app-debug.apk"
fi

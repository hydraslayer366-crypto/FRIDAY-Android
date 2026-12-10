#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
cd "$(dirname "$0")"

echo "FRIDAY Android build"
echo "This script expects an Android SDK already installed and configured."
if ! command -v java >/dev/null 2>&1; then
  echo "Install Java first: pkg install openjdk-17"
  exit 1
fi
if ! command -v gradle >/dev/null 2>&1; then
  echo "Install Gradle first: pkg install gradle"
  exit 1
fi
if [ -z "${ANDROID_HOME:-}" ] && [ -z "${ANDROID_SDK_ROOT:-}" ]; then
  echo "Set ANDROID_HOME or ANDROID_SDK_ROOT to your Android SDK directory."
  echo "Example: export ANDROID_HOME=\$HOME/android-sdk"
  exit 1
fi
gradle --no-daemon --stacktrace assembleDebug
APK="app/build/outputs/apk/debug/app-debug.apk"
if [ -f "$APK" ]; then
  cp "$APK" "$PWD/FRIDAY-debug.apk"
  echo "Build complete: $PWD/FRIDAY-debug.apk"
else
  echo "Gradle finished but APK was not found."
  exit 1
fi

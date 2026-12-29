#!/usr/bin/env bash
set -eu
[[ ${ANDROID_SERIAL:-} == emulator-* ]] || { echo "Set ANDROID_SERIAL to a disposable emulator"; exit 1; }
./gradlew assembleScreenshot
adb install -r app/build/outputs/apk/screenshot/app-screenshot.apk
mkdir -p docs/screenshots
for theme in OLED Light; do
  for page in Welcome Home Apps Challenge Sessions Insights Achievements Settings Protection Schedule Review Health Appearance Privacy Personal; do
    adb shell am start -W -S -n dev.friction.gallery/dev.friction.MainActivity --es page "$page" --es theme "$theme" >/dev/null
    sleep 1.6
    adb exec-out screencap -p > "docs/screenshots/$page-$theme.png"
    echo "$page $theme"
  done
done

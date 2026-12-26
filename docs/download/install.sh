#!/usr/bin/env bash
# Installs Sleepytime on a Google TV device and gives it the access it needs.
# Usage: install.sh 192.168.1.50:40271 [path/to/app.apk]
set -euo pipefail

device=${1:?Usage: install.sh <ip:port> [apk]}
apk=${2:-sleepytime.apk}
package=dev.seedoubleyou.sleepytime
service=$package/$package.SleepService
listener=$package/$package.MediaAccessService

adb connect "$device"
adb -s "$device" install -r "$apk"

# Android 13 and newer block these two kinds of access for apps from outside the Play Store. Older ones don't know it.
adb -s "$device" shell appops set "$package" ACCESS_RESTRICTED_SETTINGS allow >/dev/null 2>&1 || true

# Keep the accessibility services that are already on.
current=$(adb -s "$device" shell settings get secure enabled_accessibility_services | tr -d '\r')
others=$(tr ':' '\n' <<<"$current" | grep -vxF -e null -e "$service" -e '' | paste -sd: - || true)
adb -s "$device" shell settings put secure enabled_accessibility_services "${others:+$others:}$service"
adb -s "$device" shell settings put secure accessibility_enabled 1
adb -s "$device" shell cmd notification allow_listener "$listener"

echo "Done. Press the Netflix button to open the sleep timer. Open Sleepytime on the TV to choose another button."

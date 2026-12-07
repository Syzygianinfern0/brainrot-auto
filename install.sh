#!/bin/bash
# Install on the USB-connected phone and grant everything over adb (no taps needed).
set -euo pipefail
cd "$(dirname "$0")"
PKG=dev.sharan.brainrot
adb install -r build/brainrot.apk
adb shell cmd notification allow_dnd $PKG                 # Do Not Disturb / Modes access
adb shell appops set $PKG GET_USAGE_STATS allow           # see whether Maps was used
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
adb shell dumpsys deviceidle whitelist +$PKG              # no battery optimization (timer must fire)
adb shell am start -n $PKG/.MainActivity
echo "installed; watcher running"

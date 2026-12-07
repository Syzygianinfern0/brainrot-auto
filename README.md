# Brain Rot Auto (Pixel)

Phone counterpart to Offhours. When the screen has been off for 5 minutes and Google Maps
was not used in the 15 minutes before the screen went off, it switches on the mode
"Brain Rot (auto)" (grayscale + dim wallpaper, nothing silenced: a copy of the manual
"Brain Rot" mode). It never turns the mode off; you do that from Quick Settings.

Android only lets an app switch on modes it created itself, so this mode is the app's own;
it shows in Settings > Modes and can be edited there.

## Build & install (phone on USB, USB debugging on)

    ./build.sh     # javac + d8 + aapt2, no Gradle (JDK: brew openjdk@21, SDK in ~/Library/Android/sdk)
    ./install.sh   # installs and grants DND access, usage access, battery exemption over adb

Logs: `adb logcat -s BrainRot`, or open the app. Tunables at the top of `Core.java`.
Uninstall: `adb uninstall dev.sharan.brainrot` (removes its mode too).

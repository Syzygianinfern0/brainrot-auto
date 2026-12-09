# Brain Rot Auto in detail

## What counts as asleep

The phone is asleep when the screen is off, showing the always-on display, or running the charging screen saver. Waking it resets the timer.

## When it stays in color

Each time the timer runs out, the app checks whether you had one of the chosen apps on screen in the window before the phone slept. Only time with the app on screen counts. Google Maps and Transit are the defaults. Any installed app can be added from the searchable list behind *Edit apps*.

## Settings

| Setting | Choices | Default |
|---|---|---|
| Minutes asleep before it turns gray | 1, 2, 5, 10, 15, 30 | 5 |
| How recently an app must have been used to count | 5, 10, 15, 30, 60 min | 15 |
| Apps that keep it in color | any installed app | Google Maps, Transit |

*Automatic* pauses the whole thing without uninstalling. *Turn gray now* switches the mode on by hand.

## The mode

On first run the app creates a mode called Brain Rot (auto) in Settings → Modes, set to silence nothing, turn on grayscale and dim the wallpaper. You can change what it does there. The app only ever turns the mode on. You turn it off from Quick Settings or with *Turn color back on* in the app.

## Permissions

| Permission | Why |
|---|---|
| Modes access | to switch its mode on |
| Usage access | to see which apps were on screen before the phone slept |
| Unrestricted battery | so the timer fires on time |
| Notifications (optional) | a quiet "watching" notification for the background service |

*Recent activity* at the bottom of the app lists each time it turned gray or stayed in color, and why. The history stays on the phone.

## Building from source

The build uses the Android command-line tools directly (javac, d8, aapt2, zipalign, apksigner), with no Gradle. You need JDK 21 (`brew install openjdk@21`) and the Android SDK in `~/Library/Android/sdk` with build-tools 37.0.0 and platform `android-37.0`. Adjust the paths at the top of `build.sh` if yours differ.

```bash
./build.sh     # writes build/brainrot.apk
./install.sh   # phone on USB with USB debugging on: installs and grants every permission over adb
```

`build.sh` signs with `debug.keystore` and creates one if it's missing. Android only installs an update over an existing copy if both are signed with the same key, so keep that file. It's in `.gitignore`.

Timings and defaults are at the top of `src/dev/sharan/brainrot/Core.java`. Logs: `adb logcat -s BrainRot`. The icon source is `design/icon.svg`.

## Uninstalling

Uninstall it like any other app, or run `adb uninstall dev.sharan.brainrot`. Its mode is removed with it.

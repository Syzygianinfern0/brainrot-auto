# Brain Rot Auto

<img src="design/icon.png" width="96" align="right">

An Android app (Android 15+) that turns your screen gray after your phone has been asleep
for 5 minutes, unless you used Google Maps or Transit in the 15 minutes before it slept. It is the
phone counterpart to Offhours.

All of that is adjustable in the app: the minutes asleep (1–30), the apps that keep it off
(any installed apps, picked from a searchable list), and how recently they count (5–60 min).
The **Automatic** switch pauses it without uninstalling.

It creates its own mode, **Brain Rot (auto)**, in Settings → Modes: nothing silenced,
grayscale on, wallpaper dimmed. You can change what the mode does there. The app never turns
the mode off; you do that from Quick Settings or the app.

"Asleep" means screen off, always-on display, or the charging screen saver. Waking the phone
resets the 5-minute timer.

<img src="design/screenshot-setup.png" width="300">

## Install on someone else's phone

1. Download `brainrot-auto-<version>.apk` from the Releases page and open it. Allow installing
   from that app (Chrome or Files) and tap through Play Protect's "unknown app" warning.
2. Open **Brain Rot Auto** and tap **Allow** on each setup step: Modes access, Usage access,
   Unrestricted battery, Notifications (optional).
3. If a switch is greyed out ("restricted setting"): App info → ⋮ → **Allow restricted
   settings**, then try again. The app has a button for App info.

## Build & install from this Mac (phone on USB, USB debugging on)

    ./build.sh     # javac + d8 + aapt2, no Gradle (JDK: brew openjdk@21, SDK in ~/Library/Android/sdk)
    ./install.sh   # installs and grants every permission over adb, no taps needed

Updates must be signed with the same key (`debug.keystore`, kept out of git) to install over
an existing copy. Logs: `adb logcat -s BrainRot`. Timings are at the top of `Core.java`.
Uninstall: `adb uninstall dev.sharan.brainrot` (removes its mode too). The icon source is
`design/icon.svg`.

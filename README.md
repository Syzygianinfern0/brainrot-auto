# Brain Rot Auto

<img src="design/icon.png" width="96" align="right" alt="">

Brain Rot Auto is an Android app that turns your phone's screen gray after the phone has been asleep for 5 minutes. A gray screen makes scrolling a lot less fun, so picking the phone up "just to check something" stays short. If you were using Google Maps or Transit right before the phone slept, it leaves the color on, because you probably still need it.

It's the phone counterpart to [Offhours](https://github.com/Syzygianinfern0/offhours), which does something similar for a Mac.

<img src="docs/images/main.png" width="360" alt="The app: status card with the Automatic switch, and the four steps that decide when the screen turns gray">

You can change all of it in the app: how long the phone sleeps first (1 to 30 minutes), which apps keep the color on, and how recently you must have used them (5 to 60 minutes). The *Automatic* switch pauses it without uninstalling.

The grayscale comes from a mode the app creates in Settings → Modes, called Brain Rot (auto). It silences nothing, turns on grayscale and dims the wallpaper, and you can change that there. The app only turns the mode on. You turn it off from Quick Settings or from the app.

It needs Android 15 or later. More detail on settings, permissions and building it yourself is in [docs/details.md](docs/details.md).

## Install

1. Download `brainrot-auto-<version>.apk` from the [latest release](https://github.com/Syzygianinfern0/brainrot-mode/releases/latest) and open it on the phone. Let Chrome or Files install unknown apps when asked, and tap through Play Protect's warning about an unknown app.
2. Open Brain Rot Auto and tap *Allow* on each setup step: Modes access, Usage access, Unrestricted battery, and Notifications (optional).
3. If a switch is grayed out with "restricted setting", go to App info → ⋮ → *Allow restricted settings* and try again. The app has a button that opens App info.

## Build it yourself

With JDK 21, the Android SDK, and a phone connected over USB with USB debugging on:

```bash
./build.sh     # javac + d8 + aapt2, no Gradle
./install.sh   # installs and grants every permission over adb, no taps needed
```

See [docs/details.md](docs/details.md#building-from-source) for the exact SDK versions and signing.

## License

MIT, see [LICENSE](LICENSE).

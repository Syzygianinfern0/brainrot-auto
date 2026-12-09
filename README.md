<p align="center"><img src="design/icon.png" alt="Brain Rot Auto icon" width="128"></p>

<h1 align="center">Brain Rot Auto</h1>

<p align="center">An Android app that turns your phone gray once it's been asleep for a while, so picking it up again is a lot less tempting.</p>

---

You pick up the phone to check one thing, and twenty minutes of scrolling later you're still on it. A gray screen makes that a lot less fun. Brain Rot Auto turns the screen **gray after the phone has been asleep for 5 minutes**, so the next time you pick it up, the feeds look dull. If you were just using Google Maps or Transit, it leaves the color on, since you probably still need it.

Gray really does help. In a [study of 161 college students](https://doi.org/10.1080/03623319.2020.1737461) (Holte & Ferraro, 2020), switching phones to grayscale cut screen time by about 38 minutes a day, mostly from social media and browsing. A [later study](https://doi.org/10.1177/20501579231212062) (Dekker & Baumgartner, 2024) found 20 fewer minutes a day, and people felt more in control of their phone use and less stressed.

## What you get

<p align="center"><img src="docs/images/main.png" alt="The app: status card with the Automatic switch, and the four steps that decide when the screen turns gray" width="320"></p>
<p align="center"><sub>The app takes its colors from your wallpaper, using Android's dynamic color (Material You), so it will look different on your phone.</sub></p>

- It works on its own once set up. Put the phone down, and 5 minutes later it's gray.
- You pick how long it waits (1 to 30 minutes), which apps keep the color on, and how recently you must have used them.
- The gray comes from a mode called *Brain Rot (auto)* in Settings → Modes, so you can turn it off from Quick Settings in one tap, or change what the mode does.
- The *Automatic* switch pauses it without uninstalling.
- It barely touches the battery. Over 9 hours unplugged on a Pixel, it used about 0.05 mAh (well under 0.01%) and woke the phone briefly about once every 25 minutes.

Want the same thing on your Mac? [Offhours](https://github.com/Syzygianinfern0/offhours) asks what you opened the laptop for after work, and holds you to it.

## Quick start

You'll need an Android phone on Android 15 or later.

1. Download `brainrot-auto-<version>.apk` from the [latest release](https://github.com/Syzygianinfern0/brainrot-auto/releases/latest) and open it on the phone. Let Chrome or Files install it, and tap through Play Protect's warning about an unknown app.
2. Open Brain Rot Auto and tap *Allow* on each setup step: Modes access, Usage access, Unrestricted battery, and Notifications (optional).
3. If a switch is grayed out with "restricted setting", open App info (the app has a button for it), tap ⋮ → *Allow restricted settings*, and try again.

That's it. Lock the phone and wait 5 minutes to see it work.

## Learn more

- [How it works](docs/details.md): what counts as asleep, how the app check works, every setting, and why it needs each permission
- [Building it yourself](docs/details.md#building-from-source): no Gradle, one script to build and one to install over USB

## License

MIT, see [LICENSE](LICENSE).

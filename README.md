<p align="center">
  <img src="docs/logo.svg" width="96" alt="">
</p>

<h1 align="center">Sleepytime</h1>

<p align="center">
  A sleep timer for Google TV, on the remote button you never use.<br>
  <a href="https://seedoubleyou.dev/sleepytime/">Project page</a> ·
  <a href="docs/download">Download</a>
</p>

![The sleep timer panel over a video, with the options When this ends, 15, 30 and 60 minutes, and Custom time](docs/images/screen.png)

Press the Netflix button, or any other button you choose, while you're watching. A panel slides in from the right:

- **When this ends** turns the TV off at the end of the current video or movie.
- **15, 30 or 60 minutes** is a list you can change in the app.
- **Custom time** is set with the arrows on the remote.
- **Cancel timer** appears while a timer is running.

The Chromecast goes to sleep as if you pressed the power button, and the TV turns off with it over HDMI-CEC. A small
notice counts down the last ten seconds, and any button cancels it.

## Install

Sleepytime isn't in the Play Store, so you install it from a computer on the same network as the TV.

1. **Turn on Wireless debugging on the TV.** Go to Settings > System > About and press OK on the build number seven
   times. Then turn on Wireless debugging in Settings > System > Developer options.

2. **Install Google's platform tools on your computer.**

   | System | Command |
   | --- | --- |
   | Windows | `winget install Google.PlatformTools`, then open a new terminal |
   | macOS | `brew install --cask android-platform-tools` |
   | Debian, Ubuntu | `sudo apt install adb` |

3. **Download** `sleepytime.apk` and `install.ps1` (Windows) or `install.sh` (macOS, Linux) from the
   [`docs/download`](docs/download). Put them in one folder and open a terminal there.

4. **Pair your computer with the TV.** Under Wireless debugging, choose "Pair device with pairing code" and leave that
   screen open. Use the address and port it shows, then type the code:

   ```
   adb pair 192.168.1.50:37123
   ```

5. **Install the app.** Go back one step on the TV. The Wireless debugging screen shows a different port, which is the
   one you need now.

   ```
   powershell -ExecutionPolicy Bypass -File install.ps1 -Device 192.168.1.50:40271
   ```

   ```
   bash install.sh 192.168.1.50:40271
   ```

6. **Press the Netflix button.** You can turn Wireless debugging off again.

To update, run step 5 with the new files. Your settings stay as they are.

## Choose your button

Open Sleepytime on the TV, select "Button that opens the sleep timer", and press the button you want to use. Its old job
is then switched off. The arrows, OK, Back, Home, power and volume can't be chosen.

You can change the list of times in the same place.

## If something doesn't work

- **The TV stays on:** turn on HDMI-CEC on both the Chromecast and the TV. TV makers call it Anynet+, Bravia Sync,
  Simplink and so on.
- **The button still opens its own app:** check that "Remote button and sleep" is on in the app. Another app that remaps buttons may
  also be taking it. You can choose a different button in the app.
- **Pairing hangs:** close the code screen on the TV, open it again and use the new code and port.

Sleepytime is made for and used on the Chromecast with Google TV, running Android 14. Other Google TV and Android TV
devices with Android 9 or newer haven't been tried.

## The access it needs

- **Accessibility service**: receives the remote's buttons, draws the panel and puts the device to sleep. It can't read
  the screen.
- **Notification access**: Android only shares what is playing with apps that have this. Notifications are not read.

The app has no internet permission. The install script turns both kinds of access on.

## How "When this ends" works

It follows the media session of the app that is playing. If the app shares the length of the video, the device sleeps
at the last second. Some apps share only the position, and Netflix is reported to be one of them. There the end is
inferred from playback that stops, starts over, or stays paused for a minute without a button being pressed. If you pick
something else yourself, the timer follows that instead. The rules are in
[`ContentEndDetector.kt`](app/src/main/java/dev/seedoubleyou/sleepytime/ContentEndDetector.kt).

## Build it yourself

You need JDK 17 or newer and the Android SDK.

```
./gradlew assembleDebug testDebugUnitTest
docs/download/install.sh 192.168.1.50:40271 app/build/outputs/apk/debug/app-debug.apk
```

The tests also save pictures of the panel in `app/build/screenshots`. The project page is plain HTML in `docs`, and
`docs/download` holds the version that people install.

## Publish a version

Android only updates an app with a version signed by the same key. Published versions use a private key that isn't in
this repository, so a build of your own can't replace a downloaded one without uninstalling it first.

With the key at hand, raise `versionCode` and `versionName` in `app/build.gradle.kts` and run:

```
SLEEPYTIME_SIGNING=/path/to/signing.properties ./gradlew assembleRelease
cp app/build/outputs/apk/release/app-release.apk docs/download/sleepytime.apk
```

`signing.properties` holds `storeFile` (relative to that file), `password` and `alias`.

---

Not affiliated with Google or Netflix.

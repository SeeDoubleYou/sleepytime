# Sleepytime

A sleep timer for Google TV. The Netflix button on the remote opens a panel on the right of the screen, on top of
whatever is playing:

- **When this ends** sleeps at the end of the current video or movie
- **15, 30 or 60 minutes**, a list you can change in the app
- **Custom time**, set with the arrows on the remote
- **Cancel timer**, while one is running

Sleeping is the same as a short press on the power button. The TV turns off too if HDMI-CEC is on. Ten seconds before
that a small notice appears, and any button on the remote cancels it.

## Install

You need `adb` on your computer (Windows: `winget install Google.PlatformTools`).

1. On the TV, open Settings > System > About and press OK on "Android TV OS build" seven times.
2. In Settings > System > Developer options, turn on USB debugging (or Wireless debugging).
3. Find the IP address in Settings > Network & Internet.
4. Run the script, and accept the question that appears on the TV:

   ```
   .\scripts\install.ps1 -Device 192.168.1.50:5555 -Apk sleepytime.apk
   ```

   On macOS and Linux: `scripts/install.sh 192.168.1.50:5555 sleepytime.apk`

With Wireless debugging, first run `adb pair <ip:port>` with the code from the TV, and use the port it shows.

Open Sleepytime on the TV to change the times or to pick another button. Turn debugging off again when you are done.

## Access it asks for

- **Accessibility service**: receives the remote's buttons, draws the panel and puts the device to sleep. It can't read
  the screen.
- **Notification access**: Android only shares what is playing with apps that have this. Notifications are not read.

The app has no internet permission.

## How "When this ends" works

It follows the media session of the app that is playing. If the app shares the length of the video, the device sleeps
at the last second. Some apps, Netflix among them, share only the position. There the end is inferred from playback that
stops, starts over, or stays paused for a minute without a button being pressed. If you pick something else yourself,
the timer follows that instead. The rules are in `ContentEndDetector.kt`.

## Build

`./gradlew assembleDebug testDebugUnitTest` needs JDK 17 or newer and the Android SDK. The tests also save pictures of
the panel in `app/build/screenshots`.

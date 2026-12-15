<img src="docs/images/stayon.svg" alt="StayOn" width="112">

# StayOn

**Your screen stays on. As long as you want.** Keep a recipe, map or checklist in sight with one tap in Android Quick Settings. Your normal screen timeout stays unchanged.

[Deutsch](README.de.md) · [Download the free signed APK](https://github.com/oliverbenduhn/StayOn/releases/latest) · [Release notes](https://github.com/oliverbenduhn/StayOn/releases)

GitHub Releases is the only official download source. This guide previews 2.0. Check the version on the release page before installing.

## Screenshots

<img src="docs/images/en-first.png" width="260" alt="Adding the Quick Settings tile"> <img src="docs/images/en-active.png" width="260" alt="Active session with a button to end it">

StayOn 2.0 development build on an Android 13 emulator.

## Start a session

1. Open StayOn, tap **Add tile** and confirm in Android. You can also add **Keep screen on** by editing Quick Settings.
2. Choose **Allow notifications** or **Skip**. The tile works either way.
3. Tap **Start StayOn session** in the app or swipe down twice and tap **Keep screen on**. Steam above the cup means the session is active, even in another app.
4. Tap the tile again or choose **End StayOn session** in the app. You can also use **Turn off** in the notification if enabled.

**Maximum duration** defaults to **Unlimited**. Choose 15, 30 or 60 minutes or 2 hours to see a countdown. Changing the limit counts from the original start. For example, switching to 15 minutes after 10 minutes leaves 5 minutes.

The power button still turns the screen off. **Turn off when locked** ends the session by default. If you disable this setting, the timer keeps running while the screen is off.

## Privacy and permissions

StayOn works offline without internet permission, an account, ads or tracking. Settings stay on the device. A foreground service and wake lock keep the display on across apps. Keeping it on can use more battery. Notifications are optional. Read [Privacy](docs/privacy/index.html) or open **Privacy** at the bottom of the app.

## Compatibility and installation

Android 13 or later is required. Android controls the app language, with English as the fallback and German available. Check [device acceptance criteria](docs/specification.md#abnahme-der-fertigen-apk) for planned coverage.

Download the APK from the release assets, open it and follow Android’s prompts. Android may ask you to allow installation from the app that opened the file. To keep settings, install the update over the official version. A session does not resume after an update or restart.

## Build and run locally

Use JDK 17, Android SDK Platform 36, Build-Tools 36.0.0 and Platform-Tools. Connect a dedicated emulator or a device with debugging authorized. Debug builds use a different key, so keep them separate from release installations. From the repository root, adjust the SDK path and run the following commands.

```sh
export ANDROID_HOME="/path/to/Android/Sdk"
export PATH="$ANDROID_HOME/platform-tools:$PATH"
./gradlew :app:assembleDebug
adb devices
# Replace with the serial from adb devices.
serial=emulator-5554
adb -s "$serial" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$serial" shell am start -W -n de.obxy.stayon/.SettingsActivity
```

Wait for the emulator to finish booting and unlock it before installing. The launch reports `Status: ok` and shows StayOn settings. See [testing](docs/testing.md), [release builds](docs/operations.md#release-erstellen) and [project documentation](docs/README.md).

## Contributions and license

[Contributing](CONTRIBUTING.md) · [Private security reports](SECURITY.md) · [Third-party notices](THIRD_PARTY.md)

Original code, documentation and translations use [Apache 2.0](LICENSE). The cup, icons, logo and screenshots have [separate artwork terms](GRAPHICS.md). Use your own name and artwork for independent public builds.

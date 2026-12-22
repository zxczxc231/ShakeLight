# ShakeLight

Shake-to-toggle flashlight with torch brightness (synced with the system flashlight level), strobe, SOS, screen light, accident protection and pocket guard.

## Build

1. Install Android Studio (current stable).
2. File > Open > select this `ShakeLight` folder. Let Gradle sync (it downloads Gradle 8.9 and the Android SDK 35 pieces it needs).
3. Plug in the phone with USB debugging on and press Run, or Build > Build APK(s) and install `app/build/outputs/apk/debug/app-debug.apk`.

## First run

- Allow Notifications and Physical activity (the latter lets Accident protection ignore walking steps).
- On Samsung: Settings > Battery > Background usage limits > Never auto sleeping apps > add ShakeLight.
- Settings > Test shows a live force meter. The force slider goes 1.5 to 8 g (default 4.0). If it still triggers too easily, push it right.

## Notes

- Pocket guard uses the proximity and light sensors (Samsung's own pocket mode has no public API). With the light on it relies on the proximity sensor alone, held 2.5 s.
- Torch brightness needs Android 13+ and a phone that reports more than one strength level. Otherwise it is on/off.
- "Only at night" means 18:00 to 07:00.
- Not compile-tested when written; if Android Studio reports an error, send it back.

## Build without Android Studio (GitHub Actions)

1. Create a free GitHub repository and upload the contents of this folder (including the hidden `.github` folder).
2. Open the repository's Actions tab, pick "Build APK" and wait for the run to finish.
3. Success: download `ShakeLight-apk` from the run's Artifacts and install `app-debug.apk` on the phone.
4. Failure: open the failed step to copy the error text, or download the `build-log` artifact.

## Updating

Builds are signed with the fixed key in `app/debug.keystore`, so a new APK installs over the old one and keeps your settings. The first build with this key needs the older install removed once (Android sees a different signature).

If the app crashes, it shows the error with a Copy button the next time you open it. Help (?) in Settings has Copy debug log.

## Detection methods

Settings > Detection (testing) has five switches. The light switches when any enabled method fires. Settings > Test runs all five at once and counts what each one catches, which is the quickest way to compare them. The debug log names the methods that fired for each real gesture.

# Ship Alarm
<img src="docs/logo.png" alt="Ship Alarm logo: a freighter on a red push button" width="128">

Ship Alarm is an Android app to play back sounds from a ship 
alarm from a freighter.

![Ship Alarm with its Ring, Buzz and Thunk buttons and switches](docs/screenshot.png)

This app exists for two reasons:
1. See how well Claude can build an Android app from scratch.
2. My kids enjoy Android apps that make sounds.

## Project Setup
1. Install the latest LTS JDK
2. Install [Android CLI](https://developer.android.com/cli).
3. Install the Android SDK:
   ```bash
   android sdk install platform-tools cmdline-tools/latest
   ```

## Development

Run these commands from the root of the project. They use `adb`, which is in
the `platform-tools` directory of the Android SDK, so add that directory to your
`PATH`.

### Build the app
```bash
./gradlew assembleDebug
```
The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### Run the unit tests
```bash
./gradlew testDebugUnitTest
```

### Run the Android tests
These need a running emulator or a connected device.
```bash
./gradlew connectedDebugAndroidTest
```

### Deploy to a device
```bash
./gradlew installDebug
```

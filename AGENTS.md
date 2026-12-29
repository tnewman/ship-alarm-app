# Ship Alarm
An Android app (Kotlin, Jetpack Compose) that plays looping sounds from a
freighter's alarm. See `README.md` for project setup.

## Development Loop
1. Make a change
2. Write tests
3. Run unit tests
4. Perform exploratory testing using the emulator where relevant
5. Run Android tests

## Commands
Run from the root of the project.

```bash
./gradlew assembleDebug     # build the app
./gradlew testDebugUnitTest # unit tests
./gradlew lintDebug         # lint; warnings are errors
ANDROID_SERIAL=<serial> ./gradlew connectedDebugAndroidTest # run Android tests (user journeys)
ANDROID_SERIAL=<serial> ./gradlew installDebug              # install the app
```

## Emulator
App development needs an emulator that the user is already running. Before
changing any app code, run `adb devices` and look for an `emulator-*` serial
whose state is `device`.

- If there is none, stop. Ask the user to start one, and don't change app code
  until it is available. Work on docs or the sound scripts can go ahead.
- If there are several, ask the user which to use.
- Never create, start or shut down an emulator yourself.
- Only use a physical device if the user explicitly asks to install the app on 
  the physical device.

Gradle uses every connected device unless told otherwise, so set
`ANDROID_SERIAL` on every Gradle and `adb` command that uses a device, and pass
`--device=<serial>` to `android` commands:

## Structure
- `app/src/main/java/io/github/tnewman/shipalarm/app/audio/`: `SoundBoard`
  owns the players and audio focus.
- `app/src/main/java/io/github/tnewman/shipalarm/app/ui/`: `AlarmViewModel`
  tracks the controls and whether the app is visible. `AlarmScreen` wires it to
  the stateless `AlarmPanel`.
- `sounds/`: Python scripts that extract the sounds from a recording. See
  `sounds/SOUNDS.md`.

## Behavior to preserve
- A sound plays when its switch is on or its button is held, but not both.
- Closing the app turns everything off. Rotating it changes nothing.
- Sounds play only while the app holds audio focus.
- The controls work with keyboards and screen readers.

## Testing
- Put logic in plain Kotlin and cover it with unit tests (JUnit 6), using the
  fakes in `Fakes.kt`.
- Keep `androidTest` (JUnit 4) to user journeys: what a user does with each
  sound.

## Sounds
The app packages `sounds/out/` directly as its assets, and those files are
committed. Don't edit them by hand: change the scripts, then run
`uv run all.py` from `sounds/`. A refactor should leave `out/` unchanged.

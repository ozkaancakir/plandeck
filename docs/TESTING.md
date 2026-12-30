# Testing

## Approach

The most important risks of this app are wrong results, votes that can be seen too early, and sessions that get stuck.
Tests concentrate on those. Everything runs on the JVM and in local emulators, so neither a phone nor an account is
needed.

| Level | What is checked | Where |
| --- | --- | --- |
| Rules of the game | Results, ties, hints, input limits, room codes | `domain` |
| View models | Automatic reveal, double taps, failures, state after the process was stopped | `ui/*ViewModelTest` |
| Storage | Session history, own rooms, damaged or unwritable settings | `data/local` |
| App flow | Whole sessions through the real navigation, with an in-memory room and a virtual clock | `ui/AppFlowTest` |
| Start-up | Launch, theme and language, and a build without a server, on Android 8 and 17 | `MainActivityTest` |
| Appearance | 33 rendered pictures: both themes, both languages, small phone, tablet, landscape, 200 % font | `ui/ScreenshotTest` |
| Contrast | Every pair of text and background colours | `ui/ContrastTest` |
| Security rules | Who may read and write what, and malformed data | `firebase/test` |
| Rooms on a server | Two users with the real Firebase SDK and the real rules, including lost connections and abandoned rooms | `data/firebase` |

The screenshot test checks that screens can be rendered. It does not compare them with earlier images. Look at
`app/build/screenshots` after changing the interface.

## Running the tests

```bash
./gradlew testDebugUnitTest           # all tests on the JVM
./gradlew lintDebug spotlessCheck     # static checks
./gradlew assembleRelease             # with code shrinking, unsigned

cd firebase && npm ci
npm test                              # security rules
npm run test:app                      # rooms with two users
```

Gradle needs JDK 21. The Firebase emulators need Java 25 and Node.js 22 or newer. `npm run test:app` uses Gradle too, so
see [the note about both Java versions](FIREBASE_SETUP.md#working-without-a-real-project). The tests with two
users are skipped by `./gradlew testDebugUnitTest`, because the emulators are not running then.

## Results

Run on 30 December 2026 on Linux (WSL 2) with JDK 21, in a separate clean clone without any local configuration.

| Command | Result |
| --- | --- |
| `./gradlew spotlessCheck` | Successful |
| `./gradlew testDebugUnitTest` | 132 tests: 122 passed, 10 skipped (two users, see above), 0 failed |
| `./gradlew lintDebug` | Successful, 0 findings, warnings are errors |
| `./gradlew assembleDebug` | Successful |
| `./gradlew assembleRelease` | Successful, 2.7 MB unsigned APK |
| `npm test` | 28 of 28 passed |
| `npm run test:app` | 10 of 10 passed, repeated twice |
| `./gradlew bundleRelease` with a temporary key | Successful, signature verified with jarsigner |

Two checks of the tests themselves:

- Each condition of the security rules was removed once, giving 96 variants. The tests noticed 82. In the other 14,
  another condition already refuses the same input.
- The fixes for lost connections were removed once. Four of the eight tests that existed at that time failed, as they
  should.

### On a device

The app ran on an Android 8.0 emulator (API 26, 720 × 1280), connected to the local Firebase emulators. The teammates
were separate clients with their own connection and sign-in.

- **As host, debug build:** opened a room, three teammates joined with the code, everyone voted, and the cards opened by
  themselves. Three stories later the summary was correct, the teammates had lost access, and the database was empty.
- **With a passcode:** a teammate with the wrong passcode was refused.
- **As participant, minified release build:** joined a room of someone else with the code, voted, and saw the result.
  This was in the dark theme and in Turkish. The build was changed only to reach the local server and to use a debug key.
- The log contained no crash.

This run found a mistake that the automated tests had missed. On a very slow device, calculating the proof for the
passcode used up the time limit of the request, so no room could be opened. The calculation now happens before the time
limit starts.

The screenshots in the README are from this run.

## Not covered

- **No physical device**, and no emulator newer than Android 8.0. Hardware acceleration was not enabled for the account
  that ran the tests, and newer system images are too slow without it. Android 17 behaviour was only checked with
  Robolectric.
- **No real Firebase project.** The emulators use the same rules and SDK, but not the same servers, limits or network.
  `firebase deploy` and the API key restriction are therefore untested.
- **No test with TalkBack.** Descriptions, headings and live regions are set, and names and states were read from the
  accessibility tree.
- **No performance measurement.** Start time in a software emulator says nothing about a phone.
- **No code coverage number.** It was not measured.
- **The GitHub Actions workflow has not run yet.** It was checked with actionlint and zizmor, and its commands were run
  locally.

## Known problem

Once, the first `spotlessApply` in a new Gradle daemon failed with an `ExceptionInInitializerError` from KSP. It could
not be reproduced. If it happens, run `./gradlew --stop` and try again.

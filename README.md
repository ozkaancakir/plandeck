<p align="center">
  <img src="docs/images/banner.png" alt="PlanDeck: everyone picks a card, all cards turn at once. Three screens: invitation, result and summary.">
</p>

<p align="center">
  <b>Estimate stories together, without influencing each other.</b><br>
  A native Android app for agile teams, with real-time rooms and hidden votes.
</p>

<p align="center">
  <a href="https://github.com/ozkaancakir/plandeck/actions/workflows/ci.yml"><img src="https://github.com/ozkaancakir/plandeck/actions/workflows/ci.yml/badge.svg" alt="CI status"></a>
  <img src="https://img.shields.io/badge/Kotlin-2.4-2F3FB0" alt="Kotlin 2.4">
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-2F3FB0" alt="Jetpack Compose with Material 3">
  <img src="https://img.shields.io/badge/Android-8.0%2B-2FB09B" alt="Android 8.0 or newer">
  <img src="https://img.shields.io/badge/Languages-EN%20%7C%20TR-FFC83D" alt="English and Turkish">
  <a href="LICENSE"><img src="https://img.shields.io/badge/Licence-MIT-2FB09B" alt="MIT licence"></a>
</p>

<p align="center">
  <a href="#features">Features</a> ·
  <a href="#set-it-up">Set it up</a> ·
  <a href="#architecture">Architecture</a> ·
  <a href="#security">Security</a> ·
  <a href="#contributing">Contributing</a>
</p>

## How it works

| 1. Invite | 2. Vote | 3. Compare | 4. Keep |
| --- | --- | --- | --- |
| ![Room code in the middle of the empty table](docs/images/invite.png) | ![Three of four cards lie face down on the table](docs/images/vote.png) | ![Open cards, most votes for 5](docs/images/result.png) | ![Session summary with points per story](docs/images/summary.png) |
| Open a room and share its code. | Everyone picks a card. Nobody sees the others' cards. | All cards turn at once, and the team agrees on a number. | The summary stays on every device. |

<details>
<summary><b>Dark theme and Turkish</b></summary>
<br>

| Start | Join | Result |
| --- | --- | --- |
| ![Start screen with a team around a table](docs/images/home.png) | ![Join form with a large room code, dark and in Turkish](docs/images/join-dark-tr.png) | ![Result with a hint that names the teammates who should explain](docs/images/result-dark-tr.png) |

</details>

<sub>Screenshots from an Android 8.0 emulator. The teammates are separate test clients in the same room on the local
Firebase emulators.</sub>

## Why

When a team estimates a story aloud, the first number influences everyone after it. Estimating with cards prevents that:
all estimates are made in secret and shown together. With a remote team, or without a deck of cards at hand, that needs
an app that everybody can trust to really hide the votes. In PlanDeck, the server gives votes out only after the reveal.

## Features

- **Rooms** with a six-character code and an optional passcode. Share the invitation from the app.
- **Hidden votes.** The server gives votes out only after the reveal, so they cannot be read from the network either.
- **Automatic reveal** when everyone has voted or a shared 30-second countdown ends.
- **Results you can discuss:** the distribution, a suggestion, and hints. If the votes are far apart, the app names the
  teammates who should explain first. The host saves the number the team agreed on, or starts another vote.
- **Sessions that do not get stuck.** If the host loses the connection, a teammate can take over.
- **Summary and history** on the device, with a total and a text to share.
- Light and dark theme, English and Turkish, phones and tablets, large font sizes, screen readers.

## Set it up

You need [Android Studio](https://developer.android.com/studio) with support for Android Gradle Plugin 9.5, or JDK 21
and the Android SDK (platform 37.2).

```bash
git clone https://github.com/ozkaancakir/plandeck.git
cd plandeck
```

Rooms need a server. There are two ways to get one:

- **For a real team:** your own Firebase project on the free plan. See [Setting up Firebase](docs/FIREBASE_SETUP.md).
- **For development:** the Firebase emulators on your computer, without an account. See
  [Working without a real project](docs/FIREBASE_SETUP.md#working-without-a-real-project).

Then run `./gradlew installDebug`. A build without a server starts, shows past sessions and settings, and says that
rooms are not available. [Releasing](docs/RELEASING.md) describes how to make a signed build for other people.

## Technology

| Area | Choice |
| --- | --- |
| Language, UI | Kotlin, Jetpack Compose, Material 3, Navigation Compose with type-safe routes |
| State | View models, coroutines, `StateFlow` |
| Rooms | Firebase Realtime Database with security rules, anonymous Firebase Auth |
| On the device | Room, DataStore |
| Tests | JUnit, Robolectric, Compose UI Test, Turbine, Firebase emulators |
| Quality | Android Lint with warnings as errors, ktlint through Spotless, gitleaks, GitHub Actions |

minSdk 26, targetSdk 37.

## Architecture

```mermaid
flowchart LR
    Screens[Compose screens] -->|actions| VM[View models]
    VM -->|state| Screens
    VM --> Rooms{{RoomRepository}}
    Rooms --- Firebase[Firebase client]
    Firebase <--> DB[(Realtime Database<br/>+ security rules)]
    VM --> History[(Session history<br/>on the device)]
```

The app decides *what* to write, and the database rules decide *who may* write it. More in
[Architecture](docs/ARCHITECTURE.md) and [Design system](docs/DESIGN_SYSTEM.md).

```text
app/src/main/kotlin/…/plandeck
├── domain        rules of the game, no Android code
├── data          Firebase and local storage
└── ui            one package per screen, theme and components
app/src/test      unit, view model, database, UI and end-to-end tests
firebase          security rules and their tests
docs              setup, architecture, design, security, privacy, testing, releasing
```

## Build and test

```bash
./gradlew assembleDebug                                # app/build/outputs/apk/debug
./gradlew testDebugUnitTest lintDebug spotlessCheck    # what CI checks
cd firebase && npm ci && npm test                      # security rules, needs Node.js and Java 25
```

The tests also render every screen to `app/build/screenshots`. [Testing](docs/TESTING.md) describes the approach, the
latest results and what is not covered.

GitHub Actions runs formatting, tests, lint, debug and release builds, the security rule tests, a secret scan and a
dependency review for every pull request. It needs no secrets, so it works in forks. Release builds are unsigned, and
nothing is published automatically.

## Security

Votes, passcodes and roles are protected by database rules, not by the app. Read the
[security review](docs/SECURITY_REVIEW.md) for the threat model and the accepted risks. Report problems as described in
[SECURITY.md](SECURITY.md). [Privacy](docs/PRIVACY.md) lists which data is stored where and for how long.

The repository contains no keys and is not connected to any Firebase project. Cloning, building and testing it cannot
cause costs for anyone.

## Roadmap

- Other decks, such as T-shirt sizes
- Joining with a link or QR code
- Importing stories from an issue tracker

PlanDeck is not meant to become a backlog, a task board or a statistics tool. Other tools already own that data.

## Contributing

Bug reports and pull requests are welcome. [CONTRIBUTING.md](CONTRIBUTING.md) has the details.

## Licence

PlanDeck is released under the [MIT License](LICENSE). The included font (Archivo, SIL Open Font License) and icons
(Material Symbols, Apache License 2.0) keep their own licences, see [`third_party`](third_party).

## Author

[@ozkaancakir](https://github.com/ozkaancakir)

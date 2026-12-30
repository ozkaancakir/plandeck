# Contributing

Thank you for your interest. Small, focused changes are the easiest to review. For anything larger, please open an issue
first.

## Setup

1. Install JDK 21 and the Android SDK, or a current Android Studio.
2. Clone the repository.
3. Start the local Firebase emulators and connect a debug build to them. No account is needed. See
   [Working without a real project](docs/FIREBASE_SETUP.md#working-without-a-real-project).

## Before you open a pull request

```bash
./gradlew spotlessApply                    # formats the code
./gradlew testDebugUnitTest lintDebug      # tests and lint, warnings are errors
```

If you changed `firebase/database.rules.json` or `FirebaseRoomRepository`, also run `npm test` and `npm run test:app` in
the `firebase` folder.

## Guidelines

- **Rules of the game belong in `domain`**, without Android imports and with a test.
- **The app is not a security boundary.** If something must not happen, the database rules have to prevent it.
- **No invented content in the app.** Sample names and stories belong in tests only.
- **Texts** go into `values/strings.xml` and `values-tr/strings.xml`. If you do not speak Turkish, say so in the pull
  request.
- **UI** uses colours, type and spacing from `ui/theme`. Look at your screen in `app/build/screenshots` in both themes
  and with a large font. The [design system](docs/DESIGN_SYSTEM.md) explains the rules.
- Never commit `google-services.json`, keys, real room codes or names.

Commit messages use the form `type: what changes`, with `feat`, `fix`, `docs`, `test`, `build`, `ci`, `refactor` or
`chore` as the type.

Contributions are published under the [MIT License](LICENSE) of this repository.

## Reporting problems

Use the issue forms for bugs and ideas. Report security problems privately as described in [SECURITY.md](SECURITY.md).

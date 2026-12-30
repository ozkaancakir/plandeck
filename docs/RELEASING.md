# Releasing

How to make a signed build for other people. Nothing here happens automatically, and the repository contains no keys.

## Before the first release

1. Set up your own project as described in [Setting up Firebase](FIREBASE_SETUP.md). **Deploy the rules first.**
2. Create a signing key and keep a copy of it in a safe place. Without it, you cannot update the app outside Google
   Play:

   ```bash
   keytool -genkeypair -keystore release.jks -alias plandeck -keyalg RSA -keysize 4096 -validity 10000
   cp keystore.example.properties keystore.properties
   ```

   Enter the passwords in `keystore.properties`. Git ignores both files.
3. Restrict the Android API key to the package name and the SHA-1 of this key. If you use Play App Signing, add the
   SHA-1 from the Play Console as well.
4. Turn [Privacy](PRIVACY.md) into your privacy policy. Google Play requires a link to it.

## For every release

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts` and update the changelog.
2. Run all checks, see [Testing](TESTING.md).
3. Build:

   ```bash
   ./gradlew bundleRelease      # app/build/outputs/bundle/release, for Google Play
   ./gradlew assembleRelease    # app/build/outputs/apk/release, for direct installation
   ```

4. Install the APK on two devices and run one session with real people: open a room, join, vote, end the session. Check in
   the Firebase console that the room is gone afterwards.
5. Start with an internal test track in the Play Console.

## Limits of the free plan

The Spark plan allows 100 simultaneous connections to the Realtime Database. That is about ten teams of ten at the same
time. See [Firebase pricing](https://firebase.google.com/pricing) for the current numbers.

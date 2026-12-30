# Setting up Firebase

Rooms need a Firebase project. The free Spark plan is enough. Without one, the app still builds and starts, but it can
only show past sessions and settings.

## 1. Create the project

1. Create a project in the [Firebase console](https://console.firebase.google.com). Google Analytics is not needed.
2. Add an Android app with the package name `com.ozkancakir.plandeck`. Forks should change `applicationId` in
   `app/build.gradle.kts` first and use their own name.
3. Download `google-services.json` to the `app` folder. Git ignores it. `app/google-services.example.json` shows the
   expected format.
4. Under **Build → Realtime Database**, create a database in **locked mode**. Download `google-services.json` again if
   the first one has no `firebase_url`.
5. Under **Build → Authentication**, choose **Get started** and enable **Anonymous**.

## 2. Deploy the security rules

The rules decide who can read and change what. **Do this before anyone uses the app**, and never use "test mode", which
opens the database to everyone.

Either paste `firebase/database.rules.json` into **Realtime Database → Rules** and publish it, or use the command line
(needs Node.js 22 or newer):

```bash
cd firebase
npm ci
npx firebase login
npx firebase deploy --only auth,database --project YOUR-PROJECT-ID
```

`auth` enables anonymous sign-in, in case you skipped step 5 above.

## 3. Restrict the API key

In the [Google Cloud console](https://console.cloud.google.com/apis/credentials), open the Android key that Firebase
created and limit it to your package name and the SHA-1 of your signing certificate. `./gradlew signingReport` prints
the fingerprint of the debug certificate.

## 4. Build and check

```bash
./gradlew installDebug
```

The start screen now offers "Start a session" and "Join with a code". Open a room on one device and join it from another.

| Problem | Reason |
| --- | --- |
| "This build is not connected to a server" | `app/google-services.json` was not there when the app was built |
| "The server is not available" | Anonymous sign-in is not enabled, or the key restriction does not match the app |
| "Could not enter the room" with the right code | The rules are not deployed, or the room is closed or older than 24 hours |

## Working without a real project

The Firebase emulators run on your computer, with the same rules and without an account. Start them and connect a debug
build to them:

```bash
cd firebase
npm ci
npm run emulators                                          # keeps running
./gradlew installDebug -PfirebaseEmulator=10.0.2.2         # in a second terminal, in the main folder
```

`10.0.2.2` is your computer as seen from an Android emulator. For a phone on USB, use `127.0.0.1` and run
`adb reverse tcp:9000 tcp:9000 && adb reverse tcp:9099 tcp:9099` first. Install the app on two devices to have two
people in a room. Release builds cannot connect to the emulators.

The tests use the same emulators and a made-up project id:

```bash
npm test            # the security rules
npm run test:app    # the app's Firebase code with two users
```

The emulators need Java 25. Gradle uses Java 21. If your `JAVA_HOME` points to Java 25, add
`org.gradle.java.home=/path/to/jdk-21` to `~/.gradle/gradle.properties`.

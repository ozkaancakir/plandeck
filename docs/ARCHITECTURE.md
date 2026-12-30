# Architecture

One Gradle module, one activity, three layers. The app is small enough (about 4,000 lines of Kotlin) that packages are
a sufficient boundary. Splitting it into modules would add build files without separating anything more.

```mermaid
flowchart TB
    subgraph ui["ui · Jetpack Compose"]
        Nav[AppNavHost<br/>type-safe routes]
        Screens[Screens<br/>home, create, join, room, summary, settings]
        VM[View models<br/>StateFlow and actions]
        Nav --> Screens
        Screens -->|actions| VM
        VM -->|state| Screens
    end
    subgraph domain["domain · plain Kotlin"]
        Model[Room, Round, Story,<br/>EstimateCard, RoundResult]
        Ports[RoomRepository<br/>SessionHistory<br/>SettingsStore<br/>OwnRooms]
    end
    subgraph data["data"]
        Rooms[FirebaseRoomRepository]
        History[LocalSessionHistory<br/>Room database]
        Prefs[DataStoreSettings]
    end
    VM --> Ports
    VM --> Model
    Rooms -.implements.-> Ports
    History -.implements.-> Ports
    Prefs -.implements.-> Ports
    Rooms <--> RTDB[(Firebase Realtime Database<br/>and security rules)]
```

| Package | Contains | Must not know |
| --- | --- | --- |
| `domain` | What a round is, how a result is calculated, input limits, interfaces | Android, Firebase, Compose |
| `data` | One implementation per source | the user interface |
| `ui` | Screens, view models, theme | where the data comes from |

`AppContainer` creates the objects and hands them to the view models. It is one short file, so a dependency injection
framework would be more code than it saves.

## State and actions

State flows down, actions flow up. `RoomViewModel` shows the pattern: it turns the stream of rooms into one
`RoomUiState` (`Loading`, `Failed`, `Active` or `Finished`), and the screen calls methods of `RoomActions`. The screen
never changes state on its own, so what is visible is always what the server confirmed.

Host actions run one at a time. A second tap while the first one is on its way is ignored, which is why a double tap
cannot skip a story.

## A round

```mermaid
sequenceDiagram
    participant H as Host
    participant DB as Realtime Database + rules
    participant P as Participant
    P->>DB: vote: votes/…/uid = "8" and voted/uid = true
    DB-->>H: voted/uid (the card stays hidden)
    Note over H: everyone voted, or time is up
    H->>DB: round/phase = "revealed"
    DB-->>H: phase, then all votes
    DB-->>P: phase, then all votes
    H->>DB: estimate, next round, clear votes (one update)
    DB-->>P: next story
```

- **The host's device drives the round.** It reveals when everybody who is online has voted or when the time is up. If
  the host disappears, a participant can take over, and that device then does the same.
- **Changes that belong together are one multi-path update.** No device ever sees the next story with old votes.
- **The timer is a deadline in server time.** Every device converts it with the clock offset that Firebase measures, so
  countdowns agree even if a phone's clock is wrong.
- **Presence** uses `onDisconnect`: the server marks a user as offline when the connection breaks. People count as
  present only after the server has accepted that instruction, so nobody can look present forever.
- **Requests time out after 12 seconds.** Without that, the SDK would wait and send an old vote much later. The proof
  for the passcode is calculated before the clock starts, because that takes seconds on a slow phone.
- **Abandoned rooms are cleaned up by the device that led them.** Nobody can read a room after 24 hours. If the host did
  not end it, their app deletes it the next time it starts.
- **Closing a room is shown only once the server has confirmed it**, although the SDK reports its own changes earlier.
- **Estimates are stored on each device as they arrive.** If the system stops the app and the room is gone afterwards,
  the summary is still there.

## Data in the Realtime Database

| Path | Content | Readable by |
| --- | --- | --- |
| `secrets/{code}` | Join proof derived from the passcode | nobody |
| `members/{code}/{uid}` | Proof given when joining | nobody |
| `rooms/{code}` | Title, host, participants, stories, round, who has voted | members, for 24 hours |
| `votes/{code}/{storyId}/{uid}` | Card | that user, and all members after the reveal |

Votes have their own branch because read access in this database is granted to a whole subtree. Anything below `rooms`
would be visible to every member. Stories have the fixed keys `s00` to `s49`, because rules cannot count but can check a
key. The full rules are in
[`firebase/database.rules.json`](../firebase/database.rules.json).

## Data on the device

- `sessions.db` (Room): finished sessions with their stories and estimates. The schema is exported to `app/schemas`, so
  a future change can be tested as a migration.
- `settings.preferences_pb` (DataStore): theme, the last used name, and the codes of rooms that were opened here and not
  closed yet. The language is stored by AndroidX AppCompat.

## Decisions

| Decision | Reason | Cost |
| --- | --- | --- |
| Firebase Realtime Database | It fits small shared state with presence, and it has a free plan | No server code, so all checks have to be expressed as rules |
| No demo mode | The product is about real people in one room. Simulated teammates need their own code and texts, and say little about the real thing | The app cannot be tried without a server. Developers use the local emulators |
| The build works without `google-services.json` | Clones and CI build without credentials | The start screen needs a state for "no server" |
| minSdk 26 | PBKDF2 with SHA-256 and adaptive icons are part of the platform from Android 8 on | Android 7 is no longer supported |
| No offline voting | A vote that arrives after the reveal is worse than an error message | A connection is needed during a session |
| Fields are read by hand from Firebase | No reflection, so R8 needs no keep rules and a malformed value cannot crash the app | A small mapping file |
